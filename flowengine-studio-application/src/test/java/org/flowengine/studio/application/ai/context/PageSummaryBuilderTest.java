package org.flowengine.studio.application.ai.context;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STUDIO-AI-13 WP1：页面摘要器（结构树 / 节点 id 索引 / 选区 / 长度限制 / 不泄露未授权字段）单测。 */
@Tag("local")
class PageSummaryBuilderTest {

    private final PageSummaryBuilder builder = new PageSummaryBuilder();

    @Test
    void buildsTreeIndexAndSelectionFromV1Document() {
        PageSummaryBuilder.PageSummary summary = builder.build(
                ContextTestFixtures.pageContentJson(), List.of("n_btn"),
                ContextTestFixtures.selectionContextJson(), 4000);
        assertEquals(4, summary.nodeCount());
        assertEquals(1, summary.rootCount());
        assertEquals(1, summary.maxDepth());
        String rendered = summary.rendered();
        assertTrue(rendered.startsWith("页面摘要（节点数=4，根节点=1，最大深度=1）："), rendered);
        assertTrue(rendered.contains("结构树："), rendered);
        assertTrue(rendered.contains("- [n_root] frame \"订单页\" @(0,0) 960x600 text=\"订单管理\""), rendered);
        assertTrue(rendered.contains("  - [n_title] text \"标题\" @(24,16) 320x36 text=\"订单列表\""), rendered);
        assertTrue(rendered.contains("  - [n_btn] button \"新建订单\" @(800,16) 120x32 text=\"新建\""), rendered);
        assertTrue(rendered.contains("节点 id 索引："), rendered);
        assertTrue(rendered.contains("- [n_btn] button \"新建订单\" @800,16 120x32 parent=n_root"), rendered);
        assertTrue(rendered.contains("选区摘要："), rendered);
        assertTrue(rendered.contains("选区区域：left=10, top=20, width=300, height=200"), rendered);
        assertTrue(rendered.contains("- 选中节点 [n_btn] button \"新建订单\" text=\"新建\""), rendered);
        assertTrue(rendered.contains("- 选中节点 [n_missing]（未在当前页面找到）"), rendered);
        assertEquals(rendered, builder.build(ContextTestFixtures.pageContentJson(), List.of("n_btn"),
                ContextTestFixtures.selectionContextJson(), 4000).rendered(), "同一输入两次摘要必须一致");
    }

    @Test
    void doesNotLeakUnauthorizedFields() {
        String rendered = builder.build(ContextTestFixtures.pageContentJson(), List.of("n_btn"),
                ContextTestFixtures.selectionContextJson(), 8000).rendered();
        for (String forbidden : List.of("TOPSECRET", "HIDDEN_VALUE", "SECRET_TOKEN", "SECRET_DS_BINDING",
                "SELECTION_SECRET", "internal.example", "onclick", "apiToken", "dataSources", "variables", "alert(1)")) {
            assertFalse(rendered.contains(forbidden), "页面摘要不得泄露未授权字段/值: " + forbidden + "\n" + rendered);
        }
    }

    @Test
    void enforcesMaxCharsAcrossBudgets() {
        for (int maxChars : new int[]{20, 80, 160, 320, 1200}) {
            PageSummaryBuilder.PageSummary summary = builder.build(
                    ContextTestFixtures.pageContentJson(), List.of("n_btn"),
                    ContextTestFixtures.selectionContextJson(), maxChars);
            assertTrue(summary.rendered().length() <= maxChars,
                    "maxChars=" + maxChars + " 被超出: " + summary.rendered().length());
            assertEquals(summary.rendered(), builder.build(ContextTestFixtures.pageContentJson(), List.of("n_btn"),
                    ContextTestFixtures.selectionContextJson(), maxChars).rendered(), "预算裁剪必须确定");
        }
        assertThrows(IllegalArgumentException.class,
                () -> builder.build(ContextTestFixtures.pageContentJson(), List.of(), "", 0));
    }

    @Test
    void supportsV2WrapperAndInvalidInputSafely() {
        String v2 = "{\"version\":\"2.0\",\"theme\":{},\"nodes\":[{\"id\":\"a\",\"type\":\"text\",\"name\":\"标题\","
                + "\"left\":1.5,\"top\":2,\"width\":100,\"height\":20,\"props\":{\"text\":\"你好\"},\"events\":[]}]}";
        PageSummaryBuilder.PageSummary summary = builder.build(v2, 1000);
        assertEquals(1, summary.nodeCount());
        assertTrue(summary.rendered().contains("- [a] text \"标题\" @(1.5,2) 100x20 text=\"你好\""), summary.rendered());

        String wrapped = "{\"pageId\":1,\"content\":\"{\\\"nodes\\\":[{\\\"id\\\":\\\"x\\\",\\\"type\\\":\\\"button\\\",\\\"name\\\":\\\"按钮\\\"}]}\"}";
        PageSummaryBuilder.PageSummary wrappedSummary = builder.build(wrapped, 500);
        assertEquals(1, wrappedSummary.nodeCount());
        assertTrue(wrappedSummary.rendered().contains("- [x] button \"按钮\""), wrappedSummary.rendered());

        PageSummaryBuilder.PageSummary empty = builder.build("", 200);
        assertEquals(0, empty.nodeCount());
        assertTrue(empty.rendered().length() <= 200);
        assertTrue(empty.rendered().contains("无可用节点数据"));

        PageSummaryBuilder.PageSummary invalid = builder.build("{not-json", 200);
        assertEquals(0, invalid.nodeCount());
        assertTrue(invalid.rendered().length() <= 200);
    }

    @Test
    void handlesCyclesOrphansAndNodeCap() {
        String cyclic = "{\"nodes\":["
                + "{\"id\":\"a\",\"type\":\"frame\",\"parentId\":\"b\",\"name\":\"A\"},"
                + "{\"id\":\"b\",\"type\":\"frame\",\"parentId\":\"a\",\"name\":\"B\"},"
                + "{\"id\":\"c\",\"type\":\"text\",\"parentId\":\"missing\",\"name\":\"C\"}"
                + "]}";
        PageSummaryBuilder.PageSummary cycleSummary = builder.build(cyclic, 4000);
        assertEquals(3, cycleSummary.nodeCount());
        assertTrue(cycleSummary.rendered().contains("(环/孤立)"), cycleSummary.rendered());
        assertEquals(1, countOccurrences(cycleSummary.treeSummary(), "[a]"), "环中每个节点只出现一次");
        assertEquals(1, countOccurrences(cycleSummary.treeSummary(), "[b]"), "环中每个节点只出现一次");

        StringBuilder huge = new StringBuilder("{\"nodes\":[");
        for (int i = 0; i < PageSummaryBuilder.MAX_NODES + 20; i++) {
            if (i > 0) {
                huge.append(',');
            }
            huge.append("{\"id\":\"n").append(i).append("\",\"type\":\"text\",\"name\":\"节点").append(i)
                    .append("\",\"left\":0,\"top\":").append(i).append(",\"width\":10,\"height\":10}");
        }
        huge.append("]}");
        PageSummaryBuilder.PageSummary capped = builder.build(huge.toString(), 120_000);
        assertEquals(PageSummaryBuilder.MAX_NODES, capped.nodeCount());
        assertTrue(capped.truncated());
        assertTrue(capped.rendered().contains("已截断至前 " + PageSummaryBuilder.MAX_NODES + " 个节点"));
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
