package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysD8KnowledgeGovernance;
import org.flowengine.system.mapper.SysD8KnowledgeGovernanceMapper;
import org.flowengine.system.service.D8KnowledgeActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 知识治理：来源可追溯、可见范围继承、个人笔记严格隔离与过期可发现。 */
@Service
@RequiredArgsConstructor
public class D8KnowledgeActionService implements D8KnowledgeActionPort {

    private static final Set<String> TYPES = Set.of("NOTE", "KNOWLEDGE", "POLICY", "DOCUMENT");
    private static final Set<String> VISIBILITIES = Set.of("PRIVATE", "DEPARTMENT", "TENANT");
    private static final Pattern XSS = Pattern.compile(
            "(?is)<\\s*script\\b.*?</\\s*script\\s*>|<\\s*script\\b[^>]*/?>|javascript\\s*:|\\son[a-z]+\\s*=");

    private final SysD8KnowledgeGovernanceMapper mapper;
    private final D8ActionSupport support;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> draft(String knowledgeType, String sourceId, String title, String aiSummary, String requestKey) {
        String tenantId = support.requirePermission("ai:knowledge:add");
        requireType(knowledgeType);
        if (sourceId == null || sourceId.isBlank()) {
            throw new ServiceException("[D8_KNOWLEDGE_SOURCE_REQUIRED] 来源标识不能为空");
        }
        String cleanTitle = clean(title, 300);
        String cleanSummary = clean(aiSummary, 4000);
        SysD8KnowledgeGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        SysD8KnowledgeGovernance row = newRow(tenantId, knowledgeType, sourceId.trim(), "DRAFT", requestKey);
        row.setSourceVersion("DRAFT");
        row.setVisibility("PRIVATE");
        row.setTitle(cleanTitle);
        row.setAiSummary(cleanSummary);
        mapper.insert(row);
        support.appendEvent("D8KnowledgeDrafted", "D8KnowledgeAsset", String.valueOf(row.getId()), tenantId,
                Map.of("knowledgeType", knowledgeType, "sourceId", sourceId, "status", "DRAFT"));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> register(String knowledgeType, String sourceId, String sourceVersion,
                                        String visibility, String sourceTrace, String requestKey) {
        String tenantId = support.requirePermission("ai:knowledge:add");
        requireType(knowledgeType);
        if (sourceId == null || sourceId.isBlank() || sourceVersion == null || sourceVersion.isBlank()) {
            throw new ServiceException("[D8_KNOWLEDGE_VERSION_REQUIRED] 来源标识与版本不能为空");
        }
        if (visibility == null || !VISIBILITIES.contains(visibility)) {
            throw new ServiceException("[D8_KNOWLEDGE_VISIBILITY_INVALID] 可见范围非法");
        }
        String trace = clean(sourceTrace, 4000);
        if (!trace.contains(sourceId) || !trace.contains(sourceVersion)) {
            throw new ServiceException("[D8_KNOWLEDGE_TRACE_REQUIRED] 来源追踪须包含来源标识与版本");
        }
        SysD8KnowledgeGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        SysD8KnowledgeGovernance row = newRow(tenantId, knowledgeType, sourceId.trim(), "ACTIVE", requestKey);
        row.setSourceVersion(sourceVersion.trim());
        row.setSourceTrace(trace);
        row.setVisibility(visibility);
        mapper.insert(row);
        support.appendEvent("D8KnowledgeRegistered", "D8KnowledgeAsset", String.valueOf(row.getId()), tenantId,
                Map.of("knowledgeType", knowledgeType, "sourceId", sourceId, "sourceVersion", sourceVersion,
                        "visibility", visibility, "status", "ACTIVE"));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> expire(Long id, String reason, String requestKey) {
        String tenantId = support.requirePermission("ai:knowledge:edit");
        SysD8KnowledgeGovernance duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) {
            return result(duplicate, true);
        }
        if (id == null) {
            throw new ServiceException("[D8_KNOWLEDGE_ID_REQUIRED] 知识 ID 不能为空");
        }
        SysD8KnowledgeGovernance row = mapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D8_KNOWLEDGE_NOT_FOUND] 知识不存在或跨租户");
        }
        if (!isOwnerOrAdmin(row)) {
            throw new ServiceException("[D8_KNOWLEDGE_PRIVATE_DENIED] 仅所有者可操作该笔记");
        }
        if (!"ACTIVE".equals(row.getStatus())) {
            throw new ServiceException("[D8_KNOWLEDGE_STATE_INVALID] 仅生效知识可标记过期");
        }
        row.setStatus("EXPIRED");
        row.setExpiryAt(LocalDateTime.now());
        row.setAiSummary(clean(reason, 500));
        row.setUpdatedAt(row.getExpiryAt());
        mapper.updateById(row);
        support.appendEvent("D8KnowledgeExpired", "D8KnowledgeAsset", String.valueOf(row.getId()), tenantId,
                Map.of("sourceId", row.getSourceId(), "sourceVersion", row.getSourceVersion(), "status", "EXPIRED"));
        return result(row, false);
    }

    @Override
    public List<SysD8KnowledgeGovernance> query(String knowledgeType, String status, String keyword) {
        String tenantId = support.requirePermission("ai:knowledge:list");
        Long actorId = support.actorId();
        boolean superAdmin = isSuperAdmin();
        LambdaQueryWrapper<SysD8KnowledgeGovernance> wrapper = new LambdaQueryWrapper<SysD8KnowledgeGovernance>()
                .eq(SysD8KnowledgeGovernance::getTenantId, tenantId)
                .eq(knowledgeType != null && !knowledgeType.isBlank(), SysD8KnowledgeGovernance::getKnowledgeType, knowledgeType)
                .eq(status != null && !status.isBlank(), SysD8KnowledgeGovernance::getStatus, status)
                .and(!superAdmin, w -> w.ne(SysD8KnowledgeGovernance::getVisibility, "PRIVATE")
                        .or().eq(SysD8KnowledgeGovernance::getOwnerId, actorId))
                .and(keyword != null && !keyword.isBlank(), w -> w.like(SysD8KnowledgeGovernance::getTitle, keyword)
                        .or().like(SysD8KnowledgeGovernance::getSourceId, keyword))
                .orderByDesc(SysD8KnowledgeGovernance::getCreatedAt);
        return mapper.selectList(wrapper);
    }

    private void requireType(String type) {
        if (type == null || !TYPES.contains(type)) {
            throw new ServiceException("[D8_KNOWLEDGE_TYPE_INVALID] 知识类型非法");
        }
    }

    private SysD8KnowledgeGovernance byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD8KnowledgeGovernance>()
                .eq(SysD8KnowledgeGovernance::getTenantId, tenantId)
                .eq(SysD8KnowledgeGovernance::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD8KnowledgeGovernance newRow(String tenantId, String type, String sourceId, String status, String requestKey) {
        SysD8KnowledgeGovernance row = new SysD8KnowledgeGovernance();
        row.setTenantId(tenantId);
        row.setKnowledgeType(type);
        row.setSourceId(sourceId);
        row.setVisibility("PRIVATE");
        row.setOwnerId(support.actorId());
        row.setStatus(status);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private boolean isOwnerOrAdmin(SysD8KnowledgeGovernance row) {
        return isSuperAdmin() || (row.getOwnerId() != null && row.getOwnerId().equals(support.actorId()));
    }

    private boolean isSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin(support.actorId());
        } catch (Exception ignored) {
            return false;
        }
    }

    private String clean(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (XSS.matcher(value).find()) {
            throw new ServiceException("[D8_KNOWLEDGE_XSS_BLOCKED] 知识内容包含脚本注入");
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private Map<String, Object> result(SysD8KnowledgeGovernance row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", row.getId());
        out.put("knowledgeType", row.getKnowledgeType());
        out.put("sourceId", row.getSourceId());
        out.put("sourceVersion", row.getSourceVersion());
        out.put("visibility", row.getVisibility());
        out.put("status", row.getStatus());
        out.put("sourceTrace", row.getSourceTrace());
        out.put("idempotent", idempotent);
        return out;
    }
}
