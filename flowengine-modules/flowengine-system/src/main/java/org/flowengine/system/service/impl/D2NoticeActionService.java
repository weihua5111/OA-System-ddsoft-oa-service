package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysD2NoticePolicy;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysD2NoticePolicyMapper;
import org.flowengine.system.service.D2NoticeActionPort;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * D2-07-01 真双轨：闸门 + request_key 幂等 + 委派既有领域服务 + AI 侧投影审计；
 * 公告/制度受控记录真实落库 sys_d2_notice_policy（docCode/biz_key + tenant_id 维度）。
 */
@Service
@RequiredArgsConstructor
public class D2NoticeActionService implements D2NoticeActionPort {

    private static final String PERM_LIST = "notice:options:query";
    private static final String PERM_SAVE = "notice:options:add";
    private static final String ACTION = "notice.publish";
    private static final String EVENT = "D2NoticePublished";

    private static final String STATE_DRAFT = "DRAFT";
    private static final String STATE_PENDING_REVIEW = "PENDING_REVIEW";
    private static final String STATE_ACTIVE = "ACTIVE";
    private static final String STATE_ARCHIVED = "ARCHIVED";
    private static final Set<String> STATES = Set.of(STATE_ACTIVE, STATE_DRAFT, STATE_ARCHIVED, STATE_PENDING_REVIEW);
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATE_DRAFT, Set.of(STATE_PENDING_REVIEW, STATE_ACTIVE, STATE_ARCHIVED),
            STATE_PENDING_REVIEW, Set.of(STATE_ACTIVE, STATE_DRAFT, STATE_ARCHIVED),
            STATE_ACTIVE, Set.of(STATE_ARCHIVED),
            STATE_ARCHIVED, Set.of());

    private final SysD2AiProjectionMapper projectionMapper;
    private final SysD2NoticePolicyMapper policyMapper;
    private final D2ActionSupport support;

    @Override
    public List<SysD2AiProjection> query(String status) {
        String tenantId = support.requirePermission(PERM_LIST);
        return projectionMapper.selectList(new LambdaQueryWrapper<SysD2AiProjection>()
                .eq(SysD2AiProjection::getTenantId, tenantId)
                .eq(SysD2AiProjection::getAction, ACTION)
                .eq(status != null && !status.isBlank(), SysD2AiProjection::getStatus, status)
                .orderByDesc(SysD2AiProjection::getCreatedAt));
    }

    @Override
    public List<SysD2NoticePolicy> queryPolicies(String status) {
        String tenantId = support.requirePermission(PERM_LIST);
        return policyMapper.selectList(new LambdaQueryWrapper<SysD2NoticePolicy>()
                .eq(SysD2NoticePolicy::getTenantId, tenantId)
                .eq(status != null && !status.isBlank(), SysD2NoticePolicy::getStatus, status)
                .orderByDesc(SysD2NoticePolicy::getCreatedAt));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        SysD2NoticePolicy duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) return result(duplicate, true);
        support.requireNonBlank(bizKey, "D2_BIZ_KEY_REQUIRED", "业务标识不能为空");
        normalizePayload(payloadJson);
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("operation", "SAVE");
        args.put("bizKey", bizKey);
        args.put("payloadJson", payloadJson);
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, bizKey,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "D2NoticePolicy", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", bizKey, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishPolicy(String title, String version, String content, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        SysD2AiProjection replay = support.findReplay(tenantId, requestKey);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        SysD2NoticePolicy duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) return result(duplicate, true);
        support.requireNonBlank(version, "D2_NOTICE_VERSION_REQUIRED", "制度版本不能为空");
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("operation", "PUBLISH");
        args.put("bizKey", version);
        args.put("docCode", version);
        args.put("title", title);
        args.put("content", content);
        args.put("requestKey", requestKey);
        Map<String, Object> delegated = support.delegate(ACTION, tenantId, support.actorId(), args);
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION, version,
                support.writeJson(delegated), requestKey);
        support.appendEvent(EVENT, "D2NoticePolicy", String.valueOf(row.getId()), tenantId,
                Map.of("action", ACTION, "bizRef", version, "dualTrack", true));
        return support.result(delegated, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> applyPolicy(String operation, String bizKey, String title, String content,
                                           String payloadJson, String requestKey) {
        String tenantId = support.requirePermission(PERM_SAVE);
        boolean publish = "PUBLISH".equalsIgnoreCase(operation);
        if (publish) {
            support.requireNonBlank(bizKey, "D2_NOTICE_VERSION_REQUIRED", "制度版本不能为空");
        } else {
            support.requireNonBlank(bizKey, "D2_BIZ_KEY_REQUIRED", "业务标识不能为空");
        }
        SysD2NoticePolicy duplicate = byRequestKey(tenantId, requestKey);
        if (duplicate != null) return result(duplicate, true);
        String storedPayload = publish ? publishPayload(bizKey, title, content) : normalizePayload(payloadJson);
        if (publish) {
            archiveActiveVersions(tenantId, bizKey, null);
        }
        SysD2NoticePolicy row = new SysD2NoticePolicy();
        row.setTenantId(tenantId);
        row.setOwnerId(support.actorId());
        row.setBizKey(bizKey);
        row.setStatus(publish ? STATE_ACTIVE : STATE_DRAFT);
        row.setPayloadJson(storedPayload);
        row.setCardsJson("{}");
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        LocalDateTime now = LocalDateTime.now();
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        try {
            policyMapper.insert(row);
        } catch (DuplicateKeyException e) {
            SysD2NoticePolicy raced = byRequestKey(tenantId, requestKey);
            if (raced != null) return result(raced, true);
            throw new ServiceException("[D2_NOTICE_IDEMPOTENCY_CONFLICT] 幂等键冲突且无法定位既有记录");
        }
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transition(Long id, String targetStatus) {
        String tenantId = support.requirePermission(PERM_SAVE);
        if (id == null) {
            throw new ServiceException("[D2_NOTICE_ID_REQUIRED] 记录ID不能为空");
        }
        if (targetStatus == null || !STATES.contains(targetStatus)) {
            throw new ServiceException("[D2_NOTICE_STATE_INVALID] 非法目标状态: " + targetStatus);
        }
        SysD2NoticePolicy row = policyMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D2_NOTICE_NOT_FOUND] 公告策略不存在或跨租户");
        }
        String current = row.getStatus();
        if (!TRANSITIONS.getOrDefault(current, Set.of()).contains(targetStatus)) {
            throw new ServiceException("[D2_NOTICE_STATE_INVALID] 不允许的状态流转: " + current + " -> " + targetStatus);
        }
        if (STATE_ACTIVE.equals(targetStatus)) {
            archiveActiveVersions(tenantId, row.getBizKey(), row.getId());
        }
        row.setStatus(targetStatus);
        row.setUpdatedAt(LocalDateTime.now());
        policyMapper.updateById(row);
        support.appendEvent(EVENT, "D2NoticePolicy", String.valueOf(row.getId()), tenantId,
                Map.of("action", "notice.transition", "bizRef", row.getBizKey() == null ? "" : row.getBizKey(),
                        "from", current == null ? "" : current, "to", targetStatus));
        return result(row, false);
    }

    private SysD2NoticePolicy byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return policyMapper.selectOne(new LambdaQueryWrapper<SysD2NoticePolicy>()
                .eq(SysD2NoticePolicy::getTenantId, tenantId)
                .eq(SysD2NoticePolicy::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    /** 新版本发布生效时归档同租户同 docCode/biz_key 的旧 ACTIVE 记录。 */
    private void archiveActiveVersions(String tenantId, String bizKey, Long excludeId) {
        List<SysD2NoticePolicy> actives = policyMapper.selectList(new LambdaQueryWrapper<SysD2NoticePolicy>()
                .eq(SysD2NoticePolicy::getTenantId, tenantId)
                .eq(SysD2NoticePolicy::getBizKey, bizKey)
                .eq(SysD2NoticePolicy::getStatus, STATE_ACTIVE));
        if (actives == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (SysD2NoticePolicy active : actives) {
            if (active == null || (excludeId != null && excludeId.equals(active.getId()))) {
                continue;
            }
            active.setStatus(STATE_ARCHIVED);
            active.setUpdatedAt(now);
            policyMapper.updateById(active);
        }
    }

    private String normalizePayload(String payloadJson) {
        String safe = payloadJson == null || payloadJson.isBlank() ? "{}" : payloadJson;
        if (!support.isValidJson(safe)) {
            throw new ServiceException("[D2_NOTICE_PAYLOAD_INVALID] 载荷必须是合法 JSON");
        }
        return safe;
    }

    private String publishPayload(String docCode, String title, String content) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("docCode", docCode);
        payload.put("version", docCode);
        payload.put("title", title == null ? "" : title);
        payload.put("content", content == null ? "" : content);
        return support.writeJson(payload);
    }

    private Map<String, Object> result(SysD2NoticePolicy row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("id", row.getId());
        out.put("bizKey", row.getBizKey());
        out.put("docCode", row.getBizKey());
        out.put("status", row.getStatus());
        out.put("idempotent", idempotent);
        return out;
    }
}
