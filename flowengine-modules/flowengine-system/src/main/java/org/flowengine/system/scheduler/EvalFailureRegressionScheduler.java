package org.flowengine.system.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.service.impl.EvalOpsActionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 失败样本 24h 回归闭环调度：扫描 failuresJson 中已到期（dueAt<=now）且仍为 OPEN 的失败样本，
 * 对尚未生成回归运行的源 run 调用 EvalOpsActionService 真实重跑其评测套件并落新 run
 * （replay_of=源 run、trace_ref=regression:overdue-24h:{源 runId}），不改写历史 failuresJson。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvalFailureRegressionScheduler {
    private final SysEvalRunMapper runMapper;
    private final EvalOpsActionService evalOps;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelayString = "${flowengine.evalops.failure-regression-sweep-ms:60000}")
    public void sweepOverdueFailures() {
        try {
            int started = TenantHelper.ignore((Supplier<Integer>) this::regressOverdueFailures);
            if (started > 0) log.info("[EvalOps失败回归调度] 到期失败样本生成回归运行 {} 个", started);
        } catch (Exception e) {
            log.error("[EvalOps失败回归调度] 扫描到期失败样本失败", e);
        }
    }

    /** 供单测直调：返回本轮新生成的回归运行数。 */
    public int regressOverdueFailures() {
        LocalDateTime now = LocalDateTime.now();
        List<SysEvalRun> runs = runMapper.selectList(new LambdaQueryWrapper<SysEvalRun>()
            .orderByDesc(SysEvalRun::getRunId).last("limit 200"));
        if (runs == null) return 0;
        int started = 0;
        for (SysEvalRun source : runs) {
            if (source == null || source.getRunId() == null) continue;
            if (!hasOverdueOpenFailure(source, now)) continue;
            String traceRef = EvalOpsActionService.REGRESSION_TRACE_PREFIX + source.getRunId();
            Long existing = runMapper.selectCount(new LambdaQueryWrapper<SysEvalRun>()
                .eq(SysEvalRun::getTenantId, source.getTenantId())
                .eq(SysEvalRun::getReplayOf, source.getRunId())
                .eq(SysEvalRun::getTraceRef, traceRef));
            if (existing != null && existing > 0) continue;
            Map<String, Object> res = evalOps.runOverdueRegression(source);
            if (res != null && Boolean.TRUE.equals(res.get("started"))) started++;
        }
        return started;
    }

    private boolean hasOverdueOpenFailure(SysEvalRun run, LocalDateTime now) {
        List<Object> failures = parseList(run.getFailuresJson());
        for (Object o : failures) {
            if (!(o instanceof Map<?, ?> m)) continue;
            String status = m.get("status") == null ? "" : String.valueOf(m.get("status"));
            if (!"OPEN".equalsIgnoreCase(status)) continue;
            Object dueAt = m.get("dueAt");
            if (dueAt == null) continue;
            try {
                if (!LocalDateTime.parse(String.valueOf(dueAt)).isAfter(now)) return true;
            } catch (Exception ignored) {
                // 无法解析的 dueAt 不视为到期，保持原样
            }
        }
        return false;
    }

    private List<Object> parseList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Object>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
