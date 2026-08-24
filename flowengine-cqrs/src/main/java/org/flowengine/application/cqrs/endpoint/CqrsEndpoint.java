package org.flowengine.application.cqrs.endpoint;

import lombok.RequiredArgsConstructor;
import org.flowengine.application.cqrs.CqrsDispatcher;
import org.flowengine.application.cqrs.audit.AuditRecord;
import org.flowengine.application.cqrs.audit.CqrsAuditLogger;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.executor.AsyncCommandExecutor;
import org.flowengine.application.cqrs.executor.BatchCommandExecutor;
import org.flowengine.application.cqrs.executor.ScheduledCommandExecutor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CQRS 监控端点（Spring Boot Actuator 集成）
 * <p>
 * 访问路径：{@code /actuator/cqrs}
 * <p>
 * 提供的操作：
 * <ul>
 *   <li>GET /actuator/cqrs - 查看指标、路由、调度器状态</li>
 *   <li>POST /actuator/cqrs - 重置指标 / 关闭调度器 / 查看最近审计</li>
 * </ul>
 * <p>
 * 注意：endpoint 仅暴露概要配置（如 enabled 标志），不暴露敏感内部配置（如完整 retry/circuitBreaker 参数）。
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@Component
@Endpoint(id = "cqrs")
@RequiredArgsConstructor
public class CqrsEndpoint {

    private final CqrsMetrics metrics;
    private final CqrsDispatcher dispatcher;
    private final CqrsAuditLogger auditLogger;
    private final CqrsProperties properties;
    private final AsyncCommandExecutor asyncExecutor;
    private final ScheduledCommandExecutor scheduledExecutor;
    private final BatchCommandExecutor batchExecutor;

    /**
     * GET /actuator/cqrs - 全量信息
     */
    @ReadOperation
    public Map<String, Object> info() {
        Map<String, Object> info = new HashMap<>();
        info.put("enabled", properties.isEnabled());
        // 仅暴露功能开关，不暴露详细配置
        Map<String, Object> flags = new HashMap<>();
        flags.put("auditEnabled", properties.isAuditEnabled());
        flags.put("circuitBreakerEnabled", properties.isCircuitBreakerEnabled());
        flags.put("rateLimiterEnabled", properties.isRateLimiterEnabled());
        flags.put("transactionEnabled", properties.isTransactionEnabled());
        flags.put("asyncEnabled", properties.isAsyncEnabled());
        info.put("flags", flags);
        info.put("metrics", metrics.snapshot());
        info.put("routes", dispatcher.getRouteSnapshot());
        info.put("asyncExecutor", asyncExecutor.health());
        info.put("scheduler", Map.of(
                "pending", scheduledExecutor.getPendingCount(),
                "scheduled", scheduledExecutor.getScheduledCount(),
                "executed", scheduledExecutor.getExecutedCount()
        ));
        info.put("recentAudits", auditLogger.getRecent(10));
        info.put("batchExecutor", Map.of(
                "availableStrategies", List.of("SEQUENTIAL", "PARALLEL", "FAIL_FAST_PARALLEL")
        ));
        return info;
    }

    /**
     * POST /actuator/cqrs - 操作端点
     *
     * 支持：
     * - action=reset - 重置指标
     * - action=clearAudits - 清空审计日志
     * - action=viewAudits&limit=20 - 查看最近审计
     */
    @WriteOperation
    public Map<String, Object> invoke(Map<String, Object> body) {
        if (body == null) {
            body = Map.of();
        }
        Map<String, Object> result = new HashMap<>();
        String action = (String) body.getOrDefault("action", "");
        switch (action) {
            case "reset" -> {
                metrics.reset();
                result.put("status", "ok");
                result.put("message", "metrics reset");
            }
            case "clearAudits" -> {
                auditLogger.clear();
                result.put("status", "ok");
                result.put("message", "audits cleared");
            }
            case "viewAudits" -> {
                int limit = toInt(body.get("limit"), 10, 1, 1000);
                List<AuditRecord> recent = auditLogger.getRecent(limit);
                result.put("status", "ok");
                result.put("records", recent);
            }
            case "viewFailures" -> {
                int limit = toInt(body.get("limit"), 10, 1, 1000);
                List<AuditRecord> failures = auditLogger.getRecentFailures(limit);
                result.put("status", "ok");
                result.put("records", failures);
            }
            case "findByTraceId" -> {
                String traceId = (String) body.get("traceId");
                if (traceId == null || traceId.isEmpty()) {
                    result.put("status", "error");
                    result.put("message", "traceId 不能为空");
                } else {
                    result.put("status", "ok");
                    result.put("records", auditLogger.findByTraceId(traceId));
                }
            }
            case "findByCommandId" -> {
                String commandId = (String) body.get("commandId");
                if (commandId == null || commandId.isEmpty()) {
                    result.put("status", "error");
                    result.put("message", "commandId 不能为空");
                } else {
                    result.put("status", "ok");
                    result.put("records", auditLogger.findByCommandId(commandId));
                }
            }
            default -> {
                result.put("status", "error");
                result.put("message", "unknown action: " + action);
                result.put("supportedActions", List.of(
                        "reset", "clearAudits", "viewAudits",
                        "viewFailures", "findByTraceId", "findByCommandId"
                ));
            }
        }
        return result;
    }

    /**
     * 安全转换为 int（带边界保护）
     */
    private int toInt(Object value, int defaultValue, int min, int max) {
        if (value == null) return defaultValue;
        try {
            int v = value instanceof Number n ? n.intValue() : Integer.parseInt(value.toString());
            return Math.max(min, Math.min(max, v));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
