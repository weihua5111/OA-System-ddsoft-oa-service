package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.design.StudioDesignSystem;
import org.flowengine.studio.application.ai.design.StudioDesignSystemLoader;
import org.flowengine.studio.application.ai.design.StudioDesignSystemPromptBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-13 实测记录用例：使用仓库真实 Catalog / 设计系统 / Block 快照与默认配置，
 * 测量上下文装配字符数、估算 token、裁剪前后与成本示例，并把结果写入
 * {@code target/studio-ai-13/context-measurements.json}（由证据收集步骤复制到 evidence/STUDIO-AI-13）。
 * 20261227-chenweihua STUDIO-AI-13
 */
@Tag("local")
class StudioContextMeasurementTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void measuresDefaultContextAssemblyAndCostExamples() throws Exception {
        ContextProperties properties = new ContextProperties();
        StudioCatalog catalog = StudioCatalogLoader.shared();
        StudioDesignSystem designSystem = StudioDesignSystemLoader.shared();
        BlockRetriever blockRetriever = BlockRetriever.loadDefault(properties);
        CatalogExamples examples = CatalogExamples.loadDefault();
        StudioContextAssembler assembler = new StudioContextAssembler(
                properties, catalog, designSystem, blockRetriever, examples,
                new StudioDesignSystemPromptBuilder(), new PageSummaryBuilder());
        assertTrue(blockRetriever.snapshotAvailable(), "Block 快照应可用（已导出 spec/studio/blocks/v1/blocks.json）");
        assertEquals(39, blockRetriever.size());

        String[][] scenarioDefs = new String[][]{
                {"create-dashboard",
                        "创建一个销售数据仪表盘，包含 KPI 指标卡、折线图、筛选栏和数据表格",
                        "", "", "small"},
                {"edit-order-list",
                        "给订单列表页增加筛选栏和批量导出按钮，并调整表格列",
                        "table",
                        ContextTestFixtures.pageContentJson(),
                        "with-selection"},
                {"edit-large-page-selection",
                        "调整选中区域的表格列宽并新增状态筛选",
                        "filter",
                        largePageJson(30),
                        "large-selection"},
                {"create-approval-detail",
                        "生成一个审批详情页，包含表单、时间线和操作按钮",
                        "form",
                        "",
                        "small"}
        };

        Map<String, Object> artifact = new LinkedHashMap<>();
        artifact.put("taskId", "STUDIO-AI-13");
        artifact.put("generatedBy", "StudioContextMeasurementTest");
        artifact.put("note", "真实 Catalog/设计系统/Block 快照 + 默认配置（flowengine.studio.ai.context 默认值）的可复现测量；"
                + "estimatedTokens=ceil(chars/estimatedCharsPerToken)，不替代模型返回的真实 usage。");

        Map<String, Object> budget = new LinkedHashMap<>();
        budget.put("totalBudgetChars", properties.getTotalBudgetChars());
        budget.put("catalogIndexBudgetChars", properties.getCatalogIndexBudgetChars());
        budget.put("catalogDetailBudgetChars", properties.getCatalogDetailBudgetChars());
        budget.put("designSystemBudgetChars", properties.getDesignSystemBudgetChars());
        budget.put("pageSummaryBudgetChars", properties.getPageSummaryBudgetChars());
        budget.put("blockSummaryBudgetChars", properties.getBlockSummaryBudgetChars());
        budget.put("estimatedCharsPerToken", properties.getEstimatedCharsPerToken());
        budget.put("catalogMaxDetailTypes", properties.getCatalogMaxDetailTypes());
        budget.put("blockMaxResults", properties.getBlockMaxResults());
        artifact.put("defaultBudget", budget);

        Map<String, Object> catalogFacts = new LinkedHashMap<>();
        catalogFacts.put("schemaVersion", catalog.schemaVersion());
        catalogFacts.put("components", catalog.components().size());
        catalogFacts.put("generatable", catalog.generatableComponents().size());
        catalogFacts.put("examplesIndexedTypes", examples.size());
        artifact.put("catalog", catalogFacts);

        Map<String, Object> designFacts = new LinkedHashMap<>();
        designFacts.put("schemaVersion", designSystem.schemaVersion());
        designFacts.put("tokens", designSystem.tokens().size());
        designFacts.put("textStyles", designSystem.textStyles().size());
        designFacts.put("themes", designSystem.themes().size());
        designFacts.put("uiPresets", designSystem.uiPresets().size());
        artifact.put("designSystem", designFacts);

        Map<String, Object> blockFacts = new LinkedHashMap<>();
        blockFacts.put("snapshotAvailable", blockRetriever.snapshotAvailable());
        blockFacts.put("blocks", blockRetriever.size());
        blockFacts.put("source", blockRetriever.source());
        artifact.put("blocks", blockFacts);

        ArrayList<Map<String, Object>> scenarios = new ArrayList<>();
        for (String[] def : scenarioDefs) {
            String name = def[0];
            String query = def[1];
            String blockCategory = def[2];
            String pageJson = def[3];
            String mode = def[4];
            ContextAssemblyRequest request;
            if ("with-selection".equals(mode)) {
                request = new ContextAssemblyRequest(query, java.util.List.of(), blockCategory, pageJson,
                        java.util.List.of("n_btn"), ContextTestFixtures.selectionContextJson());
            } else if ("large-selection".equals(mode)) {
                request = new ContextAssemblyRequest(query, java.util.List.of("data"), blockCategory, pageJson,
                        java.util.List.of("n_1", "n_2"),
                        "{\"left\":0,\"top\":0,\"width\":800,\"height\":400,\"nodeIds\":[\"n_1\",\"n_2\"]}");
            } else {
                request = new ContextAssemblyRequest(query, java.util.List.of(), blockCategory, pageJson,
                        java.util.List.of(), "");
            }
            ContextAssemblyResult first = assembler.assemble(request);
            ContextAssemblyResult second = assembler.assemble(request);
            assertEquals(first, second, name + " 两次装配必须一致");
            assertTrue(first.withinBudget(), name + " 必须在总预算内");
            assertTrue(first.totalChars() <= properties.getTotalBudgetChars(),
                    name + " 总字符数超预算: " + first.totalChars());

            Map<String, Object> scenario = new LinkedHashMap<>();
            scenario.put("name", name);
            scenario.put("query", query);
            scenario.put("blockCategory", blockCategory);
            scenario.put("totalBudgetChars", first.totalBudgetChars());
            scenario.put("promptFragmentChars", first.totalChars());
            scenario.put("estimatedTokens", first.estimatedTokens());
            scenario.put("withinBudget", first.withinBudget());
            scenario.put("promptFragmentSha256", ContextText.sha256Hex(first.promptFragment()));
            ArrayList<Map<String, Object>> sections = new ArrayList<>();
            for (ContextAssemblyResult.SectionStat stat : first.sections()) {
                Map<String, Object> s = new LinkedHashMap<>();
                s.put("section", stat.section().name());
                s.put("budgetChars", stat.budgetChars());
                s.put("rawChars", stat.rawChars());
                s.put("includedChars", stat.includedChars());
                s.put("estimatedTokens", stat.estimatedTokens());
                s.put("trimmed", stat.trimmed());
                s.put("note", stat.note());
                sections.add(s);
            }
            scenario.put("sections", sections);
            ArrayList<Map<String, Object>> trims = new ArrayList<>();
            for (ContextAssemblyResult.TrimRecord trim : first.trims()) {
                Map<String, Object> t = new LinkedHashMap<>();
                t.put("section", trim.section().name());
                t.put("rawChars", trim.rawChars());
                t.put("includedChars", trim.includedChars());
                t.put("reason", trim.reason());
                trims.add(t);
            }
            scenario.put("trimRecords", trims);
            scenarios.add(scenario);
            System.out.println("[STUDIO-AI-13] scenario=" + name + " chars=" + first.totalChars()
                    + "/" + first.totalBudgetChars() + " estTokens=" + first.estimatedTokens()
                    + " trims=" + first.trims().size());
        }
        artifact.put("scenarios", scenarios);

        // 成本示例：使用示例价格配置（非默认值；默认价格为 0，运营需配置后才产生成本口径）
        ContextProperties priceProps = new ContextProperties();
        priceProps.setDefaultInputPricePer1k(0.5d);
        priceProps.setDefaultOutputPricePer1k(1.5d);
        ContextProperties.ModelPrice endpointPrice = new ContextProperties.ModelPrice();
        endpointPrice.setInputPer1k(1.2d);
        endpointPrice.setOutputPer1k(4.8d);
        priceProps.getModelPrices().put("endpoint-a:model-x", endpointPrice);
        Instant base = Instant.parse("2026-12-27T10:00:00Z");
        GenerationCostTracker tracker = new GenerationCostTracker(priceProps, Clock.fixed(base, ZoneOffset.UTC));
        tracker.record(new GenerationCostTracker.CostEvent("tenant-demo", 1L, "run-1", "endpoint-a:model-x",
                "SUCCEEDED", 3200, 1400, 4200, base));
        tracker.record(new GenerationCostTracker.CostEvent("tenant-demo", 1L, "run-2", "endpoint-a:model-x",
                "SUCCEEDED", 4100, 900, 3600, base.plusSeconds(60)));
        tracker.record(new GenerationCostTracker.CostEvent("tenant-demo", 1L, "run-3", "fallback-model",
                "FAILED", 1200, 0, 1500, base.plusSeconds(120)));
        GenerationCostTracker.CostReport costReport = tracker.summarizeEvents("tenant-demo", base, base.plusSeconds(300));
        CostBudgetGuard budgetGuard = new CostBudgetGuard(priceProps);
        CostBudgetGuard.BudgetDecision costDecision = budgetGuard.evaluateDaily(costReport);
        CostBudgetGuard.BudgetDecision runDecision = budgetGuard.evaluateRun(3200, 1400,
                tracker.estimateCostUsd("endpoint-a:model-x", 3200, 1400));

        Map<String, Object> costExample = new LinkedHashMap<>();
        costExample.put("priceConfigIllustrative", true);
        costExample.put("priceConfigNote", "示例价格仅用于演示成本计算；ContextProperties 默认价格均为 0，运营需在配置/环境变量中登记真实单价。");
        costExample.put("defaultInputPricePer1k", priceProps.getDefaultInputPricePer1k());
        costExample.put("defaultOutputPricePer1k", priceProps.getDefaultOutputPricePer1k());
        costExample.put("endpoint-a:model-x", Map.of("inputPer1k", 1.2d, "outputPer1k", 4.8d));
        costExample.put("runs", costReport.runs());
        costExample.put("promptTokens", costReport.promptTokens());
        costExample.put("completionTokens", costReport.completionTokens());
        costExample.put("totalTokens", costReport.totalTokens());
        costExample.put("estimatedCostUsd", costReport.estimatedCostUsd());
        costExample.put("dailyDecisionLevel", costDecision.level());
        costExample.put("dailyDecisionReasons", costDecision.reasons());
        costExample.put("runDecisionLevel", runDecision.level());
        costExample.put("runDecisionReasons", runDecision.reasons());
        artifact.put("costExample", costExample);

        // 视觉链路默认预算快照
        Map<String, Object> visualBudget = new LinkedHashMap<>();
        visualBudget.put("maxModelCalls", properties.getVisualMaxModelCalls());
        visualBudget.put("maxTokens", properties.getVisualMaxTokens());
        visualBudget.put("maxCostUsd", properties.getVisualMaxCostUsd());
        visualBudget.put("maxDiffRounds", new VisualBudgetGuard.Policy(
                properties.getVisualMaxModelCalls(), properties.getVisualMaxTokens(),
                properties.getVisualMaxCostUsd(), properties.getVisualMaxDiffRounds()).maxDiffRounds());
        artifact.put("visualBudgetDefaults", visualBudget);

        Map<String, Object> promptVersions = new LinkedHashMap<>();
        PromptVersionRegistry registry = new PromptVersionRegistry(properties);
        promptVersions.put("version", registry.version());
        promptVersions.put("revisionTag", registry.revisionTag());
        promptVersions.put("templates", registry.all().stream()
                .map(PromptVersionRegistry.PromptVersion::tag).toList());
        artifact.put("promptVersions", promptVersions);

        Path outPath = Path.of("target", "studio-ai-13", "context-measurements.json");
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(artifact) + "\n",
                StandardCharsets.UTF_8);
        System.out.println("[STUDIO-AI-13] measurements written: " + outPath.toAbsolutePath());
    }

    private static String largePageJson(int nodeCount) {
        StringBuilder out = new StringBuilder("{\"version\":\"2.0\",\"nodes\":[");
        out.append("{\"id\":\"n_root\",\"type\":\"frame\",\"parentId\":null,\"name\":\"大页面\",\"left\":0,\"top\":0,")
                .append("\"width\":1440,\"height\":900,\"props\":{\"text\":\"大页面根容器\"}}");
        for (int i = 0; i < nodeCount; i++) {
            out.append(",{\"id\":\"n_").append(i).append("\",\"type\":\"text\",\"parentId\":\"n_root\",\"name\":\"字段")
                    .append(i).append("\",\"left\":").append(24 + (i % 4) * 340).append(",\"top\":")
                    .append(24 + (i / 4) * 48).append(",\"width\":300,\"height\":32,\"props\":{\"text\":\"指标")
                    .append(i).append("\"}}");
        }
        out.append("]}");
        return out.toString();
    }
}
