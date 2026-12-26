package org.flowengine.system.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysReleasePlan;
import org.flowengine.system.mapper.SysReleasePlanMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 评测发布自动回滚调度：扫描到期 rollbackDueAt 的未完成发布（SHADOW/GRAY）。
 * 仅在指标异常（对比 baseline/candidate 越界）或显式 rollbackRequested 标记时才回滚；
 * 到期未上报指标时标 METRICS_MISSING 升级人工，而不是静默回滚或静默通过；
 * 已上报健康指标的到期计划保留 SHADOW/GRAY 并关闭观察窗口（rollbackDueAt 置空）。
 * 幂等：已 ROLLED_BACK / METRICS_MISSING / 未到期 / rollbackDueAt 为空 / 窗口已关闭的行不会被重复更新。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReleaseRollbackScheduler {
    public static final String ROLLBACK_REASON = "scheduled_rollback_metric_regression";
    public static final String EXPLICIT_ROLLBACK_REASON = "rollback_requested_explicit";
    public static final String METRICS_MISSING_STATUS = "METRICS_MISSING";
    public static final String METRICS_MISSING_REASON = "metrics_missing_escalated_to_human";
    public static final String REPORTED_AT_KEY = "_reportedAt";
    public static final String WINDOW_EVALUATED_KEY = "_windowEvaluatedAt";
    private static final String ROLLBACK_REQUESTED_KEY = "rollbackRequested";

    private final SysReleasePlanMapper releaseMapper;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelayString = "${flowengine.evalops.rollback-sweep-ms:15000}")
    public void sweepExpiredReleases() {
        try {
            int rolled = TenantHelper.ignore((Supplier<Integer>) this::rollbackExpiredReleases);
            if (rolled > 0) log.info("[EvalOps回滚调度] 指标异常/显式请求到期回滚 {} 个发布计划", rolled);
        } catch (Exception e) {
            log.error("[EvalOps回滚调度] 扫描到期发布失败", e);
        }
    }

    /** 供单测直调：返回本轮真实回滚的计划数（不含 METRICS_MISSING 升级与健康窗口关闭）。 */
    public int rollbackExpiredReleases() {
        LocalDateTime now = LocalDateTime.now();
        List<SysReleasePlan> due = releaseMapper.selectList(new LambdaQueryWrapper<SysReleasePlan>()
            .in(SysReleasePlan::getStatus, List.of("SHADOW", "GRAY"))
            .isNotNull(SysReleasePlan::getRollbackDueAt)
            .le(SysReleasePlan::getRollbackDueAt, now));
        int rolled = 0;
        if (due == null) return 0;
        for (SysReleasePlan p : due) {
            if (p == null) continue;
            if (!"SHADOW".equals(p.getStatus()) && !"GRAY".equals(p.getStatus())) continue;
            if (p.getRollbackDueAt() == null || p.getRollbackDueAt().isAfter(now)) continue;
            Map<String, Object> base = parse(p.getBaselineMetrics());
            Map<String, Object> cand = parse(p.getCandidateMetrics());
            boolean explicit = Boolean.TRUE.equals(cand.get(ROLLBACK_REQUESTED_KEY));
            boolean reported = cand.containsKey(REPORTED_AT_KEY);
            double baseErr = num(base.get("errorRate"), 0.0), candErr = num(cand.get("errorRate"), 0.0);
            double baseSucc = num(base.get("successRate"), 1.0), candSucc = num(cand.get("successRate"), 0.0);
            double threshold = p.getAutoRollbackThreshold() == null ? 0.1 : p.getAutoRollbackThreshold().doubleValue();
            boolean hasMetricValues = cand.get("errorRate") != null || cand.get("successRate") != null;
            boolean abnormal = hasMetricValues && (candErr > baseErr + threshold || candSucc < baseSucc - threshold);
            if (explicit) {
                p.setStatus("ROLLED_BACK");
                p.setRolledBackReason(EXPLICIT_ROLLBACK_REASON);
                p.setUpdatedAt(now);
                releaseMapper.updateById(p);
                rolled++;
                continue;
            }
            if (abnormal) {
                p.setStatus("ROLLED_BACK");
                p.setRolledBackReason(ROLLBACK_REASON);
                p.setUpdatedAt(now);
                releaseMapper.updateById(p);
                rolled++;
                continue;
            }
            if (!reported) {
                // 到期仍未上报指标：不静默回滚，也不静默放行，标 METRICS_MISSING 升级人工。
                p.setStatus(METRICS_MISSING_STATUS);
                p.setRolledBackReason(METRICS_MISSING_REASON);
                p.setUpdatedAt(now);
                releaseMapper.updateById(p);
                continue;
            }
            // 已上报且指标健康：不回滚，保留 SHADOW/GRAY，关闭观察窗口避免重复扫描。
            cand.put(WINDOW_EVALUATED_KEY, now.toString());
            p.setCandidateMetrics(write(cand));
            p.setRollbackDueAt(null);
            p.setUpdatedAt(now);
            releaseMapper.updateById(p);
        }
        return rolled;
    }

    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String write(Object o) {
        try { return objectMapper.writeValueAsString(o); }
        catch (Exception e) { return "{}"; }
    }

    private double num(Object o, double d) {
        try { return o == null ? d : Double.parseDouble(String.valueOf(o)); }
        catch (Exception e) { return d; }
    }
}
