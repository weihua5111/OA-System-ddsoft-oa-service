package org.flowengine.studio.application.ai.context;

import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：Catalog 两段式（紧凑索引 + 命中详情）与关键词/分组检索单测。 */
@Tag("local")
class CatalogRetrieverTest {

    private final StudioCatalog catalog = ContextTestFixtures.catalog();
    private final CatalogRetriever retriever = new CatalogRetriever(
            catalog, ContextTestFixtures.examples(), 1, 8);

    @Test
    void compactIndexIsDeterministicBudgetedAndOnlyGeneratable() {
        String full = retriever.compactIndex(10_000);
        assertEquals(full, retriever.compactIndex(10_000), "同一输入两次索引必须完全一致");
        assertTrue(full.contains("Catalog 紧凑索引（studio.catalog/v1，generatable=true 共 7 种"), full);
        assertTrue(full.contains("- button|按钮|basic|props=text,type,disabled"), full);
        assertTrue(full.contains("- table|数据表格|data|props=columns,dataSource,bordered,pageSize,title"), full);
        assertTrue(full.contains("- modal|弹窗|feedback|props=title,visible"), "BUSINESS 可生成类型也应出现在索引");
        assertFalse(full.contains("- group|"), "DESIGN_ONLY 不可生成类型不得出现在索引");
        assertFalse(full.contains("已裁剪"), "大预算不应裁剪");
        // 同优先级（tier=1）按 complexity 升序、再按 type 升序：button/input 先于 statistic/select/table
        int button = full.indexOf("- button|");
        int table = full.indexOf("- table|");
        int modal = full.indexOf("- modal|");
        assertTrue(button >= 0 && button < table && table < modal, "GENERATABLE 优先于 BUSINESS，同级稳定排序");

        for (int budget : new int[]{24, 60, 120, 260}) {
            String out = retriever.compactIndex(budget);
            assertEquals(out, retriever.compactIndex(budget), "预算 " + budget + " 输出必须确定");
            assertTrue(out.length() <= budget, "预算 " + budget + " 被超出: " + out.length());
        }
        String small = retriever.compactIndex(160);
        assertTrue(small.contains("已裁剪：仅列出") || small.length() == 160,
                "小预算应注明已裁剪或按预算截断: " + small);
        assertThrows(IllegalArgumentException.class, () -> retriever.compactIndex(0));
        assertThrows(IllegalArgumentException.class, () -> retriever.compactIndex(-5));
    }

    @Test
    void retrieveScoresKeywordAndGroupDeterministically() {
        List<CatalogComponent> tableHits = retriever.retrieve("展示订单数据表格", List.of(), 5);
        assertFalse(tableHits.isEmpty());
        assertEquals("table", tableHits.get(0).type(), "包含「表格」「数据」的 table 应排第一: "
                + tableHits.stream().map(CatalogComponent::type).toList());
        assertEquals(tableHits, retriever.retrieve("展示订单数据表格", List.of(), 5), "检索结果必须确定");
        assertTrue(tableHits.stream().noneMatch(component -> "group".equals(component.type())),
                "不可生成类型不得被检索返回");

        List<CatalogComponent> byType = retriever.retrieve("table", List.of(), 3);
        assertEquals("table", byType.get(0).type(), "type 精确命中权重最高");
        assertTrue(byType.size() <= 3);

        List<CatalogComponent> byGroup = retriever.retrieve("", List.of("form"), 5);
        assertEquals(1, byGroup.size());
        assertEquals("select", byGroup.get(0).type(), "group=form 命中 select");

        List<CatalogComponent> categoryHit = retriever.retrieve("数据可视化图表", List.of(), 5);
        assertEquals("chart", categoryHit.get(0).type(), "描述/名称命中 chart 应排第一");

        assertTrue(retriever.retrieve("", List.of(), 5).isEmpty(), "空关键词与空分组返回空集");
        assertTrue(retriever.retrieve("zzzzqqqq", List.of(), 5).isEmpty());
        assertEquals(1, retriever.retrieve("button", List.of(), 1).size(), "limit 必须生效");
    }

    @Test
    void detailsIncludePropsSchemaAndExamplesWithinBudget() {
        CatalogComponent table = catalog.find("table").orElseThrow();
        CatalogComponent button = catalog.find("button").orElseThrow();
        String full = retriever.details(List.of(table, button), 20_000);
        assertEquals(full, retriever.details(List.of(table, button), 20_000), "详情输出必须确定");
        assertTrue(full.contains("Catalog 命中详情（命中 2 种）："), full);
        assertTrue(full.contains("### table（数据表格｜group=data｜category=data｜grade=GENERATABLE）"), full);
        assertTrue(full.contains("props: columns:array*=[]（列定义）"), full);
        assertTrue(full.contains("columns:array*"), "必填标记应保留");
        assertTrue(full.contains("type:string(primary/default/danger)"), "枚举选项应保留");
        assertTrue(full.contains("when: 需要以表格展示多行数据时使用。"), full);
        assertTrue(full.contains("hint: type=table；props 仅填 columns/dataSource 等"), full);
        assertTrue(full.contains("example: {\"type\":\"table\""), "应包含 ai.examples 摘要: " + full);
        assertTrue(full.contains("example: {\"type\":\"button\""), "button 示例应命中");

        String budgeted = retriever.details(List.of(table, button), 280);
        assertEquals(budgeted, retriever.details(List.of(table, button), 280));
        assertTrue(budgeted.length() <= 280, "详情超预算: " + budgeted.length());
        assertTrue(budgeted.contains("已裁剪"), "超预算应注明命中省略: " + budgeted);

        String clipped = retriever.details(List.of(table), 30);
        assertTrue(clipped.length() <= 30);
        assertEquals("", retriever.details(List.of(), 100), "无命中返回空串");
        assertThrows(IllegalArgumentException.class, () -> retriever.details(List.of(table), 0));
    }

    @Test
    void examplesLoaderDegradesGracefully() {
        CatalogExamples real = CatalogExamples.loadDefault();
        assertTrue(real.size() > 0, "仓库内 Catalog 快照应可读取 ai.examples");
        assertFalse(real.examples("table").isEmpty(), "table 应有示例摘要");
        assertTrue(real.examples("table").get(0).length() <= CatalogExamples.MAX_EXAMPLE_CHARS);
        assertEquals(0, CatalogExamples.fromMap(null).size());
        assertEquals(0, CatalogExamples.load(Path.of("target", "no-such-catalog-" + System.nanoTime() + ".json")).size());
        assertEquals(List.of(), CatalogExamples.empty().examples("table"));
        CatalogExamples examples = ContextTestFixtures.examples();
        assertEquals(1, examples.examples("TABLE").size(), "type 查询大小写不敏感");
    }
}
