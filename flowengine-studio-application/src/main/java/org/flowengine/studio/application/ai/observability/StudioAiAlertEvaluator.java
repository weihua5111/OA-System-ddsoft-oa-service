package org.flowengine.studio.application.ai.observability;

import org.flowengine.studio.application.ai.context.GenerationCostTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Studio AI 生成链路告警评估器（STUDIO-AI-17）。
 * <p>
 * 四类规则（阈值全部来自 {@link StudioAiAlertProperties}，可配置）：
 * <ul>
 *   <li>{@value #RULE_MODEL_TIMEOUT}：时间窗内 MODEL_TIMEOUT 次数达到阈值；</li>
 *   <li>{@value #RULE_FAILURE_RATE}：时间窗内失败率达到阈值且满足最小样本数；</li>
 *   <li>{@value #RULE_COST_SPIKE}：当前窗口估算成本相对上一等长窗口突增（需配置价格表）；</li>
 *   <li>{@value #RULE_QUEUE_BACKLOG}：请求闸门等待队列长度达到阈值。</li>
 * </ul>
 * {@link #evaluate(Instant)} 返回当前触发的告警列表（供看板/门禁/演练核对）；
 * {@link #evaluateAndLog(Instant)} 额外按冷却时间输出 {@code [StudioAiAlert]} 结构化告警日志。
 * 告警只含规则/指标/数值/阈值，不含 prompt 原文与密钥。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Component
public class StudioAiAlertEvaluator {

    public static final String RULE_MODEL_TIMEOUT = "STUDIO-AI-MODEL-TIMEOUT";
    public static final String RULE_FAILURE_RATE = "STUDIO-AI-FAILURE-RATE";
    public static final String RULE_COST_SPIKE = "STUDIO-AI-COST-SPIKE";
    public static final String RULE_QUEUE_BACKLOG = "STUDIO-AI-QUEUE-BACKLOG";

    private static final Logger log = LoggerFactory.getLogger(StudioAiAlertEvaluator.class);

    /** 触发的一条告警（规则维度快照）。 */
    public record FiredAlert(
            String ruleId,
            String severity,
            String metric,
            double value,
            String threshold,
            String window,
            String action
    ) {
        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("ruleId", ruleId);
            map.put("severity", severity);
            map.put("metric", metric);
            map.put("value", value);
            map.put("threshold", threshold);
            map.put("window", window);
            map.put("action", action);
            return map;
        }
    }

    private final StudioAiAlertProperties properties;
    private final StudioAiRuntimeMetrics metrics;
    private final GenerationCostTracker costTracker;
    private final Map<String, Instant> lastLoggedAt = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StudioAiQueueMetricsSource queueMetrics;

    public StudioAiAlertEvaluator(StudioAiAlertProperties properties, StudioAiRuntimeMetrics metrics,
                                  GenerationCostTracker costTracker) {
        this.properties = properties == null ? new StudioAiAlertProperties() : properties;
        this.metrics = metrics == null ? new StudioAiRuntimeMetrics() : metrics;
        this.costTracker = costTracker;
    }

    /** 仅供同包单测/演练装配队列指标来源（生产环境由 Spring 注入 StudioAiConcurrencyGuard）。 */
    void bindQueueMetricsSource(StudioAiQueueMetricsSource source) {
        this.queueMetrics = source;
    }

    public void resetAlertState() {
        lastLoggedAt.clear();
    }

    public List<FiredAlert> evaluate(Instant now) {
        int active = 0;
        int queued = 0;
        int capacity = 0;
        if (queueMetrics != null) {
            try {
                active = queueMetrics.activeCount();
                queued = queueMetrics.queueSize();
                capacity = queueMetrics.queueCapacity();
            } catch (RuntimeException ignored) {
                // 指标来源异常不影响其余规则评估
            }
        }
        return evaluate(now, active, queued, capacity);
    }

    public List<FiredAlert> evaluate(Instant now, int activeRuns, int queueSize, int queueCapacity) {
        List<FiredAlert> fired = new ArrayList<>();
        if (!properties.isEnabled()) {
            return fired;
        }
        Instant at = now == null ? Instant.now() : now;
        int windowSeconds = Math.max(1, properties.getWindowSeconds());
        Instant from = at.minusSeconds(windowSeconds);
        List<StudioAiRuntimeMetrics.RunOutcome> outcomes = metrics.outcomesBetween(from, at);

        long timeoutCount = outcomes.stream()
                .filter(outcome -> "MODEL_TIMEOUT".equals(outcome.errorCode()))
                .count();
        int timeoutThreshold = Math.max(1, properties.getModelTimeoutCount());
        if (timeoutCount >= timeoutThreshold) {
            fired.add(new FiredAlert(RULE_MODEL_TIMEOUT, "P1", "studio.ai.generation.model_timeout.count",
                    timeoutCount, ">=" + timeoutThreshold, windowSeconds + "s",
                    "检查上游模型可用性与超时配置；必要时切换备用模型/提供方并通知值班"));
        }

        long succeeded = outcomes.stream().filter(outcome -> "SUCCEEDED".equals(outcome.status())).count();
        long failed = outcomes.stream().filter(outcome -> "FAILED".equals(outcome.status())).count();
        long considered = succeeded + failed;
        double failureRate = considered == 0 ? 0.0d : (double) failed / (double) considered;
        if (considered >= Math.max(1, properties.getFailureRateMinRuns())
                && failureRate >= properties.getFailureRateThreshold()) {
            fired.add(new FiredAlert(RULE_FAILURE_RATE, "P1", "studio.ai.generation.failure_rate",
                    round4(failureRate), ">=" + properties.getFailureRateThreshold(), windowSeconds + "s",
                    "查看 trace 的 errorCode/step 分布定位失败阶段；必要时降级到经典工作台人工兜底"));
        }

        if (costTracker != null) {
            Instant previousFrom = from.minusSeconds(windowSeconds);
            double currentCost = costTracker.summarizeEvents(null, from, at).estimatedCostUsd();
            double previousCost = costTracker.summarizeEvents(null, previousFrom, from).estimatedCostUsd();
            double minUsd = Math.max(0.0d, properties.getCostSpikeMinUsd());
            double multiplier = Math.max(1.0d, properties.getCostSpikeMultiplier());
            boolean breached = currentCost > 0.0d && currentCost >= minUsd
                    && (previousCost <= 0.0d || currentCost >= previousCost * multiplier);
            if (breached) {
                fired.add(new FiredAlert(RULE_COST_SPIKE, "P2", "studio.ai.cost.estimated_usd.window",
                        currentCost, ">=" + multiplier + "x(prev=" + previousCost + ",min=" + minUsd + " USD)",
                        windowSeconds + "s",
                        "按租户/模型核对成本事件与 token；如异常调整预算阈值或暂停使用高成本模型"));
            }
        }

        int backlogThreshold = Math.max(1, properties.getQueueBacklogThreshold());
        if (queueSize >= backlogThreshold) {
            fired.add(new FiredAlert(RULE_QUEUE_BACKLOG, "P1", "studio.ai.concurrency.queue_size",
                    queueSize, ">=" + backlogThreshold + "(active=" + activeRuns + ",capacity=" + queueCapacity + ")",
                    "instant",
                    "查看 global-max-concurrency/queue-capacity 与运行中 run；扩容或限流并关注慢消费者"));
        }
        return fired;
    }

    /** 评估并按冷却时间输出告警日志；返回当前触发的全部告警。 */
    public List<FiredAlert> evaluateAndLog(Instant now) {
        List<FiredAlert> fired = evaluate(now);
        if (fired.isEmpty()) {
            return fired;
        }
        Instant at = now == null ? Instant.now() : now;
        long cooldown = Math.max(0L, properties.getCooldownSeconds());
        for (FiredAlert alert : fired) {
            Instant last = lastLoggedAt.get(alert.ruleId());
            if (last == null || cooldown == 0L || !at.isBefore(last.plusSeconds(cooldown))) {
                lastLoggedAt.put(alert.ruleId(), at);
                log.warn("[StudioAiAlert] fired ruleId={} severity={} metric={} value={} threshold={} window={} action={}",
                        alert.ruleId(), alert.severity(), alert.metric(), alert.value(), alert.threshold(),
                        alert.window(), alert.action());
            }
        }
        return fired;
    }

    private static double round4(double value) {
        return Math.round(value * 10_000.0d) / 10_000.0d;
    }
}
