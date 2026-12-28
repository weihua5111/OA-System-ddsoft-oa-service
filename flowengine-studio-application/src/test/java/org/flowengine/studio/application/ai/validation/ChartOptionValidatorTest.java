package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-11-WP1：ECharts option 安全白名单 Java 独立实现单测
 * （语义对齐前端 optionValidator.ts；覆盖合法/注入/未知字段/原型污染/非有限数/超深超大）。
 */
@Tag("local")
class ChartOptionValidatorTest {

    private static JsonNode json(String text) {
        try {
            return StudioAiValidationTestSupport.MAPPER.readTree(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String joined(Object raw) {
        return String.join("|", ChartOptionValidator.validateChartOption(raw));
    }

    @Test
    void allowsValidDataAndStyleFields() {
        String raw = """
                {
                  "color": ["#2563eb", "#10b981"],
                  "backgroundColor": "transparent",
                  "title": {"text": "销售额趋势", "left": "center", "textStyle": {"color": "#111827", "fontSize": 14}},
                  "tooltip": {"show": true, "trigger": "axis", "renderMode": "richText", "formatter": "{b}: {c}",
                              "textStyle": {"color": "#111827"}},
                  "legend": {"show": true, "type": "scroll", "orient": "horizontal", "top": 4,
                             "textStyle": {"color": "#111827"}},
                  "grid": {"left": 12, "right": 16, "top": 40, "bottom": 12, "containLabel": true},
                  "xAxis": {"type": "category", "data": ["1月", "2月"], "axisLabel": {"color": "#6b7280"}},
                  "yAxis": {"type": "value", "splitLine": {"show": true,
                            "lineStyle": {"color": "#e5e7eb", "type": "dashed"}}},
                  "series": [{"type": "line", "name": "销售额", "smooth": true, "data": [120, 160],
                              "lineStyle": {"color": "#2563eb", "width": 2},
                              "areaStyle": {"color": "#2563eb", "opacity": 0.2}}]
                }
                """;
        JsonNode option = json(raw);
        assertEquals(List.of(), ChartOptionValidator.validateChartOption(option));
        ChartOptionValidator.ChartValidationResult result = ChartOptionValidator.validateOption(option, "option");
        assertTrue(result.ok());
        assertNotNull(result.option());
        assertEquals(option, result.option());
        // Java Map 输入同样接受（纯数据 preclone）
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("series", List.of(Map.of("type", "bar", "data", List.of(1, 2))));
        assertTrue(ChartOptionValidator.validateOption(map, "option").ok());
    }

    @Test
    void rejectsFunctionAndArrowFormatterStringsAndFunctionValues() {
        String fn = joined(json("""
                {"tooltip": {"formatter": "function(){ return \\"<img src=x onerror=alert(1)>\\"; }"},
                 "series": [{"type": "line", "data": [1, 2]}]}
                """));
        assertTrue(fn.contains("禁止函数字符串"), fn);

        String arrow = joined(json("""
                {"series": [{"type": "line", "data": [1],
                  "label": {"show": true, "formatter": "(p) => p.value"}}]}
                """));
        assertTrue(arrow.contains("禁止箭头函数字符串"), arrow);

        Map<String, Object> withFunction = new LinkedHashMap<>();
        withFunction.put("tooltip", Map.of("formatter", (Function<Object, String>) Object::toString));
        withFunction.put("series", List.of(Map.of("type", "line", "data", List.of(1))));
        String fnValue = joined(withFunction);
        assertTrue(fnValue.contains("禁止函数值"), fnValue);
    }

    @Test
    void rejectsHtmlInlineEventsAndDataHtmlAcrossFields() {
        String formatter = joined(json("""
                {"tooltip": {"formatter": "<img src=x onerror=alert(1)>"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(formatter.contains("禁止 HTML") || formatter.contains("禁止内联事件属性"), formatter);

        String title = joined(json("""
                {"title": {"text": "<script>alert(1)</script>"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(title.contains("禁止 HTML"), title);

        String dataItem = joined(json("""
                {"series": [{"type": "line", "data": ["<img src=x onerror=alert(1)>"]}]}
                """));
        assertFalse(dataItem.isEmpty());
        assertTrue(dataItem.contains("禁止 HTML") || dataItem.contains("禁止内联事件属性"), dataItem);
    }

    @Test
    void rejectsScriptUrlsDataTextHtmlAndUnknownLinkField() {
        String plain = joined(json("""
                {"title": {"text": "javascript:alert(1)"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(plain.contains("禁止脚本 URL"), plain);

        String dataUrl = joined(json("""
                {"tooltip": {"formatter": "data:text/html,<b>x</b>"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertFalse(dataUrl.isEmpty());
        assertTrue(dataUrl.contains("禁止 HTML data URL") || dataUrl.contains("禁止 HTML"), dataUrl);

        String link = joined(json("""
                {"series": [{"type": "graph", "data": [{"name": "A"}],
                  "links": [{"source": "A", "target": "A", "link": "javascript:alert(1)"}]}]}
                """));
        assertFalse(link.isEmpty());
        assertTrue(link.contains("link"), link);
    }

    @Test
    void rejectsRichHtmlRenderModeHtmlAndUnknownFields() {
        // tooltip.rich 不在白名单字段内
        String rich = joined(json("""
                {"tooltip": {"rich": {"a": {"color": "#fff", "text": "<img onerror=alert(1)>"}}},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(rich.contains("不在白名单字段内"), rich);

        // tooltip.renderMode 仅允许 richText
        String htmlMode = joined(json("""
                {"tooltip": {"renderMode": "html"}, "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(htmlMode.contains("不在允许枚举内"), htmlMode);

        String unknown = joined(json("""
                {"script": "alert(1)", "series": [{"type": "line", "data": [1], "onClick": true}]}
                """));
        assertTrue(unknown.contains("option.script: 不在白名单字段内"), unknown);
        assertTrue(unknown.contains("option.series[0].onClick: 不在白名单字段内"), unknown);
    }

    @Test
    void rejectsPrototypePollutionKeys() {
        ObjectNode option = StudioAiValidationTestSupport.MAPPER.createObjectNode();
        option.putObject("__proto__").put("x", 1);
        option.putArray("series").addObject().put("type", "line").putArray("data").add(1);
        String errors = joined(option);
        assertTrue(errors.contains("禁止的字段名"), errors);

        ObjectNode withConstructor = StudioAiValidationTestSupport.MAPPER.createObjectNode();
        ObjectNode seriesItem = withConstructor.putArray("series").addObject();
        seriesItem.put("type", "line");
        seriesItem.putObject("constructor").put("x", 1);
        String constructorErrors = joined(withConstructor);
        assertTrue(constructorErrors.contains("禁止的字段名"), constructorErrors);
    }

    @Test
    void rejectsNonFiniteNumbersDeepNestingAndOversizedArrays() {
        Map<String, Object> nan = new LinkedHashMap<>();
        nan.put("series", List.of(Map.of("type", "line", "data", List.of(Double.NaN))));
        assertTrue(joined(nan).contains("禁止非有限数值"), joined(nan));

        // 数据嵌套超过 6 层（dataItemRule depth>6）
        Map<String, Object> node = Map.of("name", "leaf");
        for (int i = 0; i < 8; i++) {
            node = Map.of("name", "n" + i, "children", List.of(node));
        }
        Map<String, Object> deep = new LinkedHashMap<>();
        deep.put("series", List.of(Map.of("type", "line", "data", List.of(node))));
        String deepErrors = joined(deep);
        assertFalse(deepErrors.isEmpty());
        assertTrue(deepErrors.contains("超过 6 层") || deepErrors.contains("嵌套层数超过上限"), deepErrors);

        // 超大数组（series.data 上限 5000）
        List<Integer> big = new ArrayList<>();
        for (int i = 0; i < 5001; i++) {
            big.add(i);
        }
        Map<String, Object> oversized = new LinkedHashMap<>();
        oversized.put("series", List.of(Map.of("type", "line", "data", big)));
        assertTrue(joined(oversized).contains("数组长度超过上限"), joined(oversized));
    }

    @Test
    void allowsTwelveSeriesTypesAndRejectsUnknown() {
        assertEquals(12, ChartOptionValidator.ALLOWED_SERIES_TYPES.size());
        assertTrue(ChartOptionValidator.ALLOWED_SERIES_TYPES.contains("area"));
        for (String type : ChartOptionValidator.ALLOWED_SERIES_TYPES) {
            Map<String, Object> option = Map.of("series", List.of(Map.of("type", type, "data", List.of(1, 2))));
            assertTrue(ChartOptionValidator.validateOption(option, "option").ok(), "series.type 应允许: " + type);
        }
        Map<String, Object> unknown = Map.of("series", List.of(Map.of("type", "candlestick", "data", List.of(1))));
        assertTrue(joined(unknown).contains("不在允许枚举内"), joined(unknown));
    }

    @Test
    void rejectsExternalResourceReferencesInStrings() {
        String cssUrl = joined(json("""
                {"tooltip": {"formatter": "url(https://evil.example/a.js)"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(cssUrl.contains("禁止外部资源引用"), cssUrl);

        String importRule = joined(json("""
                {"title": {"text": "@import url(evil.css)"},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(importRule.contains("禁止外部资源引用"), importRule);

        String srcAttr = joined(json("""
                {"title": {"text": "src=\\"https://evil.example/x.js\\""},
                 "series": [{"type": "line", "data": [1]}]}
                """));
        assertTrue(srcAttr.contains("禁止外部资源引用"), srcAttr);
    }

    @Test
    void unsafeChartStringReasonMatchesFrontendSemantics() {
        assertTrue(ChartOptionValidator.unsafeChartStringReason("function(){return 1}").contains("禁止函数字符串"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("(p) => p.value").contains("禁止箭头函数字符串"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("<b>x</b>").contains("禁止 HTML"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("onerror = alert(1)").contains("禁止内联事件属性"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("javascript:alert(1)").contains("禁止脚本 URL"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("data:text/html,alert(1)").contains("禁止 HTML data URL"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("expression(alert(1))").contains("禁止 CSS expression"));
        assertTrue(ChartOptionValidator.unsafeChartStringReason("new Function('x')").contains("禁止动态构造函数"));
        assertEquals(null, ChartOptionValidator.unsafeChartStringReason("销售额趋势 {b}: {c}"));
    }
}
