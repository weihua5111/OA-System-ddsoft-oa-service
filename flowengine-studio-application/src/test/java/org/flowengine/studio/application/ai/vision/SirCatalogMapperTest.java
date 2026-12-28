package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.generation.GenerationValidationOutcome;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP2 SIR → Catalog 映射验收：别名归一/几何 clamp/chartType 解析/
 * 未映射元素保留建议/映射覆盖率，且映射结果能通过 AI-11 严格校验并编译为 UI Document v2。
 */
@Tag("local")
class SirCatalogMapperTest {

    private final SirCatalogMapper mapper = new SirCatalogMapper();

    private static SirDocument.Child child(String id, String type, String text, double[] bbox) {
        return new SirDocument.Child().setId(id).setCatalogType(type).setText(text).setBbox(bbox);
    }

    private static SirDocument sampleSir() {
        SirDocument sir = new SirDocument();
        SirDocument.Section section = new SirDocument.Section()
                .setId("s1")
                .setRole("content")
                .setBbox(new double[]{0, 0, 1440, 900})
                .setChildren(new ArrayList<>(List.of(
                        child("el1", "page-shell", null, new double[]{-12, -8, 1600, 1000}),
                        child("el2", "row", null, new double[]{24, 24, 1392, 56}),
                        child("el3", "heading", "销售数据仪表盘", new double[]{40, 32, 320, 32}),
                        child("el4", "data-table", "订单列表", new double[]{40, 420, 1360, 360}),
                        child("el5", "chart-line", "月度销售趋势", new double[]{40, 120, 640, 240})
                                .setChart(new SirDocument.Chart().setType("line").setTitle("月度销售趋势")
                                        .setSeries(List.of("销售额")).setCategories(List.of("1月", "2月"))),
                        child("el6", "mystery-widget", "未知组件", new double[]{900, 120, 200, 80})
                )));
        sir.setSections(List.of(section));
        return sir;
    }

    @Test
    void mapsAliasesAndClampsGeometry() {
        SirCatalogMapper.MappingOutcome outcome = mapper.map(sampleSir(), 1440, 900);

        assertEquals(6, outcome.totalElements());
        assertEquals(5, outcome.mappedElements());
        assertEquals(1, outcome.unmapped().size());
        assertEquals("mystery-widget", outcome.unmapped().get(0).catalogType());
        assertEquals("UNKNOWN_OR_NON_GENERATABLE_TYPE", outcome.unmapped().get(0).reason());
        assertFalse(outcome.unmapped().get(0).suggestion().isBlank());
        assertEquals(5d / 6d, outcome.mappingCoverage(), 1e-6);

        assertTrue(outcome.typeCounts().containsKey("frame"), "page-shell 应映射为 frame");
        assertTrue(outcome.typeCounts().containsKey("flex"), "row 应映射为 flex");
        assertTrue(outcome.typeCounts().containsKey("text"), "heading 应映射为 text");
        assertTrue(outcome.typeCounts().containsKey("table"), "data-table 应映射为 table");
        assertTrue(outcome.typeCounts().containsKey("chart"), "chart-line 应映射为 chart");

        AiGeneratedNode first = outcome.nodes().get(0);
        assertEquals("frame", first.type());
        assertEquals(0d, first.left(), 0.001, "负坐标必须 clamp 为 0");
        assertEquals(0d, first.top(), 0.001);
        assertEquals(1440d, first.width(), 0.001, "超视口宽度必须收敛到视口内");

        AiGeneratedNode heading = outcome.nodes().stream().filter(n -> "text".equals(n.type())).findFirst().orElseThrow();
        assertEquals("销售数据仪表盘", heading.props().get("text"));
        assertEquals("销售数据仪表盘", heading.name());

        AiGeneratedNode chart = outcome.nodes().stream().filter(n -> "chart".equals(n.type())).findFirst().orElseThrow();
        assertEquals("line", chart.props().get("chartType"));
        assertEquals("月度销售趋势", chart.props().get("title"));

        assertEquals(5, outcome.nodes().stream().map(AiGeneratedNode::id).distinct().count(), "节点 id 必须唯一");
    }

    @Test
    void chartAndLayoutAliasesResolveToCatalogTypes() {
        assertEquals("frame", mapper.canonicalType("page-shell"));
        assertEquals("flex", mapper.canonicalType("stack"));
        assertEquals("flex", mapper.canonicalType("column"));
        assertEquals("split", mapper.canonicalType("two-column"));
        assertEquals("grid", mapper.canonicalType("grid"));
        assertEquals("chart", mapper.canonicalType("chart-pie"));
        assertEquals("card", mapper.canonicalType("form"));
        assertEquals("biz-calendar", mapper.canonicalType("widget:biz-calendar"));
        assertEquals("pie", SirCatalogMapper.canonicalChartType("chart(pie)"));
        assertEquals("bar", SirCatalogMapper.canonicalChartType("column"));
    }

    @Test
    void fixtureVocabularyAliasesResolveToCatalogTypes() {
        assertEquals("frame", mapper.canonicalType("page-shell"));
        assertEquals("pageHeader", mapper.canonicalType("header"));
        assertEquals("flex", mapper.canonicalType("row"));
        assertEquals("flex", mapper.canonicalType("stack"));
        assertEquals("flex", mapper.canonicalType("stats-row"));
        assertEquals("flex", mapper.canonicalType("legend"));
        assertEquals("grid", mapper.canonicalType("grid(2col)"));
        assertEquals("grid", mapper.canonicalType("grid(4col)"));
        assertEquals("split", mapper.canonicalType("two-column(split)"));
        assertEquals("biz-calendar", mapper.canonicalType("widget:biz-calendar"));
        assertEquals("chart", mapper.canonicalType("chart(area)"));
        assertEquals("area", SirCatalogMapper.canonicalChartType("area"));
        assertEquals("radar", SirCatalogMapper.canonicalChartType("radar"));
        assertEquals("gauge", SirCatalogMapper.canonicalChartType("gauge"));
    }

    @Test
    void preservesContainerHierarchyAndSectionLayoutsWithinStrictValidation() {
        SirDocument sir = new SirDocument();
        // s1: row + role=summary（≥2 statistic）→ stats-row 容器
        SirDocument.Section s1 = new SirDocument.Section()
                .setId("s1").setRole("summary").setLayout(new SirDocument.Layout().setType("row"))
                .setBbox(new double[]{0, 0, 1440, 110})
                .setChildren(new ArrayList<>(List.of(
                        child("k1", "statistic", "订单总数", new double[]{24, 16, 400, 80}),
                        child("k2", "statistic", "销售额", new double[]{456, 16, 400, 80}),
                        child("k3", "statistic", "客户数", new double[]{888, 16, 400, 80})
                )));
        // s2: grid(2col)，卡片内再嵌套 text/input 子节点
        SirDocument.Section s2 = new SirDocument.Section()
                .setId("s2").setRole("content").setLayout(new SirDocument.Layout().setType("grid").setColumns(2))
                .setBbox(new double[]{0, 120, 1440, 380})
                .setChildren(new ArrayList<>(List.of(
                        child("c1", "card", "筛选条件", new double[]{24, 132, 680, 340})
                                .setChildren(new ArrayList<>(List.of(
                                        child("c1-t", "text", "客户名称", new double[]{40, 152, 200, 24}),
                                        child("c1-i", "input", "请输入", new double[]{40, 184, 320, 36})
                                ))),
                        child("c2", "card", "分布", new double[]{720, 132, 696, 340})
                                .setChildren(new ArrayList<>(List.of(
                                        child("c2-ch", "chart-pie", "占比", new double[]{740, 160, 320, 240})
                                                .setChart(new SirDocument.Chart().setType("pie").setTitle("占比"))
                                )))
                )));
        // s3: column → stack 容器，显式 legend 节点保留结构名
        SirDocument.Section s3 = new SirDocument.Section()
                .setId("s3").setRole("footer").setLayout(new SirDocument.Layout().setType("column"))
                .setBbox(new double[]{0, 510, 1440, 200})
                .setChildren(new ArrayList<>(List.of(
                        child("lg", "legend", null, new double[]{24, 520, 600, 32})
                                .setChildren(new ArrayList<>(List.of(
                                        child("lg-t", "text", "销售额", new double[]{48, 524, 120, 20})
                                )))
                )));
        // s4: row 且直接子项全部为 card（2 个）→ grid(2col)
        SirDocument.Section s4 = new SirDocument.Section()
                .setId("s4").setRole("content").setLayout(new SirDocument.Layout().setType("row"))
                .setBbox(new double[]{0, 720, 1440, 160})
                .setChildren(new ArrayList<>(List.of(
                        child("p1", "card", "卡片A", new double[]{24, 730, 680, 140}),
                        child("p2", "card", "卡片B", new double[]{720, 730, 696, 140})
                )));
        sir.setSections(List.of(s1, s2, s3, s4));

        SirCatalogMapper.MappingOutcome outcome = mapper.map(sir, 1440, 900);
        List<AiGeneratedNode> nodes = outcome.nodes();
        AiGeneratedNode root = nodes.get(0);
        assertEquals("frame", root.type());
        assertEquals(null, root.parentId(), "根容器 page-shell 无 parentId");
        assertEquals(0d, root.left(), 0.001);
        assertEquals(0d, root.top(), 0.001);
        assertEquals(1440d, root.width(), 0.001);
        assertEquals(900d, root.height(), 0.001, "根容器覆盖整页视口");
        Object rootFill = root.style() == null ? null : root.style().get("fill");
        assertTrue(rootFill instanceof Map<?, ?> fill && "#f5f7fa".equals(fill.get("color")),
                "根 page-shell 默认填充页面背景色 #f5f7fa，避免白底覆盖参考图背景");

        // section.layout 生成区块容器且挂在根下
        AiGeneratedNode statsRow = nodes.stream()
                .filter(n -> "flex".equals(n.type()) && "stats-row".equals(n.name())).findFirst().orElseThrow();
        assertEquals(root.id(), statsRow.parentId(), "stats-row 必须是根容器的子节点");
        assertEquals(Boolean.FALSE, statsRow.props().get("vertical"));
        assertEquals(3, nodes.stream().filter(n -> statsRow.id().equals(n.parentId())).count(),
                "3 个 statistic 应挂在 stats-row 下");

        AiGeneratedNode grid = nodes.stream()
                .filter(n -> "grid".equals(n.type()) && "grid(2col)".equals(n.name())).findFirst().orElseThrow();
        assertEquals(root.id(), grid.parentId());
        assertEquals(2, ((Number) grid.props().get("columns")).intValue());
        List<AiGeneratedNode> cards = nodes.stream().filter(n -> grid.id().equals(n.parentId())).toList();
        assertEquals(2, cards.size(), "两张 card 挂在 grid(2col) 下");
        List<AiGeneratedNode> rowGrids = nodes.stream()
                .filter(n -> "grid".equals(n.type()) && root.id().equals(n.parentId()) && n.top() >= 720).toList();
        assertEquals(1, rowGrids.size(), "并排双卡 row 也应生成 grid(2col)");
        assertEquals(2, ((Number) rowGrids.get(0).props().get("columns")).intValue());

        AiGeneratedNode card1 = cards.stream().filter(n -> "c1".equals(n.id()) || n.id().endsWith("-c1"))
                .findFirst().orElseThrow();
        AiGeneratedNode cardText = nodes.stream().filter(n -> "text".equals(n.type()) && card1.id().equals(n.parentId()))
                .findFirst().orElseThrow();
        assertEquals("客户名称", cardText.props().get("text"), "card 内嵌套 text 保留为子节点");
        AiGeneratedNode cardInput = nodes.stream().filter(n -> "input".equals(n.type()) && card1.id().equals(n.parentId()))
                .findFirst().orElseThrow();
        assertEquals("请输入", cardInput.props().get("placeholder"));

        AiGeneratedNode stack = nodes.stream()
                .filter(n -> "flex".equals(n.type()) && "stack".equals(n.name())).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE, stack.props().get("vertical"));
        assertEquals(root.id(), stack.parentId());
        AiGeneratedNode legend = nodes.stream()
                .filter(n -> "flex".equals(n.type()) && "legend".equals(n.name())).findFirst().orElseThrow();
        assertEquals(stack.id(), legend.parentId(), "legend 保留在 column→stack 区块内");
        assertTrue(nodes.stream().anyMatch(n -> legend.id().equals(n.parentId()) && "销售额".equals(n.props().get("text"))),
                "legend 内文本保留为子节点");

        // 父容器 bbox 必须覆盖其子节点（容器 bbox 自底向上并集 + clamp 视口）
        for (AiGeneratedNode node : nodes) {
            if (node.parentId() == null) {
                continue;
            }
            AiGeneratedNode parent = nodes.stream().filter(p -> p.id().equals(node.parentId())).findFirst().orElseThrow();
            assertTrue(node.left() >= parent.left() - 0.01 && node.top() >= parent.top() - 0.01
                            && node.left() + node.width() <= parent.left() + parent.width() + 0.01
                            && node.top() + node.height() <= parent.top() + parent.height() + 0.01,
                    "子节点 " + node.id() + " 必须位于父容器 " + parent.id() + " 范围内");
        }
        assertEquals(0, outcome.unmapped().size(), "夹具词表全部可映射");

        GenerationValidationOutcome compiled = new StrictGenerationValidatorAdapter()
                .compileAndValidate(outcome.nodes());
        assertTrue(compiled.ok(), () -> "层级映射结果必须通过 AI-11 严格校验: " + compiled.issues());
    }

    @Test
    void mappedNodesPassStrictValidationAndCompileToUiDocumentV2() {
        SirCatalogMapper.MappingOutcome outcome = mapper.map(sampleSir(), 1440, 900);
        GenerationValidationOutcome compiled = new StrictGenerationValidatorAdapter()
                .compileAndValidate(outcome.nodes());

        assertTrue(compiled.ok(), () -> "映射结果应通过 AI-11 严格校验与 UI Document v2 编译，实际: "
                + compiled.issues());
        assertNotNull(compiled.compiledDocument());
        assertEquals(outcome.nodes().size(), compiled.compiledDocument().path("nodes").size());
    }

    @Test
    void emptySirProducesEmptyOutcomeWithZeroCoverage() {
        SirCatalogMapper.MappingOutcome outcome = mapper.map(new SirDocument(), 1440, 900);
        assertTrue(outcome.nodes().isEmpty());
        assertEquals(0, outcome.totalElements());
        assertEquals(0d, outcome.mappingCoverage(), 0.0001);
    }
}
