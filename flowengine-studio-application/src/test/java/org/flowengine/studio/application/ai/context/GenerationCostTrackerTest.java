package org.flowengine.studio.application.ai.context;

import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP2：token 成本统计（价格表/仓储聚合/事件聚合/时间与租户维度）单测。 */
@Tag("local")
class GenerationCostTrackerTest {

    private static ContextProperties pricedProperties() {
        ContextProperties properties = new ContextProperties();
        properties.setDefaultInputPricePer1k(0.5d);
        properties.setDefaultOutputPricePer1k(1.5d);
        ContextProperties.ModelPrice grok = new ContextProperties.ModelPrice();
        grok.setInputPer1k(0.15d);
        grok.setOutputPer1k(0.6d);
        properties.getModelPrices().put("gpt-4o-mini", grok);
        ContextProperties.ModelPrice endpoint = new ContextProperties.ModelPrice();
        endpoint.setInputPer1k(1.0d);
        endpoint.setOutputPer1k(2.0d);
        properties.getModelPrices().put("endpoint-a:", endpoint);
        return properties;
    }

    @Test
    void resolvesPricesByExactKeyThenLongestPrefixThenDefault() {
        GenerationCostTracker tracker = new GenerationCostTracker(pricedProperties());
        double[] exact = tracker.priceFor("gpt-4o-mini");
        assertEquals(0.15d, exact[0], 1e-9);
        assertEquals(0.6d, exact[1], 1e-9);
        double[] prefix = tracker.priceFor("endpoint-a:gpt-4o-mini");
        assertEquals(1.0d, prefix[0], 1e-9);
        assertEquals(2.0d, prefix[1], 1e-9);
        double[] fallback = tracker.priceFor("unknown-model");
        assertEquals(0.5d, fallback[0], 1e-9);
        assertEquals(1.5d, fallback[1], 1e-9);
        assertEquals(0.45d, tracker.estimateCostUsd("gpt-4o-mini", 1000, 500), 1e-9);
        assertEquals(2.0d, tracker.estimateCostUsd("endpoint-a:gpt-4o-mini", 1000, 500), 1e-9);
        assertEquals(0.5d, tracker.estimateCostUsd("unknown-model", 1000, 0), 1e-9);
        assertEquals(0.0d, tracker.estimateCostUsd("gpt-4o-mini", -10, -20), 1e-9);
        assertEquals(2.0d, tracker.estimateCostUsd(null, 1000, 1000), 1e-9, "null 模型走默认价格");
        assertEquals(0.0d, tracker.estimateCostUsd(null, 0, 0), 1e-9);

        ContextProperties zero = new ContextProperties();
        GenerationCostTracker zeroTracker = new GenerationCostTracker(zero);
        assertEquals(0.0d, zeroTracker.estimateCostUsd("any", 1_000_000, 1_000_000), 1e-9,
                "默认价格 0 不臆造成本");
    }

    @Test
    void summarizesRepositoryRowsByModelAndTimeWindow() {
        GenerationCostTracker tracker = new GenerationCostTracker(pricedProperties());
        List<StudioAiGeneration> rows = new ArrayList<>();
        rows.add(new StudioAiGeneration().setRunId("r1").setModelKey("gpt-4o-mini").setPromptTokens(1000)
                .setCompletionTokens(500).setStatus("SUCCEEDED").setCreateTime(LocalDateTime.of(2026, 12, 27, 9, 0)));
        rows.add(new StudioAiGeneration().setRunId("r2").setModelKey("gpt-4o-mini").setPromptTokens(500)
                .setCompletionTokens(0).setStatus("FAILED").setCreateTime(LocalDateTime.of(2026, 12, 27, 11, 0)));
        rows.add(new StudioAiGeneration().setRunId("r3").setModelKey("unknown-model")
                .setPromptTokens(null).setCompletionTokens(null).setStatus("RUNNING")
                .setCreateTime(LocalDateTime.of(2026, 12, 27, 10, 0)));
        rows.add(new StudioAiGeneration().setRunId("r4").setModelKey(null).setPromptTokens(100)
                .setCompletionTokens(0).setStatus("SUCCEEDED").setCreateTime(null));

        GenerationCostTracker.CostReport window = tracker.summarizeRows(rows, "tenant-A",
                LocalDateTime.of(2026, 12, 27, 9, 0), LocalDateTime.of(2026, 12, 27, 10, 30));
        assertEquals(2, window.runs());
        assertEquals(1000L, window.promptTokens());
        assertEquals(500L, window.completionTokens());
        assertEquals(1500L, window.totalTokens());
        assertEquals(0.45d, window.estimatedCostUsd(), 1e-9);
        assertEquals(List.of("gpt-4o-mini", "unknown-model"), new ArrayList<>(window.byModel().keySet()),
                "byModel 按模型 key 稳定排序");
        assertEquals(1, window.byModel().get("gpt-4o-mini").runs());
        assertEquals(0.45d, window.byModel().get("gpt-4o-mini").estimatedCostUsd(), 1e-9);
        assertEquals(1, window.byModel().get("unknown-model").runs());
        assertEquals(0.0d, window.byModel().get("unknown-model").estimatedCostUsd(), 1e-9);
        assertEquals(List.of("tenant-A"), new ArrayList<>(window.byTenant().keySet()));
        assertEquals(0.45d, window.byTenant().get("tenant-A").estimatedCostUsd(), 1e-9);
        assertNotNull(window.from());
        assertNotNull(window.to());

        GenerationCostTracker.CostReport all = tracker.summarizeRows(rows, null, null, null);
        assertEquals(4, all.runs());
        assertEquals(1600L, all.promptTokens());
        assertEquals(500L, all.completionTokens());
        assertEquals(2100L, all.totalTokens());
        // r1=0.45, r2=500/1000*0.15=0.075, r3=0, r4=100/1000*0.5=0.05 -> 0.575
        assertEquals(0.575d, all.estimatedCostUsd(), 1e-9);
        assertEquals(3, all.byModel().size());
        assertEquals(0.05d, all.byModel().get("unknown").estimatedCostUsd(), 1e-9);
        assertEquals(all, tracker.summarizeRows(rows, null, null, null), "聚合结果确定");

        assertEquals(0, tracker.summarizeRows(null, null, null, null).runs());
        assertTrue(tracker.summarizeRows(List.of(), null, null, null).empty());
    }

    @Test
    void summarizesRepositoryThroughPortAndHandlesMissingRepo() {
        GenerationCostTracker tracker = new GenerationCostTracker(pricedProperties());
        List<StudioAiGeneration> stored = new ArrayList<>();
        stored.add(new StudioAiGeneration().setRunId("r1").setModelKey("endpoint-a:model-x")
                .setPromptTokens(1000).setCompletionTokens(500).setCreateTime(LocalDateTime.of(2026, 12, 27, 10, 0)));
        stored.add(new StudioAiGeneration().setRunId("r2").setModelKey("gpt-4o-mini")
                .setPromptTokens(2000).setCompletionTokens(0).setCreateTime(LocalDateTime.of(2026, 12, 27, 10, 5)));
        StudioAiGenerationRepository repository = new StudioAiGenerationRepository() {
            @Override
            public int insert(StudioAiGeneration generation) {
                throw new UnsupportedOperationException();
            }

            @Override
            public int updateRun(StudioAiGeneration generation) {
                throw new UnsupportedOperationException();
            }

            @Override
            public StudioAiGeneration selectById(Long id) {
                return null;
            }

            @Override
            public StudioAiGeneration selectByRunId(String runId) {
                return null;
            }

            @Override
            public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
                return stored.subList(0, Math.min(limit, stored.size()));
            }
        };
        GenerationCostTracker.CostReport report = tracker.summarizeRepository(repository, "t1",
                LocalDateTime.of(2026, 12, 27, 0, 0), LocalDateTime.of(2026, 12, 28, 0, 0), 50);
        assertEquals(2, report.runs());
        assertEquals(3000L, report.promptTokens());
        assertEquals(500L, report.completionTokens());
        // endpoint model: 1000*1/1000 + 500*2/1000 = 2.0; gpt: 2000*0.15/1000 = 0.3
        assertEquals(2.3d, report.estimatedCostUsd(), 1e-9);
        assertEquals(2.0d, report.byModel().get("endpoint-a:model-x").estimatedCostUsd(), 1e-9);
        assertEquals(0.3d, report.byModel().get("gpt-4o-mini").estimatedCostUsd(), 1e-9);
        assertTrue(tracker.summarizeRepository(null, 10).empty());
    }

    @Test
    void aggregatesRecordedEventsByTenantModelAndTime() {
        Instant base = Instant.parse("2026-12-27T10:00:00Z");
        GenerationCostTracker tracker = new GenerationCostTracker(pricedProperties(),
                Clock.fixed(base, ZoneOffset.UTC));
        tracker.record("tenant-A", 1L, "run-1", "gpt-4o-mini", "SUCCEEDED", 1000, 500, 120);
        tracker.record("tenant-B", 2L, "run-2", "gpt-4o-mini", "SUCCEEDED", 2000, 0, 90);
        tracker.record(new GenerationCostTracker.CostEvent("tenant-A", 1L, "run-3", "endpoint-a:x", "FAILED",
                500, 250, 80, base.plusSeconds(120)));
        tracker.record(new GenerationCostTracker.CostEvent("tenant-A", 1L, "run-4", "unknown", "SUCCEEDED",
                0, 0, 10, base.minusSeconds(3600)));
        assertEquals(4, tracker.events().size());

        GenerationCostTracker.CostReport tenantA = tracker.summarizeEvents("tenant-A", base, base.plusSeconds(300));
        assertEquals(2, tenantA.runs());
        assertEquals(1500L, tenantA.promptTokens());
        assertEquals(750L, tenantA.completionTokens());
        // run-1 gpt: 0.45; run-3 endpoint-a:x: 500*1/1000 + 250*2/1000 = 1.0
        assertEquals(1.45d, tenantA.estimatedCostUsd(), 1e-9);
        assertEquals(List.of("endpoint-a:x", "gpt-4o-mini"), new ArrayList<>(tenantA.byModel().keySet()));
        assertEquals(1.0d, tenantA.byModel().get("endpoint-a:x").estimatedCostUsd(), 1e-9);
        assertEquals(List.of("tenant-A"), new ArrayList<>(tenantA.byTenant().keySet()));

        GenerationCostTracker.CostReport tenantB = tracker.summarizeEvents("tenant-B", null, null);
        assertEquals(1, tenantB.runs());
        assertEquals(0.3d, tenantB.estimatedCostUsd(), 1e-9);
        assertEquals(List.of("tenant-B"), new ArrayList<>(tenantB.byTenant().keySet()));

        GenerationCostTracker.CostReport all = tracker.summarizeEvents(null, base, base.plusSeconds(300));
        assertEquals(3, all.runs());
        assertEquals(List.of("tenant-A", "tenant-B"), new ArrayList<>(all.byTenant().keySet()));
        assertEquals(all, tracker.summarizeEvents(null, base, base.plusSeconds(300)), "事件聚合确定性");

        tracker.clearEvents();
        assertEquals(0, tracker.events().size());
        assertTrue(tracker.summarizeEvents("tenant-A", null, null).empty());
    }
}
