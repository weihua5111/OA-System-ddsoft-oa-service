package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.CatalogCounts;
import org.flowengine.studio.application.ai.catalog.CatalogPropSchema;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.design.StudioDesignSystem;
import org.flowengine.studio.application.ai.design.StudioDesignSystemCounts;
import org.flowengine.studio.application.ai.design.StudioDesignTextStyle;
import org.flowengine.studio.application.ai.design.StudioDesignTheme;
import org.flowengine.studio.application.ai.design.StudioDesignToken;
import org.flowengine.studio.application.ai.design.StudioDesignTypography;
import org.flowengine.studio.application.ai.design.StudioDesignUiPreset;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * STUDIO-AI-13 纯单测夹具：小型确定性 Catalog/设计系统/Block/页面内容，不依赖 Spring 容器。
 * 20261227-chenweihua STUDIO-AI-13
 */
final class ContextTestFixtures {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ContextTestFixtures() {
    }

    static JsonNode node(Object value) {
        return value == null ? null : MAPPER.valueToTree(value);
    }

    static CatalogPropSchema prop(String name, String type, boolean required, Object defaultValue,
                                  List<String> options, String description) {
        return new CatalogPropSchema(name, type, required, node(defaultValue), node(options), description);
    }

    static StudioCatalog catalog() {
        List<CatalogComponent> components = List.of(
                new CatalogComponent("button", "按钮", "basic", "basic", "基础按钮组件", "GENERATABLE", true, 1, 1,
                        List.of(prop("text", "string", false, "按钮", null, "按钮文案"),
                                prop("type", "string", false, "default", List.of("primary", "default", "danger"), "按钮类型"),
                                prop("disabled", "boolean", false, false, null, null)),
                        false, List.of(), null, "fixed", List.of("fixed", "hug"),
                        "type=button；props 仅填 text/type/disabled", "需要触发点击操作时使用。"),
                new CatalogComponent("input", "输入框", "basic", "basic", "单行文本输入", "GENERATABLE", true, 1, 1,
                        List.of(prop("placeholder", "string", false, "请输入", null, null),
                                prop("value", "string", false, "", null, null),
                                prop("type", "string", false, "text", List.of("text", "password"), "输入类型")),
                        false, List.of(), null, "fixed", List.of("fixed", "fill"),
                        "type=input；props 仅填 placeholder/value/type", "需要用户输入文本时使用。"),
                new CatalogComponent("statistic", "统计数值", "data", "data", "关键指标数值展示", "GENERATABLE", true, 1, 2,
                        List.of(prop("title", "string", false, "指标", null, null),
                                prop("value", "number", false, 0, null, "数值")),
                        false, List.of(), null, "fixed", List.of("fixed", "fill"),
                        "type=statistic；props 仅填 title/value", "工作台/仪表盘展示关键指标时使用。"),
                new CatalogComponent("table", "数据表格", "data", "data", "结构化数据列表表格", "GENERATABLE", true, 1, 3,
                        List.of(prop("columns", "array", true, List.of(), null, "列定义"),
                                prop("dataSource", "string", false, "", null, "数据源"),
                                prop("bordered", "boolean", false, true, null, null),
                                prop("pageSize", "number", false, 10, null, null),
                                prop("title", "string", false, "数据列表", null, null)),
                        false, List.of(), null, "fill", List.of("fixed", "fill", "hug"),
                        "type=table；props 仅填 columns/dataSource 等", "需要以表格展示多行数据时使用。"),
                new CatalogComponent("chart", "图表", "data", "data", "ECharts 数据可视化图表", "GENERATABLE", true, 2, 4,
                        List.of(prop("option", "object", true, null, null, "ECharts option"),
                                prop("type", "string", false, "line", List.of("line", "bar", "pie"), "图表类型")),
                        false, List.of(), null, "fixed", List.of("fixed", "fill"),
                        "type=chart；option 必须为安全白名单结构", "数据可视化图表展示趋势/占比时使用。"),
                new CatalogComponent("select", "下拉选择", "form", "form", "下拉选项筛选", "GENERATABLE", true, 1, 2,
                        List.of(prop("options", "array", true, List.of(), null, "选项"),
                                prop("value", "string", false, "", null, null)),
                        false, List.of(), null, "fixed", List.of("fixed", "fill"),
                        "type=select；props 仅填 options/value", "需要下拉选择或筛选条件时使用。"),
                new CatalogComponent("modal", "弹窗", "feedback", "feedback", "模态对话框", "BUSINESS", true, 2, 2,
                        List.of(prop("title", "string", false, "提示", null, null),
                                prop("visible", "boolean", false, false, null, null)),
                        true, List.of("text", "button"), 5, "fixed", List.of("fixed"),
                        "type=modal；需要确认或提示时使用", "需要弹出对话框时使用。"),
                new CatalogComponent("group", "分组", "design", "container", "画布分组容器（内部）", "DESIGN_ONLY", false, 3, 1,
                        List.of(), true, List.of(), 20, "fixed", List.of("fixed"),
                        "不可生成内部类型", "仅编辑器内部使用"));
        CatalogCounts counts = new CatalogCounts(components.size(), 7, 1,
                Map.of("GENERATABLE", 6, "BUSINESS", 1, "DESIGN_ONLY", 1), Map.of());
        return new StudioCatalog("studio.catalog/v1", counts, components);
    }

    static CatalogExamples examples() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("button", List.of("{\"type\":\"button\",\"width\":120,\"height\":32,\"props\":{\"text\":\"新建\",\"type\":\"primary\"}}"));
        map.put("table", List.of("{\"type\":\"table\",\"width\":960,\"height\":480,\"props\":{\"title\":\"订单列表\",\"pageSize\":10}}"));
        return CatalogExamples.fromMap(map);
    }

    static StudioDesignSystem designSystem() {
        List<StudioDesignToken> tokens = List.of(
                new StudioDesignToken("color/bg/default", "背景色", "color", "builtin", List.of("light", "dark"),
                        "页面背景", Map.of("light", "#ffffff", "dark", "#141414")),
                new StudioDesignToken("color/primary", "主色", "color", "builtin", List.of("light", "dark"),
                        "品牌主色", Map.of("light", "#1677ff", "dark", "#3b82f6")),
                new StudioDesignToken("radius/md", "中圆角", "radius", "builtin", List.of("light", "dark"),
                        null, Map.of("light", "6px", "dark", "6px")));
        Map<String, StudioDesignTheme> themes = new LinkedHashMap<>();
        themes.put("light", new StudioDesignTheme("light", "light", List.of("builtin"), List.of(),
                Map.of("accent", "color/primary"), Map.of()));
        themes.put("dark", new StudioDesignTheme("dark", "dark", List.of("builtin"), List.of(),
                Map.of("accent", "color/primary"), Map.of()));
        StudioDesignSystemCounts counts = new StudioDesignSystemCounts(1, tokens.size(), 0, 2, 1, 1, Map.of("color", 2));
        return new StudioDesignSystem("studio.design-system/v1", counts, tokens, List.<StudioDesignTextStyle>of(),
                themes, new StudioDesignTypography("system-ui", 14, 400),
                List.of(new StudioDesignUiPreset("preset-card", "card", "卡片", "指标卡", "展示关键指标")));
    }

    static BlockRetriever blocks() {
        List<BlockSummary> list = List.of(
                new BlockSummary("block-kpi-card-group", "KPI 卡组", "标题 + 4 个统计数值卡", "kpi",
                        List.of("frame", "text", "statistic"), "工作台/仪表盘顶部展示关键指标时使用。",
                        "980x156 容器：frame + text + 4×statistic"),
                new BlockSummary("block-chart-card", "图表卡", "标题 + 折线/柱状图 + 指标", "chart",
                        List.of("frame", "text", "chart", "statistic"), "仪表盘展示趋势图表时使用。",
                        "480x300：frame + chart + statistic"),
                new BlockSummary("block-table-list", "数据列表", "筛选 + 表格 + 分页", "table",
                        List.of("table", "button", "input", "select"), "列表页展示多行结构化数据时使用。",
                        "960x520：table + button + input"),
                new BlockSummary("block-login-card", "登录卡", "账号密码登录表单", "auth",
                        List.of("frame", "input", "button"), "登录页使用账号密码登录时使用。",
                        "420x360：frame + input×2 + button"),
                new BlockSummary("block-filter-bar", "筛选栏", "关键字 + 状态筛选 + 查询/重置", "filter",
                        List.of("frame", "input", "select", "button"), "列表页顶部多条件筛选时使用。",
                        "960x96：input + select + button"));
        return BlockRetriever.of(list);
    }

    static String pageContentJson() {
        return """
                {
                  "version": "1",
                  "dataSources": [{"id":"ds_secret","url":"http://internal.example/secret","token":"SECRET_TOKEN"}],
                  "variables": [{"name":"internalVar","value":"SECRET"}],
                  "nodes": [
                    {"id":"n_root","type":"frame","parentId":null,"name":"订单页","left":0,"top":0,"width":960,"height":600,
                     "style":{"fill":{"type":"solid","color":"#ffffff"}},
                     "props":{"text":"订单管理","apiToken":"TOPSECRET","onclick":"alert(1)"}},
                    {"id":"n_title","type":"text","parentId":"n_root","name":"标题","left":24,"top":16,"width":320,"height":36,
                     "props":{"text":"订单列表"}},
                    {"id":"n_btn","type":"button","parentId":"n_root","name":"新建订单","left":800,"top":16,"width":120,"height":32,
                     "props":{"text":"新建","secret":"HIDDEN_VALUE"}},
                    {"id":"n_table","type":"table","parentId":"n_root","name":"订单表格","left":24,"top":72,"width":912,"height":480,
                     "props":{"title":"订单数据","dataSource":"SECRET_DS_BINDING"}}
                  ]
                }""";
    }

    static String selectionContextJson() {
        return "{\"left\":10,\"top\":20,\"width\":300,\"height\":200,\"nodeIds\":[\"n_btn\",\"n_missing\"],"
                + "\"secret\":\"SELECTION_SECRET\"}";
    }

    static ContextAssemblyRequest richRequest() {
        return new ContextAssemblyRequest(
                "展示订单数据表格，含筛选和图表",
                List.of("data"),
                "table",
                pageContentJson(),
                List.of("n_btn"),
                selectionContextJson());
    }
}
