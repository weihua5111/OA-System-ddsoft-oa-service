package org.flowengine.studio.application.ai.observability;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.flowengine.studio.application.ai.context.GenerationCostTracker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-17 可观测性单元验收：
 * ① trace 适配器输出完整结构化字段（traceId/runId/step/耗时/token/错误码）且不含敏感原文；
 * ② 链路 traceId 优先取 MDC，缺失回退 runId；
 * ③ 四类告警规则（模型超时/失败率/成本突增/队列积压）按阈值触发、阈值可配置、关闭开关生效；
 * ④ 终态 trace 到达后触发告警日志；
 * ⑤ 把告警演练结果写入原始证据（target/ai17-evidence/alert-drill.json，可用 -Dstudio.ai17.alert.out 覆盖）。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Tag("local")
class StudioAiObservabilityTest {

    private static final List<Map<String, Object>> RULE_DRILLS =
            Collections.synchronizedList(new ArrayList<>());

    @BeforeAll
    static void clearDrills() {
        RULE_DRILLS.clear();
    }

    @AfterAll
    static void writeAlertDrill() {
        List<String> order = List.of(
                StudioAiAlertEvaluator.RULE_MODEL_TIMEOUT,
                StudioAiAlertEvaluator.RULE_FAILURE_RATE,
                StudioAiAlertEvaluator.RULE_COST_SPIKE,
                StudioAiAlertEvaluator.RULE_QUEUE_BACKLOG);
        List<Map<String, Object>> sorted = new ArrayList<>();
        for (String ruleId : order) {
            synchronized (RULE_DRILLS) {
                RULE_DRILLS.stream().filter(r -> ruleId.equals(r.get("ruleId"))).findFirst().ifPresent(sorted::add);
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", "studio.ai17-alert-drill/v1");
        payload.put("generatedAt", java.time.OffsetDateTime.now().toString());
        payload.put("configPrefix", "flowengine.studio.ai.alerts");
        payload.put("rules", sorted);
        payload.put("allRulesTriggerable", sorted.size() == order.size()
                && sorted.stream().allMatch(r -> Boolean.TRUE.equals(r.get("breachFired"))
                && Boolean.FALSE.equals(r.get("normalFired"))));
        String target = System.getProperty("studio.ai17.alert.out");
        Path out = (target == null || target.isBlank())
                ? Path.of("target", "ai17-evidence", "alert-drill.json")
                : Path.of(target);
        try {
            if (out.getParent() != null) {
                Files.createDirectories(out.getParent());
            }
            Files.writeString(out, toJson(payload), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("写入告警演练证据失败: " + out, e);
        }
    }

    private static void recordRuleDrill(String ruleId, String metric, String property,
                                        double normalValue, boolean normalFired,
                                        double breachValue, boolean breachFired,
                                        boolean thresholdConfigurable) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("ruleId", ruleId);
        item.put("metric", metric);
        item.put("thresholdProperty", property);
        item.put("normalValue", normalValue);
        item.put("normalFired", normalFired);
        item.put("breachValue", breachValue);
        item.put("breachFired", breachFired);
        item.put("thresholdConfigurable", thresholdConfigurable);
        RULE_DRILLS.add(item);
    }

    private static String captureTraceLog(LoggingGenerationTraceAdapter adapter, GenerationTraceStep step) {
        Logger logger = (Logger) LoggerFactory.getLogger(LoggingGenerationTraceAdapter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            adapter.record(step);
            assertEquals(1, appender.list.size(), "trace 记录应输出 1 条结构化日志");
            return appender.list.get(0).getFormattedMessage();
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void traceAdapterLogsCompleteStructuredFieldsWithoutSecrets() {
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        LoggingGenerationTraceAdapter adapter = new LoggingGenerationTraceAdapter(metrics);
        GenerationTraceStep step = new GenerationTraceStep("trace-obs-1", "run-obs-1", 4,
                GenerationTraceStep.TERMINAL_STEP, "FAILED", 900L, 900L, 120, 30, "MODEL_TIMEOUT");

        String line = captureTraceLog(adapter, step);

        assertTrue(line.contains("[StudioAiGen][trace]"), line);
        assertTrue(line.contains("traceId=trace-obs-1"), line);
        assertTrue(line.contains("runId=run-obs-1"), line);
        assertTrue(line.contains("seq=4"), line);
        assertTrue(line.contains("step=terminal"), line);
        assertTrue(line.contains("status=FAILED"), line);
        assertTrue(line.contains("offsetMs=900"), line);
        assertTrue(line.contains("durationMs=900"), line);
        assertTrue(line.contains("promptTokens=120"), line);
        assertTrue(line.contains("completionTokens=30"), line);
        assertTrue(line.contains("errorCode=MODEL_TIMEOUT"), line);
        assertFalse(line.contains("prompt="), line);
        assertFalse(line.contains("sk-"), line);
        assertFalse(line.contains("Bearer "), line);
        assertFalse(line.contains("password"), line);

        List<GenerationTraceStep> steps = metrics.stepsForRun("run-obs-1");
        assertEquals(1, steps.size());
        assertEquals("MODEL_TIMEOUT", steps.get(0).errorCode());
        List<StudioAiRuntimeMetrics.RunOutcome> outcomes = metrics.outcomes();
        assertEquals(1, outcomes.size());
        assertEquals("FAILED", outcomes.get(0).status());
        assertEquals(120, outcomes.get(0).promptTokens());
        assertEquals(900L, outcomes.get(0).latencyMs());
        Map<String, Object> map = step.toMap();
        assertEquals(List.of("traceId", "runId", "seq", "step", "status", "offsetMs", "durationMs",
                "promptTokens", "completionTokens", "errorCode"), new ArrayList<>(map.keySet()));
    }

    @Test
    void resolveTraceIdPrefersMdcAndFallsBackToRunId() {
        try {
            MDC.put("traceId", "trace-mdc-77");
            assertEquals("trace-mdc-77", GenerationTracePort.resolveTraceId("run-fallback"));
        } finally {
            MDC.remove("traceId");
        }
        assertEquals("run-fallback", GenerationTracePort.resolveTraceId("run-fallback"));
    }

    @Test
    void terminalTraceTriggersAlertEvaluatorAndAlertLog() {
        StudioAiAlertProperties properties = new StudioAiAlertProperties();
        properties.setModelTimeoutCount(1);
        properties.setFailureRateMinRuns(10);
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        GenerationCostTracker tracker = new GenerationCostTracker(new ContextProperties());
        StudioAiAlertEvaluator evaluator = new StudioAiAlertEvaluator(properties, metrics, tracker);
        LoggingGenerationTraceAdapter adapter = new LoggingGenerationTraceAdapter(metrics);
        adapter.bindAlertEvaluator(evaluator);

        Logger alertLogger = (Logger) LoggerFactory.getLogger(StudioAiAlertEvaluator.class);
        ListAppender<ILoggingEvent> alertAppender = new ListAppender<>();
        alertAppender.start();
        alertLogger.addAppender(alertAppender);
        try {
            adapter.record(new GenerationTraceStep("trace-a", "run-alert-1", 2,
                    GenerationTraceStep.TERMINAL_STEP, "FAILED", 50L, 50L, 10, 5, "MODEL_TIMEOUT"));
            assertEquals(1, alertAppender.list.size(), "终态 trace 应触发告警日志");
            String alertLine = alertAppender.list.get(0).getFormattedMessage();
            assertTrue(alertLine.contains("fired ruleId=STUDIO-AI-MODEL-TIMEOUT"), alertLine);
            assertTrue(alertLine.contains("severity=P1"), alertLine);
            assertFalse(alertLine.contains("sk-"), alertLine);
        } finally {
            alertLogger.detachAppender(alertAppender);
            alertAppender.stop();
        }
    }

    @Test
    void modelTimeoutRuleFiresWhenWindowCountReachesThresholdAndIsConfigurable() {
        StudioAiAlertProperties properties = new StudioAiAlertProperties();
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        StudioAiAlertEvaluator evaluator = new StudioAiAlertEvaluator(properties, metrics,
                new GenerationCostTracker(new ContextProperties()));
        Instant now = Instant.parse("2026-12-29T00:01:00Z");

        metrics.recordOutcome(outcome("run-t1", "FAILED", "MODEL_TIMEOUT", 10, 5, now.minusSeconds(20)));
        metrics.recordOutcome(outcome("run-t2", "FAILED", "MODEL_TIMEOUT", 10, 5, now.minusSeconds(10)));
        List<StudioAiAlertEvaluator.FiredAlert> normal = evaluator.evaluate(now, 0, 0, 128);
        boolean normalFired = hasRule(normal, StudioAiAlertEvaluator.RULE_MODEL_TIMEOUT);
        assertFalse(normalFired, "2 次超时未达默认阈值 3 不应触发");

        metrics.recordOutcome(outcome("run-t3", "FAILED", "MODEL_TIMEOUT", 10, 5, now.minusSeconds(5)));
        List<StudioAiAlertEvaluator.FiredAlert> breach = evaluator.evaluate(now, 0, 0, 128);
        boolean breachFired = hasRule(breach, StudioAiAlertEvaluator.RULE_MODEL_TIMEOUT);
        assertTrue(breachFired, "3 次超时应触发模型超时告警");

        properties.setModelTimeoutCount(4);
        boolean configurable = !hasRule(evaluator.evaluate(now, 0, 0, 128), StudioAiAlertEvaluator.RULE_MODEL_TIMEOUT);
        assertTrue(configurable, "阈值上调为 4 后 3 次超时不应再触发（阈值可配置）");
        properties.setModelTimeoutCount(3);

        recordRuleDrill(StudioAiAlertEvaluator.RULE_MODEL_TIMEOUT, "studio.ai.generation.model_timeout.count",
                "model-timeout-count", 2, normalFired, 3, breachFired, configurable);
    }

    @Test
    void failureRateRuleRespectsMinSamplesAndConfigurableThreshold() {
        StudioAiAlertProperties properties = new StudioAiAlertProperties();
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        StudioAiAlertEvaluator evaluator = new StudioAiAlertEvaluator(properties, metrics,
                new GenerationCostTracker(new ContextProperties()));
        Instant now = Instant.parse("2026-12-29T00:01:00Z");

        for (int i = 0; i < 4; i++) {
            metrics.recordOutcome(outcome("run-s" + i, "SUCCEEDED", null, 10, 5, now.minusSeconds(60 - i)));
        }
        List<StudioAiAlertEvaluator.FiredAlert> normal = evaluator.evaluate(now, 0, 0, 128);
        boolean normalFired = hasRule(normal, StudioAiAlertEvaluator.RULE_FAILURE_RATE);
        assertFalse(normalFired, "全部成功不应触发失败率告警");

        metrics.recordOutcome(outcome("run-f1", "FAILED", "MODEL_UPSTREAM_ERROR", 10, 0, now.minusSeconds(10)));
        List<StudioAiAlertEvaluator.FiredAlert> breach = evaluator.evaluate(now, 0, 0, 128);
        boolean breachFired = hasRule(breach, StudioAiAlertEvaluator.RULE_FAILURE_RATE);
        assertTrue(breachFired, "5 条样本中 1 条失败（20% >= 20%）应触发失败率告警");

        properties.setFailureRateThreshold(0.5d);
        boolean configurable = !hasRule(evaluator.evaluate(now, 0, 0, 128), StudioAiAlertEvaluator.RULE_FAILURE_RATE);
        assertTrue(configurable, "阈值上调为 0.5 后 20% 失败率不应触发（阈值可配置）");
        properties.setFailureRateThreshold(0.2d);

        recordRuleDrill(StudioAiAlertEvaluator.RULE_FAILURE_RATE, "studio.ai.generation.failure_rate",
                "failure-rate-threshold", 0.0d, normalFired, 0.2d, breachFired, configurable);
    }

    @Test
    void costSpikeRuleFiresOnConfiguredPriceJumpAndStaysSilentWhenPricesUnset() {
        Instant now = Instant.parse("2026-12-29T00:10:00Z");
        // 未配置价格表（默认 0）：即使 token 暴涨，估算成本恒 0，不触发（与 CostBudgetGuard 口径一致）
        StudioAiRuntimeMetrics unsetMetrics = new StudioAiRuntimeMetrics();
        GenerationCostTracker unsetTracker = new GenerationCostTracker(new ContextProperties());
        unsetTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-u1", "mock:model-a", "SUCCEEDED",
                0, 0, 100, now.minusSeconds(400)));
        unsetTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-u2", "mock:model-a", "SUCCEEDED",
                500_000, 0, 100, now.minusSeconds(30)));
        StudioAiAlertEvaluator unsetEvaluator = new StudioAiAlertEvaluator(new StudioAiAlertProperties(),
                unsetMetrics, unsetTracker);
        assertFalse(hasRule(unsetEvaluator.evaluate(now, 0, 0, 128), StudioAiAlertEvaluator.RULE_COST_SPIKE),
                "价格表未配置时成本恒 0，不应误报成本突增");

        ContextProperties priced = new ContextProperties();
        ContextProperties.ModelPrice price = new ContextProperties.ModelPrice();
        price.setInputPer1k(1.0d);
        price.setOutputPer1k(2.0d);
        priced.getModelPrices().put("mock:model-a", price);

        // 正常：上一窗口 1000 tokens($1.0)，当前窗口 2000 tokens($2.0)，倍率 2 < 3 不触发
        StudioAiRuntimeMetrics normalMetrics = new StudioAiRuntimeMetrics();
        GenerationCostTracker normalTracker = new GenerationCostTracker(priced);
        normalTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-n1", "mock:model-a", "SUCCEEDED",
                1000, 0, 100, now.minusSeconds(400)));
        normalTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-n2", "mock:model-a", "SUCCEEDED",
                2000, 0, 100, now.minusSeconds(30)));
        StudioAiAlertProperties normalProps = new StudioAiAlertProperties();
        StudioAiAlertEvaluator normalEvaluator = new StudioAiAlertEvaluator(normalProps, normalMetrics, normalTracker);
        boolean normalFired = hasRule(normalEvaluator.evaluate(now, 0, 0, 128), StudioAiAlertEvaluator.RULE_COST_SPIKE);
        assertFalse(normalFired, "成本倍率 2x 未达到 3x 阈值不应触发");

        // 突增：上一窗口 1000 tokens($1.0)，当前窗口 5000 tokens($5.0)，倍率 5x >= 3x 且 >= 最小金额 0.5 触发
        StudioAiRuntimeMetrics breachMetrics = new StudioAiRuntimeMetrics();
        GenerationCostTracker breachTracker = new GenerationCostTracker(priced);
        breachTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-b1", "mock:model-a", "SUCCEEDED",
                1000, 0, 100, now.minusSeconds(400)));
        breachTracker.record(new GenerationCostTracker.CostEvent("t", 1L, "run-b2", "mock:model-a", "SUCCEEDED",
                5000, 0, 100, now.minusSeconds(30)));
        StudioAiAlertProperties breachProps = new StudioAiAlertProperties();
        StudioAiAlertEvaluator breachEvaluator = new StudioAiAlertEvaluator(breachProps, breachMetrics, breachTracker);
        List<StudioAiAlertEvaluator.FiredAlert> breach = breachEvaluator.evaluate(now, 0, 0, 128);
        boolean breachFired = hasRule(breach, StudioAiAlertEvaluator.RULE_COST_SPIKE);
        assertTrue(breachFired, "成本 5x 突增应触发成本突增告警");

        breachProps.setCostSpikeMultiplier(10.0d);
        boolean configurable = !hasRule(breachEvaluator.evaluate(now, 0, 0, 128),
                StudioAiAlertEvaluator.RULE_COST_SPIKE);
        assertTrue(configurable, "倍数阈值上调为 10x 后 5x 不应触发（阈值可配置）");
        breachProps.setCostSpikeMultiplier(3.0d);

        recordRuleDrill(StudioAiAlertEvaluator.RULE_COST_SPIKE, "studio.ai.cost.estimated_usd.window",
                "cost-spike-multiplier", 2.0d, normalFired, 5.0d, breachFired, configurable);
    }

    @Test
    void queueBacklogRuleFiresFromQueueMetricsSourceAndIsConfigurable() {
        StudioAiAlertProperties properties = new StudioAiAlertProperties();
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        StudioAiAlertEvaluator evaluator = new StudioAiAlertEvaluator(properties, metrics,
                new GenerationCostTracker(new ContextProperties()));
        int[] queueState = new int[]{32, 63, 128};
        evaluator.bindQueueMetricsSource(new StudioAiQueueMetricsSource() {
            @Override
            public int activeCount() {
                return queueState[0];
            }

            @Override
            public int queueSize() {
                return queueState[1];
            }

            @Override
            public int queueCapacity() {
                return queueState[2];
            }
        });
        Instant now = Instant.parse("2026-12-29T00:11:00Z");

        boolean normalFired = hasRule(evaluator.evaluate(now), StudioAiAlertEvaluator.RULE_QUEUE_BACKLOG);
        assertFalse(normalFired, "排队 63 < 阈值 64 不应触发队列积压告警");

        queueState[1] = 64;
        boolean breachFired = hasRule(evaluator.evaluate(now), StudioAiAlertEvaluator.RULE_QUEUE_BACKLOG);
        assertTrue(breachFired, "排队 64 >= 阈值 64 应触发队列积压告警");

        properties.setQueueBacklogThreshold(65);
        boolean configurable = !hasRule(evaluator.evaluate(now), StudioAiAlertEvaluator.RULE_QUEUE_BACKLOG);
        assertTrue(configurable, "阈值上调为 65 后排队 64 不应触发（阈值可配置）");
        properties.setQueueBacklogThreshold(64);

        recordRuleDrill(StudioAiAlertEvaluator.RULE_QUEUE_BACKLOG, "studio.ai.concurrency.queue_size",
                "queue-backlog-threshold", 63, normalFired, 64, breachFired, configurable);
    }

    @Test
    void disabledAlertSwitchSuppressesAllRules() {
        StudioAiAlertProperties properties = new StudioAiAlertProperties();
        properties.setEnabled(false);
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        Instant now = Instant.parse("2026-12-29T00:12:00Z");
        for (int i = 0; i < 5; i++) {
            metrics.recordOutcome(outcome("run-d" + i, "FAILED", "MODEL_TIMEOUT", 10, 0, now.minusSeconds(5)));
        }
        StudioAiAlertEvaluator evaluator = new StudioAiAlertEvaluator(properties, metrics,
                new GenerationCostTracker(new ContextProperties()));
        assertTrue(evaluator.evaluate(now, 10, 100, 128).isEmpty(), "关闭开关后不应产生任何告警");
    }

    private static StudioAiRuntimeMetrics.RunOutcome outcome(String runId, String status, String errorCode,
                                                              int promptTokens, int completionTokens, Instant at) {
        return new StudioAiRuntimeMetrics.RunOutcome(runId, status, errorCode, promptTokens, completionTokens,
                100L, at);
    }

    private static boolean hasRule(List<StudioAiAlertEvaluator.FiredAlert> alerts, String ruleId) {
        return alerts.stream().anyMatch(alert -> ruleId.equals(alert.ruleId()));
    }

    private static String toJson(Object value) {
        StringBuilder out = new StringBuilder();
        writeJson(out, value);
        return out.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeJson(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else if (value instanceof String text) {
            out.append('"');
            for (char c : text.toCharArray()) {
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
            out.append('"');
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeJson(out, String.valueOf(entry.getKey()));
                out.append(':');
                writeJson(out, entry.getValue());
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            boolean first = true;
            for (Object item : list) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeJson(out, item);
            }
            out.append(']');
        } else {
            writeJson(out, String.valueOf(value));
        }
    }
}
