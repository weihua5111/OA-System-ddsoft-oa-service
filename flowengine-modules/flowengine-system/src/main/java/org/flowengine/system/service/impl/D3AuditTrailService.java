package org.flowengine.system.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.mapper.D3AuditTrailMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * AI 原生审计账本（§9.3）：同事务写入 fe_ai_audit_log 与 audit_operation_log，
 * audit_operation_log.detail_json 保存完整 §9.3 JSON（含 traceId/runId/stepId/agentId/channel/
 * actorUserId/onBehalfOfUserId/applicantUserId/approverUserIds/inputHash/input/before/after/diff/
 * eventIds/outcome/errorCode/durationMs/modelMeta/createdAt），并可按 traceId 串联查询。
 *
 * <p>现有 fe_ai_audit_log 表无 trace_id/audit_id 列（DDL 迁移不在本次可改范围），
 * 该表落基线指标列，通过 audit_operation_log.detail_json.feAiAuditLogId 与完整审计关联。
 */
@Service
public class D3AuditTrailService {

    private static final AtomicLong FE_AUDIT_ID = new AtomicLong(System.currentTimeMillis() * 1000L);

    /**
     * D-07 管理端点返回脱敏：审计 detail/chain 行中的敏感键（密码/token/secret/证件/银行卡/手机/邮箱/地址等）
     * 在返回前统一替换为 "***"；JSON 字符串字段解析后递归脱敏，非敏感字段保持原值。
     */
    private static final Pattern SENSITIVE_KEY = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|authorization|credential|idcard|id_card|"
                    + "bankcard|bank_card|phone|mobile|email|address)");

    private final D3AuditTrailMapper mapper;
    private final ObjectMapper objectMapper;

    public D3AuditTrailService(D3AuditTrailMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 写入一次 Action/阶段审计。调用方必须处于业务事务内（或失败审计的独立事务内），
     * 审计写失败会抛出异常并让业务事务整体回滚（§9.3 强一致要求）。
     */
    public String record(String tenantId, String action, String traceId, Long userId, String channel,
                         String caller, Long invocationId, Long runId, Long agentId,
                         String paramsDigest, String resultDigest, boolean success,
                         int durationMs, String errorCode, String errorMessage,
                         boolean idempotentReplay, Map<String, Object> extraDetail) {
        String auditId = UUID.randomUUID().toString();
        long feAuditId = FE_AUDIT_ID.incrementAndGet();
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("auditId", auditId);
        detail.put("traceId", traceId);
        detail.put("tenantId", tenantId);
        detail.put("runId", runId);
        detail.put("stepId", extra(extraDetail, "stepId"));
        detail.put("action", action);
        detail.put("actionVersion", extra(extraDetail, "actionVersion"));
        detail.put("capabilityType", extra(extraDetail, "capabilityType"));
        detail.put("risk", extra(extraDetail, "risk"));
        detail.put("channel", channel);
        detail.put("actorUserId", userId);
        detail.put("actorRole", extra(extraDetail, "actorRole"));
        detail.put("onBehalfOfUserId", userId);
        detail.put("applicantUserId", userId);
        detail.put("approverUserIds", extra(extraDetail, "approverUserIds"));
        detail.put("actionProposalId", extra(extraDetail, "actionProposalId"));
        detail.put("idempotencyKey", extra(extraDetail, "requestKey"));
        detail.put("idempotentReplay", idempotentReplay);
        detail.put("inputHash", paramsDigest == null || paramsDigest.isBlank()
                ? null : (paramsDigest.startsWith("sha256:") ? paramsDigest : "sha256:" + paramsDigest));
        detail.put("input", extra(extraDetail, "input"));
        detail.put("ruleResults", extra(extraDetail, "ruleResults"));
        detail.put("preconditionsResult", extra(extraDetail, "preconditionsResult"));
        detail.put("confirmation", extra(extraDetail, "confirmation"));
        detail.put("approval", extra(extraDetail, "approval"));
        detail.put("before", extra(extraDetail, "before"));
        detail.put("after", extra(extraDetail, "after"));
        detail.put("diff", extra(extraDetail, "diff"));
        detail.put("eventIds", extra(extraDetail, "eventIds"));
        detail.put("outboxEventIds", extra(extraDetail, "outboxEventIds"));
        detail.put("outcome", extra(extraDetail, "outcome") == null
                ? (success ? "SUCCESS" : "FAILED") : extra(extraDetail, "outcome"));
        detail.put("errorCode", errorCode);
        detail.put("errorMessage", errorMessage);
        detail.put("durationMs", durationMs);
        detail.put("modelMeta", extra(extraDetail, "modelMeta"));
        detail.put("feAiAuditLogId", feAuditId);
        detail.put("createdAt", now.toString());
        if (extraDetail != null) {
            extraDetail.forEach(detail::putIfAbsent);
        }
        String detailJson = writeJson(detail);
        String bizId = invocationId != null ? String.valueOf(invocationId)
                : (runId != null ? String.valueOf(runId) : auditId);
        String bizCode = truncate(traceId == null ? "" : traceId, 64);
        String summary = truncate(action + "|" + detail.get("outcome")
                + (errorCode == null ? "" : "|" + errorCode), 500);
        mapper.insertOperationLog(auditId, tenantId, "AI-NATIVE", truncate(action, 32), bizId, bizCode,
                summary, detailJson, userId == null ? null : String.valueOf(userId),
                caller == null ? channel : caller, now);
        mapper.insertFeAuditLog(feAuditId, userId, agentId, runId, action,
                paramsDigest == null ? "" : paramsDigest,
                resultDigest == null ? "" : resultDigest,
                success ? "1" : "0", Math.max(0, durationMs), null, errorMessage, tenantId, now);
        return auditId;
    }

    /** 按 traceId 返回审计账本记录（含解析后的 §9.3 detail）。 */
    public Map<String, Object> trace(String tenantId, String traceId) {
        List<Map<String, Object>> rows = mapper.selectOperationLogsByTrace(tenantId, truncate(traceId, 64));
        List<Map<String, Object>> audits = new ArrayList<>();
        List<Object> feIds = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", value(row, "id"));
            item.put("module", value(row, "module"));
            item.put("action", value(row, "action"));
            item.put("bizId", value(row, "biz_id"));
            item.put("bizCode", value(row, "biz_code"));
            item.put("summary", value(row, "summary"));
            item.put("operator", value(row, "operator"));
            item.put("createdAt", value(row, "created_at"));
            Object detailJson = value(row, "detail_json");
            Object parsed = parse(detailJson);
            if (parsed instanceof Map<?, ?> pm && pm.get("feAiAuditLogId") != null) {
                feIds.add(pm.get("feAiAuditLogId"));
            }
            item.put("detail", maskValue(parsed));
            audits.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("traceId", traceId);
        out.put("tenantId", tenantId);
        out.put("count", audits.size());
        out.put("feAiAuditLogIds", feIds);
        out.put("auditLogs", audits);
        return out;
    }

    /**
     * 按 traceId 串联审计链路（D-03）：run → step → approval → action 调用单 → outbox 事件 →
     * audit_operation_log / fe_ai_audit_log。租户从当前上下文强制取（TenantIsolationGuard）。
     */
    public Map<String, Object> traceChain(String traceId) {
        String tenantId = TenantIsolationGuard.requireTenantId();
        Map<String, Object> out = trace(tenantId, traceId);
        List<Long> feIds = new ArrayList<>();
        Object rawIds = out.get("feAiAuditLogIds");
        if (rawIds instanceof List<?> ids) {
            for (Object id : ids) {
                if (id instanceof Number n) {
                    feIds.add(n.longValue());
                }
            }
        }
        Map<String, Object> chain = new LinkedHashMap<>();
        chain.put("runs", maskValue(mapper.selectRunsByTrace(tenantId, traceId)));
        chain.put("steps", maskValue(mapper.selectStepsByTrace(tenantId, traceId)));
        chain.put("approvals", maskValue(mapper.selectApprovalsByTrace(tenantId, traceId)));
        chain.put("actionInvocations", maskValue(mapper.selectInvocationsByTrace(tenantId, traceId)));
        chain.put("outboxEvents", maskValue(mapper.selectOutboxByTrace(tenantId, traceId)));
        chain.put("feAiAuditLogs", maskValue(feIds.isEmpty() ? List.of() : mapper.selectFeAuditLogsByIds(tenantId, feIds)));
        out.put("chain", chain);
        return out;
    }

    /** 递归脱敏：敏感键值替换为 "***"，JSON 字符串解析后仍序列化回字符串以保持原字段类型。 */
    private Object maskValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> masked = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                String key = String.valueOf(e.getKey());
                if (SENSITIVE_KEY.matcher(key).find()) {
                    masked.put(key, e.getValue() == null ? null : "***");
                } else {
                    masked.put(key, maskValue(e.getValue()));
                }
            }
            return masked;
        }
        if (value instanceof List<?> list) {
            List<Object> masked = new ArrayList<>(list.size());
            for (Object item : list) {
                masked.add(maskValue(item));
            }
            return masked;
        }
        if (value instanceof String text) {
            String trimmed = text.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                try {
                    Object parsed = objectMapper.readValue(trimmed, Object.class);
                    return objectMapper.writeValueAsString(maskValue(parsed));
                } catch (Exception ignored) {
                    return text;
                }
            }
            return text;
        }
        return value;
    }

    private static Object extra(Map<String, Object> extra, String key) {
        return extra == null ? null : extra.get(key);
    }

    private static Object value(Map<String, Object> row, String key) {
        if (row.containsKey(key)) {
            return row.get(key);
        }
        if (row.containsKey(key.toUpperCase())) {
            return row.get(key.toUpperCase());
        }
        return null;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("[AUDIT_SERIALIZE_FAILED] 审计数据序列化失败", e);
        }
    }

    private Object parse(Object json) {
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(String.valueOf(json),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
        } catch (Exception e) {
            return String.valueOf(json);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
