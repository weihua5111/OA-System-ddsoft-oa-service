package org.flowengine.studio.application.ai.observability;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Studio AI 生成链路进程内运行时指标（STUDIO-AI-17）：
 * <ul>
 *   <li>有界保留最近的逐步 trace（默认最多 {@value #MAX_STEPS} 条），供看板/排障/演练读取；</li>
 *   <li>有界保留最近 run 终态结果（默认最多 {@value #MAX_OUTCOMES} 条：状态、错误码、token、耗时、时间），
 *       供告警评估计算窗口内失败率/超时次数；</li>
 *   <li>只存结构化计数与耗时，不存 prompt/模型输出/密钥；超出上限丢弃最旧记录，防止无界增长。</li>
 * </ul>
 * 长期指标聚合仍以 {@code studio_ai_generation} 行与 {@code GenerationCostTracker} 成本事件为准。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Component
public class StudioAiRuntimeMetrics {

    public static final int MAX_STEPS = 5_000;
    public static final int MAX_OUTCOMES = 2_000;

    /** run 终态观测值（告警评估输入）。 */
    public record RunOutcome(
            String runId,
            String status,
            String errorCode,
            int promptTokens,
            int completionTokens,
            long latencyMs,
            Instant occurredAt
    ) {
        public RunOutcome {
            runId = runId == null ? "" : runId;
            status = status == null ? "" : status;
            errorCode = errorCode == null || errorCode.isBlank() ? null : errorCode.trim();
            promptTokens = Math.max(0, promptTokens);
            completionTokens = Math.max(0, completionTokens);
            latencyMs = Math.max(0L, latencyMs);
            occurredAt = occurredAt == null ? Instant.EPOCH : occurredAt;
        }
    }

    private final Deque<GenerationTraceStep> steps = new ArrayDeque<>();
    private final Deque<RunOutcome> outcomes = new ArrayDeque<>();

    /** 记录一条 trace 步骤；终态步骤额外生成一条 run 终态观测。 */
    public synchronized void record(GenerationTraceStep step) {
        if (step == null) {
            return;
        }
        steps.addLast(step);
        while (steps.size() > MAX_STEPS) {
            steps.removeFirst();
        }
        if (step.terminal()) {
            outcomes.addLast(new RunOutcome(step.runId(), step.status(), step.errorCode(),
                    step.promptTokens(), step.completionTokens(), step.offsetMs(), Instant.now()));
            while (outcomes.size() > MAX_OUTCOMES) {
                outcomes.removeFirst();
            }
        }
    }

    /** 直接记录 run 终态观测（用于告警评估与演练构造固定时间窗数据）。 */
    public synchronized void recordOutcome(RunOutcome outcome) {
        if (outcome == null) {
            return;
        }
        outcomes.addLast(outcome);
        while (outcomes.size() > MAX_OUTCOMES) {
            outcomes.removeFirst();
        }
    }

    public synchronized List<GenerationTraceStep> steps() {
        return new ArrayList<>(steps);
    }

    public synchronized List<GenerationTraceStep> stepsForRun(String runId) {
        List<GenerationTraceStep> out = new ArrayList<>();
        if (runId == null) {
            return out;
        }
        for (GenerationTraceStep step : steps) {
            if (runId.equals(step.runId())) {
                out.add(step);
            }
        }
        return out;
    }

    public synchronized List<RunOutcome> outcomes() {
        return new ArrayList<>(outcomes);
    }

    public synchronized List<RunOutcome> outcomesBetween(Instant fromInclusive, Instant toInclusive) {
        List<RunOutcome> out = new ArrayList<>();
        for (RunOutcome outcome : outcomes) {
            Instant at = outcome.occurredAt();
            if (fromInclusive != null && at.isBefore(fromInclusive)) {
                continue;
            }
            if (toInclusive != null && at.isAfter(toInclusive)) {
                continue;
            }
            out.add(outcome);
        }
        return out;
    }

    public synchronized void clear() {
        steps.clear();
        outcomes.clear();
    }
}
