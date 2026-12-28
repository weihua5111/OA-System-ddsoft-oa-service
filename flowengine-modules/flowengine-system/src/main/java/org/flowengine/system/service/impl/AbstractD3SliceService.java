package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.D3SliceEntity;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * D3 治理切片统一模板：权限/租户隔离、幂等冲突兜底、状态机守卫、
 * 乐观锁条件更新（WHERE version 防 TOCTOU）、事务内 Outbox 审计。
 * 子类只声明权限码、事件名、状态迁移矩阵与 guardSave/guardAct 核心不变量。
 *
 * @param <T> 切片实体
 */
public abstract class AbstractD3SliceService<T extends D3SliceEntity> {

    protected final BaseMapper<T> mapper;
    protected final D3ActionSupport support;
    protected final D3SecuritySupport security;
    protected final D3ConfirmationStore confirmations;

    protected AbstractD3SliceService(BaseMapper<T> mapper, D3ActionSupport support,
                                     D3SecuritySupport security, D3ConfirmationStore confirmations) {
        this.mapper = mapper;
        this.support = support;
        this.security = security;
        this.confirmations = confirmations;
    }

    protected abstract String permQuery();
    protected abstract String permWrite();
    protected abstract String permAct();
    protected abstract String aggregateType();
    protected abstract String saveEvent();
    protected abstract Map<String, Set<String>> stateTransitions();
    protected abstract void guardSave(T row, String bizKey, String payloadJson, boolean aiOriginated);
    protected abstract Map<String, Object> guardAct(T row, String action, String payloadJson);

    /** 高风险动作需服务端 HITL 确认令牌；默认关闭，由子类覆写。 */
    /**
     * 受控动作落 Outbox 的事件名：默认沿用 action 名；子类可按契约映射为已登记的领域事件名，
     * 避免 Outbox 里出现未注册的 "simulate"/"publish" 等裸动作名。
     */
    protected String actEventName(String action) {
        return action;
    }

    protected boolean requiresConfirmation(String action) {
        return false;
    }

    public List<T> query(String status, String bizKey) {
        String tenantId = support.requirePermission(permQuery());
        return mapper.selectList(new QueryWrapper<T>()
                .eq("tenant_id", tenantId)
                .eq(status != null && !status.isBlank(), "status", status)
                .eq(bizKey != null && !bizKey.isBlank(), "biz_key", bizKey)
                .orderByDesc("updated_at"));
    }

    public Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated) {
        String tenantId = support.requirePermission(permWrite());
        T dup = byRequestKey(tenantId, requestKey);
        if (dup != null) {
            return result(dup, true);
        }
        T row = newRow(tenantId, bizKey, payloadJson, requestKey, aiOriginated);
        guardSave(row, bizKey, payloadJson, aiOriginated);
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException e) {
            T raced = byRequestKey(tenantId, requestKey);
            if (raced != null) {
                return result(raced, true);
            }
            throw new ServiceException("[D3_IDEMPOTENCY_CONFLICT] 写入冲突且无法定位幂等记录");
        }
        support.appendEvent(saveEvent(), aggregateType(), String.valueOf(row.getId()), tenantId,
                Map.of("bizKey", row.getBizKey(), "status", row.getStatus(), "origin", row.getOrigin()));
        return result(row, false);
    }

    public Map<String, Object> act(Long id, String action, String payloadJson) {
        String tenantId = support.requirePermission(permAct());
        T row = requireRow(tenantId, id);
        String before = row.getStatus();
        Integer beforeVersion = row.getVersion();

        if (requiresConfirmation(action)) {
            JsonNode body = support.parseJson(payloadJson);
            String digest = security.confirmDigest(action, aggregateType(), String.valueOf(id), payloadJson);
            confirmations.consume(tenantId, body.path("confirmToken").asText(), action,
                    aggregateType(), String.valueOf(id), digest, support.actorId());
        }

        Map<String, Object> detail = guardAct(row, action, payloadJson);
        D3StateMachine.assertTransition(stateTransitions(), before, row.getStatus());
        row.setVersion(beforeVersion == null ? 1 : beforeVersion + 1);
        row.setUpdatedAt(LocalDateTime.now());

        // 条件更新守住版本：并发下仅一个请求能把 version 从 beforeVersion 推进
        int updated = mapper.update(row, new UpdateWrapper<T>()
                .eq("id", id)
                .eq("tenant_id", tenantId)
                .eq("version", beforeVersion));
        if (updated != 1) {
            throw new ServiceException("[D3_VERSION_CONFLICT] 记录已被并发修改，请刷新后重试");
        }
        support.appendEvent(actEventName(action), aggregateType(), String.valueOf(row.getId()), tenantId, detail);
        Map<String, Object> out = result(row, false);
        out.putAll(detail);
        return out;
    }

    protected T byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new QueryWrapper<T>()
                .eq("tenant_id", tenantId)
                .eq("request_key", requestKey)
                .last("LIMIT 1"));
    }

    protected T requireRow(String tenantId, Long id) {
        if (id == null) {
            throw new ServiceException("[D3_ID_REQUIRED] 记录 ID 不能为空");
        }
        T row = mapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D3_NOT_FOUND] 记录不存在或跨租户");
        }
        return row;
    }

    protected T newRow(String tenantId, String bizKey, String payloadJson, String requestKey, boolean aiOriginated) {
        T row = newEmptyRow();
        row.setTenantId(tenantId);
        row.setBizKey(bizKey);
        row.setStatus("DRAFT");
        row.setOrigin(aiOriginated ? "AI_DRAFT" : "HUMAN");
        row.setPayloadJson(payloadJson == null || payloadJson.isBlank() ? "{}" : payloadJson);
        row.setSnapshotJson("{}");
        row.setVersion(1);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    protected abstract T newEmptyRow();

    protected Map<String, Object> result(T row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("id", row.getId());
        out.put("bizKey", row.getBizKey());
        out.put("status", row.getStatus());
        out.put("origin", row.getOrigin());
        out.put("version", row.getVersion());
        out.put("idempotent", idempotent);
        return out;
    }
}
