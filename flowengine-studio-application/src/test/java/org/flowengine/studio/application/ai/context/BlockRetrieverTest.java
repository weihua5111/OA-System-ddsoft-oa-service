package org.flowengine.studio.application.ai.context;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：Block 模板检索（快照加载 / 关键词分类排序 / 预算渲染 / 缺失降级）单测。 */
@Tag("local")
class BlockRetrieverTest {

    @Test
    void loadsSnapshotFromJsonAndParsesBlocks(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("blocks.json");
        Files.writeString(file, """
                {"schemaVersion":"studio.blocks/v1","count":2,"blocks":[
                  {"id":"block-b","name":"Block B","description":"desc b","category":"table",
                   "dependencies":["table","button"],"whenToUse":"列表","promptHint":"hint b"},
                  {"id":"block-a","name":"Block A","description":"desc a","category":"kpi",
                   "dependencies":["frame","statistic"],"whenToUse":"指标","promptHint":"hint a"}
                ]}""", StandardCharsets.UTF_8);
        BlockRetriever retriever = BlockRetriever.load(file);
        assertTrue(retriever.snapshotAvailable());
        assertEquals(2, retriever.size());
        assertEquals("block-b", retriever.all().get(0).id(), "保持快照声明顺序");
        assertEquals(List.of("table", "button"), retriever.all().get(0).dependencies());
    }

    @Test
    void missingOrInvalidSnapshotDegradesToEmpty() throws Exception {
        BlockRetriever missing = BlockRetriever.load(Path.of("target", "not-exists-" + System.nanoTime() + ".json"));
        assertFalse(missing.snapshotAvailable());
        assertEquals(0, missing.size());
        assertTrue(missing.all().isEmpty());

        ContextProperties props = new ContextProperties();
        props.setBlocksSnapshotPath("target/not-exists-blocks.json");
        BlockRetriever viaConfig = BlockRetriever.loadDefault(props);
        assertFalse(viaConfig.snapshotAvailable());
        assertEquals(0, viaConfig.size());

        Path invalid = Path.of("target", "invalid-blocks-" + System.nanoTime() + ".json");
        try {
            Files.writeString(invalid, "{not-json", StandardCharsets.UTF_8);
            BlockRetriever broken = BlockRetriever.load(invalid);
            assertFalse(broken.snapshotAvailable());
            assertTrue(broken.all().isEmpty());
        } finally {
            Files.deleteIfExists(invalid);
        }
        assertEquals(List.of(), missing.retrieve("图表", List.of("chart"), 5), "空集检索安全返回空");
        assertEquals("", missing.render(List.of(), 100));
    }

    @Test
    void repositoryBlockSnapshotExistsAndIsCompatible() {
        Path snapshot = Path.of("..", "spec", "studio", "blocks", "v1", "blocks.json");
        assertTrue(Files.isRegularFile(snapshot), "Block 快照应已导出: " + snapshot.toAbsolutePath());
        BlockRetriever retriever = BlockRetriever.load(snapshot);
        assertTrue(retriever.snapshotAvailable());
        assertEquals(39, retriever.size(), "前端 blockLibrary 39 个 Block 应全部导出");
        List<BlockSummary> hits = retriever.retrieve("KPI 指标", List.of(), 5);
        assertFalse(hits.isEmpty());
        assertTrue(hits.stream().anyMatch(block -> block.id().equals("block-kpi-card-group")));
        BlockSummary kpi = retriever.all().stream()
                .filter(block -> block.id().equals("block-kpi-card-group")).findFirst().orElseThrow();
        assertFalse(kpi.dependencies().isEmpty(), "依赖类型应非空");
        assertFalse(kpi.name().isEmpty());
        assertFalse(kpi.category().isEmpty());
    }

    @Test
    void retrieveRanksByScoreThenIdAndRespectsCategory() {
        BlockRetriever retriever = ContextTestFixtures.blocks();
        List<BlockSummary> chart = retriever.retrieve("仪表盘趋势图表", List.of(), 5);
        assertEquals("block-chart-card", chart.get(0).id(), "命中「图表」「趋势」「仪表盘」应排第一");
        assertEquals(chart, retriever.retrieve("仪表盘趋势图表", List.of(), 5), "结果必须确定");

        List<BlockSummary> byCategory = retriever.retrieve("", List.of("kpi"), 5);
        assertEquals(1, byCategory.size());
        assertEquals("block-kpi-card-group", byCategory.get(0).id());

        List<BlockSummary> login = retriever.retrieve("登录 账号密码", List.of(), 5);
        assertEquals("block-login-card", login.get(0).id());
        assertEquals(List.of(), retriever.retrieve("", List.of(), 5));
        assertEquals(2, retriever.retrieve("列表页数据表格", List.of(), 2).size());
        assertEquals(List.of(), retriever.retrieve("登录", List.of(), 0));
    }

    @Test
    void renderRespectsBudgetAndIsDeterministic() {
        BlockRetriever retriever = ContextTestFixtures.blocks();
        List<BlockSummary> hits = retriever.retrieve("图表 表格 登录 KPI 筛选", List.of(), 5);
        String full = retriever.render(hits, 10_000);
        assertEquals(full, retriever.render(hits, 10_000));
        assertTrue(full.contains("Block 模板摘要（命中 5 个；来源=快照）："), full);
        assertTrue(full.contains("- KPI 卡组（id: block-kpi-card-group；分类: kpi；依赖: frame,text,statistic）"), full);
        for (int budget : new int[]{20, 80, 200, 500}) {
            String out = retriever.render(hits, budget);
            assertEquals(out, retriever.render(hits, budget));
            assertTrue(out.length() <= budget, "预算 " + budget + " 被超出: " + out.length());
        }
        String small = retriever.render(hits, 260);
        assertTrue(small.contains("已裁剪") || small.length() <= 260);
        assertThrows(IllegalArgumentException.class, () -> retriever.render(hits, 0));
    }
}
