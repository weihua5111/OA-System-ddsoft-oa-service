package org.flowengine.studio.application.ai.session;

import org.flowengine.studio.application.ai.context.ContextBudget;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-10 会话上下文装配验收：
 * 页面摘要白名单（不泄露 style/events/未授权 props）、确定性、历史轮次渲染与预算裁剪、畸形历史安全降级。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class SessionContextAssemblerTest {

    private static final String PAGE_WITH_SENSITIVE_FIELDS = """
            {"nodes":[
              {"id":"n_root","type":"text","name":"根节点","left":0,"top":0,"width":400,"height":300,
               "rotate":0,
               "style":{"color":"#secretColor","fontSize":17,"secretCss":"x"},
               "props":{"text":"订单管理","dataSource":"secret_ds","apiToken":"secret_token"},
               "events":[{"type":"onClick","handler":"runSecret()"}],
               "dataSources":[{"id":"ds_1","sql":"select secret from t"}]},
              {"id":"n_child","type":"button","parentId":"n_root","name":"按钮","left":10,"top":50,
               "width":100,"height":32,"rotate":0,"style":{},"props":{"text":"提交"}}
            ]}""";

    @Test
    void pageSummaryIsBuiltFromWhitelistWithoutLeakingUnauthorizedFields() {
        String selectionJson = "{\"nodeIds\":[\"n_root\"],\"bounds\":{\"left\":0,\"top\":0,\"width\":100,\"height\":60},"
                + "\"secretField\":\"should_not_leak\"}";
        SessionContextAssembler.SessionContext context = SessionContextAssembler.assemble(
                PAGE_WITH_SENSITIVE_FIELDS, List.of("n_root"), selectionJson, "[]");

        assertTrue(context.rendered().contains("页面摘要（节点数=2"), context.rendered());
        assertTrue(context.rendered().contains("[n_root]"), context.rendered());
        assertTrue(context.rendered().contains("[n_child]"), context.rendered());
        assertTrue(context.rendered().contains("订单管理"), context.rendered());
        assertTrue(context.rendered().contains("选区区域：left=0"), context.rendered());
        assertTrue(context.selectionSummary().contains("选中节点 [n_root]"), context.selectionSummary());

        String all = context.rendered() + context.selectionSummary() + context.pageSummary();
        assertFalse(all.contains("secretColor"), "不得输出 style 值: " + all);
        assertFalse(all.contains("fontSize"), "不得输出 style 字段: " + all);
        assertFalse(all.contains("secretCss"), "不得输出 style 字段: " + all);
        assertFalse(all.contains("secret_ds"), "不得输出数据绑定: " + all);
        assertFalse(all.contains("secret_token"), "不得输出未授权 props: " + all);
        assertFalse(all.contains("runSecret"), "不得输出事件处理器: " + all);
        assertFalse(all.contains("events"), "不得输出 events 字段: " + all);
        assertFalse(all.contains("dataSources"), "不得输出 dataSources 字段: " + all);
        assertFalse(all.contains("select secret"), "不得输出数据源 SQL: " + all);
        assertFalse(all.contains("should_not_leak"), "不得输出选区未授权字段: " + all);

        assertTrue(context.rendered().contains("（无历史轮次）"), context.rendered());
        assertEquals(context.chars(), context.rendered().length());
        assertEquals((context.chars() + 3) / 4, context.estimatedTokens());
        assertFalse(context.pageSummaryTruncated());
        assertEquals(0, context.totalTurns());
    }

    @Test
    void assemblyIsDeterministicForSameInput() {
        String history = """
                [{"turn":1,"instruction":"把标题改成订单管理","ops":["style:n_root"],
                  "added":[],"updated":["n_root"],"removed":[],"draftId":11,"baseRevision":3}]""";
        SessionContextAssembler.SessionContext first = SessionContextAssembler.assemble(
                PAGE_WITH_SENSITIVE_FIELDS, List.of("n_root"),
                "{\"nodeIds\":[\"n_root\"]}", history);
        SessionContextAssembler.SessionContext second = SessionContextAssembler.assemble(
                PAGE_WITH_SENSITIVE_FIELDS, List.of("n_root"),
                "{\"nodeIds\":[\"n_root\"]}", history);
        assertEquals(first.rendered(), second.rendered());
        assertEquals(first.chars(), second.chars());
        assertEquals(first.estimatedTokens(), second.estimatedTokens());
        assertEquals(first.trims(), second.trims());
        assertEquals(first.historySummary(), second.historySummary());
    }

    @Test
    void historyTurnsRenderWhitelistedFieldsInChronologicalOrder() {
        String history = """
                [
                  {"turn":1,"instruction":"改标题文案","ops":["props:n_root"],"added":[],"updated":["n_root"],
                   "removed":[],"draftId":11,"baseRevision":3,"secret":"hidden_value"},
                  {"turn":2,"instruction":"新增按钮","ops":["add:n_btn"],"added":["n_btn"],"updated":[],
                   "removed":[],"draftId":12,"baseRevision":4}
                ]""";
        SessionContextAssembler.SessionContext context = SessionContextAssembler.assemble(
                PAGE_WITH_SENSITIVE_FIELDS, null, "{}", history);

        assertEquals(2, context.totalTurns());
        assertEquals(2, context.includedTurns());
        assertEquals(0, context.droppedTurns());
        String summary = context.historySummary();
        assertTrue(summary.contains("- 第1轮：改标题文案（ops=props:n_root；updated=[n_root]；draft=#11）"), summary);
        assertTrue(summary.contains("- 第2轮：新增按钮（ops=add:n_btn；added=[n_btn]；draft=#12）"), summary);
        assertTrue(summary.indexOf("第1轮") < summary.indexOf("第2轮"), "历史应按旧→新顺序渲染: " + summary);
        assertFalse(summary.contains("hidden_value"), "历史非白名单字段不得进入上下文: " + summary);
        assertFalse(summary.contains("baseRevision"), "历史原始 JSON 字段名不应直接输出: " + summary);
    }

    @Test
    void trimsOldestTurnsWhenContextBudgetIsExceeded() {
        ContextProperties properties = new ContextProperties();
        properties.setTotalBudgetChars(600);
        properties.setPageSummaryBudgetChars(300);
        properties.setEstimatedCharsPerToken(4);
        ContextBudget budget = new ContextBudget(properties);

        String smallPage = """
                {"nodes":[{"id":"n1","type":"text","name":"标题","left":0,"top":0,"width":100,"height":30,
                 "rotate":0,"style":{},"props":{"text":"旧"}}]}""";
        List<String> entries = new ArrayList<>();
        for (int turn = 1; turn <= 8; turn++) {
            entries.add("{\"turn\":" + turn + ",\"instruction\":\"" + "修改说明".repeat(10)
                    + "第" + turn + "轮\",\"ops\":[\"style:n_root\"],\"added\":[],\"updated\":[\"n_root\"],"
                    + "\"removed\":[],\"draftId\":" + (100 + turn) + "}");
        }
        String history = "[" + String.join(",", entries) + "]";

        SessionContextAssembler.SessionContext context = SessionContextAssembler.assemble(
                smallPage, null, "{}", history, budget);

        assertTrue(context.chars() <= 600, "装配结果不得超过总预算: " + context.chars());
        assertTrue(context.droppedTurns() > 0, "预算不足时必须裁剪历史轮次");
        assertEquals(context.totalTurns(), context.includedTurns() + context.droppedTurns());
        assertTrue(context.includedTurns() > 0, "预算内应至少保留最近轮次");
        assertTrue(context.trims().contains("history:dropped=" + context.droppedTurns()),
                () -> "trims 应记录裁剪轮次: " + context.trims());
        String summary = context.historySummary();
        assertTrue(summary.contains("第8轮"), "必须优先保留最新轮次: " + summary);
        assertFalse(summary.contains("第1轮"), "最旧轮次应被优先裁剪: " + summary);
    }

    @Test
    void rendersAtMostTwentyRecentTurns() {
        List<String> entries = new ArrayList<>();
        for (int turn = 1; turn <= 25; turn++) {
            entries.add("{\"turn\":" + turn + ",\"instruction\":\"指令" + turn + "\"}");
        }
        List<String> lines = SessionContextAssembler.renderHistoryLines("[" + String.join(",", entries) + "]", null);
        assertEquals(20, lines.size());
        assertTrue(lines.get(0).contains("第6轮"), lines.get(0));
        assertTrue(lines.get(19).contains("第25轮"), lines.get(19));
    }

    @Test
    void malformedHistoryDegradesSafely() {
        List<String> trims = new ArrayList<>();
        assertTrue(SessionContextAssembler.renderHistoryLines("not-json", trims).isEmpty());
        assertTrue(trims.contains("history:invalid"));

        List<String> trims2 = new ArrayList<>();
        assertTrue(SessionContextAssembler.renderHistoryLines("{\"turn\":1}", trims2).isEmpty());
        assertTrue(trims2.contains("history:invalid"));

        SessionContextAssembler.SessionContext context = SessionContextAssembler.assemble(
                PAGE_WITH_SENSITIVE_FIELDS, null, "{}", "not-json");
        assertTrue(context.rendered().contains("（无历史轮次）"), context.rendered());
        assertEquals(0, context.totalTurns());
        assertTrue(context.trims().contains("history:invalid"), () -> context.trims().toString());
    }

    @Test
    void historyEntriesParsesOnlyObjectEntries() {
        List<Map<String, Object>> entries = SessionContextAssembler.historyEntries(
                "[{\"turn\":1,\"instruction\":\"改\"},\"bad\",null,{\"turn\":2}]");
        assertEquals(2, entries.size());
        assertEquals("改", entries.get(0).get("instruction"));
        assertTrue(SessionContextAssembler.historyEntries("{}").isEmpty());
        assertTrue(SessionContextAssembler.historyEntries(null).isEmpty());
    }
}
