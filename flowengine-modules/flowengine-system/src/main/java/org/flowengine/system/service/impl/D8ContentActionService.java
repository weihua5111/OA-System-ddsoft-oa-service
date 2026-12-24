package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD8ContentGovernance;
import org.flowengine.system.mapper.SysD8ContentGovernanceMapper;
import org.flowengine.system.service.D8ContentActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 内容中心治理：AI 只生成草稿，发布/下线必须由人工审核并写 Outbox 事件。 */
@Service
@RequiredArgsConstructor
public class D8ContentActionService implements D8ContentActionPort {

    private static final Set<String> CONTENT_TYPES = Set.of("ARTICLE", "CAROUSEL", "ANNOUNCEMENT", "COLUMN");
    private static final Set<String> DECISIONS = Set.of("PUBLISH", "REJECT", "OFFLINE");
    private static final Pattern XSS = Pattern.compile(
            "(?is)<\\s*script\\b.*?</\\s*script\\s*>|<\\s*script\\b[^>]*/?>|<\\s*iframe\\b.*?</\\s*iframe\\s*>|javascript\\s*:|\\son[a-z]+\\s*=");

    private final SysD8ContentGovernanceMapper mapper;
    private final D8ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> draft(String contentType, String title, String summary, String tags,
                                     String columnCode, String requestKey, boolean aiOriginated) {
        String tenantId = support.requirePermission("system:notice:add");
        if (contentType == null || !CONTENT_TYPES.contains(contentType)) {
            throw new ServiceException("[D8_CONTENT_TYPE_INVALID] 内容类型非法");
        }
        String cleanTitle = clean(title, 300);
        String cleanSummary = clean(summary, 4000);
        if (cleanTitle.isEmpty()) {
            throw new ServiceException("[D8_CONTENT_TITLE_REQUIRED] 标题不能为空");
        }
        String cleanTags = clean(tags, 500);
        String cleanColumn = clean(columnCode, 64);
        if (requestKey != null && !requestKey.isBlank()) {
            SysD8ContentGovernance existing = mapper.selectOne(new LambdaQueryWrapper<SysD8ContentGovernance>()
                    .eq(SysD8ContentGovernance::getTenantId, tenantId)
                    .eq(SysD8ContentGovernance::getRequestKey, requestKey)
                    .last("LIMIT 1"));
            if (existing != null) {
                return result(existing, true);
            }
        }
        SysD8ContentGovernance row = new SysD8ContentGovernance();
        row.setTenantId(tenantId);
        row.setContentType(contentType);
        row.setTitle(cleanTitle);
        row.setSummary(cleanSummary);
        row.setTags(cleanTags);
        row.setColumnCode(cleanColumn);
        row.setStatus("DRAFT");
        row.setOrigin(aiOriginated ? "AI_DRAFT" : "HUMAN");
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        mapper.insert(row);
        support.appendEvent("D8ContentDrafted", "D8Content", String.valueOf(row.getId()), tenantId,
                Map.of("contentType", contentType, "status", "DRAFT", "origin", row.getOrigin(), "title", cleanTitle));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> review(Long id, String decision, String auditNote, boolean aiOriginated) {
        String tenantId = support.requireAnyPermission("carousel:manage", "system:notice:edit");
        if (aiOriginated) {
            throw new ServiceException("[D8_CONTENT_AI_PUBLISH_FORBIDDEN] AI 只能生成草稿，发布需人工审核");
        }
        if (decision == null || !DECISIONS.contains(decision)) {
            throw new ServiceException("[D8_CONTENT_DECISION_INVALID] 审核动作非法");
        }
        SysD8ContentGovernance row = requireRow(tenantId, id);
        String current = row.getStatus();
        boolean allowed = switch (decision) {
            case "PUBLISH" -> "DRAFT".equals(current) || "REJECTED".equals(current);
            case "REJECT" -> "DRAFT".equals(current);
            default -> "PUBLISHED".equals(current);
        };
        if (!allowed) {
            throw new ServiceException("[D8_CONTENT_STATE_INVALID] 当前状态不允许执行该审核动作");
        }
        String nextStatus = switch (decision) {
            case "PUBLISH" -> "PUBLISHED";
            case "REJECT" -> "REJECTED";
            default -> "OFFLINE";
        };
        row.setStatus(nextStatus);
        row.setAuditNote(clean(auditNote, 500));
        row.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(row);
        String eventType = switch (decision) {
            case "PUBLISH" -> "D8ContentPublished";
            case "REJECT" -> "D8ContentRejected";
            default -> "D8ContentOffline";
        };
        support.appendEvent(eventType, "D8Content", String.valueOf(row.getId()), tenantId,
                Map.of("contentType", row.getContentType(), "status", nextStatus, "actorId", support.actorId(),
                        "auditNote", row.getAuditNote() == null ? "" : row.getAuditNote()));
        return result(row, false);
    }

    @Override
    public List<SysD8ContentGovernance> query(String contentType, String status, String columnCode) {
        String tenantId = support.requirePermission("system:notice:query");
        return mapper.selectList(new LambdaQueryWrapper<SysD8ContentGovernance>()
                .eq(SysD8ContentGovernance::getTenantId, tenantId)
                .eq(contentType != null && !contentType.isBlank(), SysD8ContentGovernance::getContentType, contentType)
                .eq(status != null && !status.isBlank(), SysD8ContentGovernance::getStatus, status)
                .eq(columnCode != null && !columnCode.isBlank(), SysD8ContentGovernance::getColumnCode, columnCode)
                .orderByDesc(SysD8ContentGovernance::getCreatedAt));
    }

    private SysD8ContentGovernance requireRow(String tenantId, Long id) {
        if (id == null) {
            throw new ServiceException("[D8_CONTENT_ID_REQUIRED] 内容 ID 不能为空");
        }
        SysD8ContentGovernance row = mapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D8_CONTENT_NOT_FOUND] 内容不存在或跨租户");
        }
        return row;
    }

    private String clean(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (XSS.matcher(value).find()) {
            throw new ServiceException("[D8_CONTENT_XSS_BLOCKED] 内容包含脚本或事件属性");
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private Map<String, Object> result(SysD8ContentGovernance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("contentType", row.getContentType());
        out.put("status", row.getStatus());
        out.put("origin", row.getOrigin());
        out.put("aiLabel", "AI_DRAFT".equals(row.getOrigin()) ? "AI 草稿待人工审核" : "");
        out.put("title", row.getTitle());
        out.put("columnCode", row.getColumnCode());
        out.put("idempotent", idempotent);
        return out;
    }
}
