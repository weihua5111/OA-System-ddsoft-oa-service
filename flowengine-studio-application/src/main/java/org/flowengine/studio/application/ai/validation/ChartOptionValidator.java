package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * STUDIO-AI-11：ECharts option 安全白名单校验器（Java 独立实现，语义对齐前端
 * {@code ddsoft-oa-web/src/views/studio/core/chart/optionValidator.ts}）。
 * <p>
 * 策略：
 * <ol>
 *   <li>先 preclone：只接受纯数据（字符串/有限数/布尔/null/数组/纯对象 Map），函数、非有限数、
 *       类实例（Date/Set/未知对象）、超深/超大结构一律拒绝；</li>
 *   <li>再按声明式白名单逐层校验：未知字段直接拒绝（仅允许数据/样式类字段）；</li>
 *   <li>所有字符串值统一做危险内容检查：函数字符串（function/箭头函数）、HTML 标签/内联事件属性、
 *       javascript:/vbscript:/data:text/html URL、CSS expression、new Function、外链资源引用；</li>
 *   <li>任何拒绝都返回结构化错误列表（路径 + 原因），不抛给渲染层。</li>
 * </ol>
 * 与前端差异说明：前端 {@code CHART_SERIES_TYPES} 为 11 类（area 映射为 line+areaStyle）；
 * 本任务要求 series.type 白名单 12 种，故在 11 类基础上允许 {@code area}（与 Catalog chartType 12 类对齐）。
 * 20261227-chenweihua
 */
public final class ChartOptionValidator {

    public static final int MAX_CHART_OPTION_ERRORS = 32;

    /** series.type 白名单（12 种，对齐 Catalog chartType 12 类）。 */
    public static final List<String> ALLOWED_SERIES_TYPES = List.of(
            "line", "bar", "pie", "area", "scatter", "radar",
            "gauge", "funnel", "heatmap", "treemap", "sankey", "graph");

    /** 顶层 option 允许字段（与前端 CHART_OPTION_ALLOWED_KEYS 一致）。 */
    public static final List<String> ALLOWED_TOP_LEVEL_KEYS = List.of(
            "color", "backgroundColor", "title", "tooltip", "legend", "grid",
            "xAxis", "yAxis", "radar", "visualMap", "dataset", "series");

    private static final int MAX_PRECLONE_DEPTH = 14;
    private static final int MAX_PRECLONE_ARRAY = 50000;
    private static final int MAX_PRECLONE_OBJECT_KEYS = 500;

    private static final Pattern HEX_COLOR =
            Pattern.compile("^#(?:[0-9a-f]{3,4}|[0-9a-f]{6}|[0-9a-f]{8})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FUNC_COLOR =
            Pattern.compile("^(?:rgb|rgba|hsl|hsla)\\(\\s*[0-9.%,\\s/+-]+\\)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAMED_COLOR = Pattern.compile("^[a-z]{3,20}$", Pattern.CASE_INSENSITIVE);
    private static final Pattern POSITION_KEYWORD =
            Pattern.compile("^(?:left|center|right|top|middle|bottom|auto)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern POSITION_PERCENT = Pattern.compile("^-?\\d+(?:\\.\\d+)?%$");

    private ChartOptionValidator() {
    }

    /** 单条 option 校验错误（路径与原因分离，便于映射为结构化 issue）。 */
    public record ChartError(String path, String message) {
        public String format() {
            return path + ": " + message;
        }
    }

    public record ChartValidationResult(boolean ok, JsonNode option, List<ChartError> errors) {
        public List<String> errorMessages() {
            return errors.stream().map(ChartError::format).toList();
        }
    }

    private record Ctx(List<ChartError> errors) {
        Ctx() {
            this(new ArrayList<>());
        }
    }

    @FunctionalInterface
    private interface Rule {
        boolean validate(JsonNode value, String path, Ctx ctx);
    }

    private static boolean fail(Ctx ctx, String path, String message) {
        if (ctx.errors().size() < MAX_CHART_OPTION_ERRORS) {
            ctx.errors().add(new ChartError(path, message));
        }
        return false;
    }

    /* ------------------------------------------------------------------ */
    /* 公开入口                                                             */
    /* ------------------------------------------------------------------ */

    /**
     * 校验并返回安全 option（不抛错）。raw 可为 Map/List/JsonNode/JSON 纯数据。
     *
     * @param raw      候选 option（不可信输入）
     * @param basePath 错误路径前缀（如 {@code option} 或 {@code $.nodes[0].props.option}）
     */
    public static ChartValidationResult validateOption(Object raw, String basePath) {
        String root = basePath == null || basePath.isBlank() ? "option" : basePath;
        List<ChartError> preErrors = new ArrayList<>();
        JsonNode cloned = preclone(raw, root, preErrors, 0);
        if (!preErrors.isEmpty()) {
            return new ChartValidationResult(false, null, List.copyOf(preErrors));
        }
        if (cloned == null || !cloned.isObject()) {
            return new ChartValidationResult(false, null,
                    List.of(new ChartError(root, "顶层必须是纯对象")));
        }
        Ctx ctx = new Ctx();
        CHART_OPTION_RULE.validate(cloned, root, ctx);
        if (!ctx.errors().isEmpty()) {
            return new ChartValidationResult(false, null, List.copyOf(ctx.errors()));
        }
        return new ChartValidationResult(true, cloned, List.of());
    }

    /** 只返回错误消息（与前端 validateChartOption 等价）。 */
    public static List<String> validateChartOption(Object raw) {
        return validateOption(raw, "option").errorMessages();
    }

    /** 只返回结构化错误（路径 + 原因）。 */
    public static List<ChartError> validateErrors(Object raw, String basePath) {
        return validateOption(raw, basePath).errors();
    }

    /** 危险字符串原因（供测试/上层复用）；安全返回 null。 */
    public static String unsafeChartStringReason(String value) {
        return OutputSafetyRules.chartDangerousStringReason(value);
    }

    /* ------------------------------------------------------------------ */
    /* 预克隆                                                               */
    /* ------------------------------------------------------------------ */

    private static JsonNode preclone(Object value, String path, List<ChartError> errors, int depth) {
        if (errors.size() >= MAX_CHART_OPTION_ERRORS) {
            return NullNode.getInstance();
        }
        if (value == null) {
            return NullNode.getInstance();
        }
        if (value instanceof JsonNode node) {
            return precloneNode(node, path, errors, depth);
        }
        if (value instanceof String text) {
            return TextNode.valueOf(text);
        }
        if (value instanceof Boolean bool) {
            return BooleanNode.valueOf(bool);
        }
        if (value instanceof Number number) {
            return numberNode(number, path, errors);
        }
        if (value instanceof Function<?, ?> || value instanceof Runnable) {
            errors.add(new ChartError(path, "禁止函数值"));
            return NullNode.getInstance();
        }
        if (value instanceof Map<?, ?> map) {
            if (depth > MAX_PRECLONE_DEPTH) {
                errors.add(new ChartError(path, "嵌套层数超过上限"));
                return NullNode.getInstance();
            }
            if (map.size() > MAX_PRECLONE_OBJECT_KEYS) {
                errors.add(new ChartError(path, "对象字段数量超过上限"));
                return NullNode.getInstance();
            }
            ObjectNode out = JsonNodeFactory.instance.objectNode();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!(entry.getKey() instanceof String key)) {
                    errors.add(new ChartError(path, "对象键必须是字符串"));
                    continue;
                }
                JsonNode child = preclone(entry.getValue(), path + "." + key, errors, depth + 1);
                out.set(key, child);
            }
            return out;
        }
        if (value instanceof Iterable<?> iterable) {
            if (depth > MAX_PRECLONE_DEPTH) {
                errors.add(new ChartError(path, "嵌套层数超过上限"));
                return NullNode.getInstance();
            }
            List<Object> items = new ArrayList<>();
            for (Object item : iterable) {
                items.add(item);
            }
            return arrayNode(items, path, errors, depth);
        }
        if (value.getClass().isArray()) {
            if (depth > MAX_PRECLONE_DEPTH) {
                errors.add(new ChartError(path, "嵌套层数超过上限"));
                return NullNode.getInstance();
            }
            int length = Array.getLength(value);
            List<Object> items = new ArrayList<>(length);
            for (int i = 0; i < length; i++) {
                items.add(Array.get(value, i));
            }
            return arrayNode(items, path, errors, depth);
        }
        errors.add(new ChartError(path, "不可序列化值（" + value.getClass().getSimpleName() + "）"));
        return NullNode.getInstance();
    }

    private static JsonNode arrayNode(List<Object> items, String path, List<ChartError> errors, int depth) {
        if (items.size() > MAX_PRECLONE_ARRAY) {
            errors.add(new ChartError(path, "数组长度超过上限"));
            return NullNode.getInstance();
        }
        ArrayNode out = JsonNodeFactory.instance.arrayNode();
        for (int i = 0; i < items.size(); i++) {
            out.add(preclone(items.get(i), path + "[" + i + "]", errors, depth + 1));
        }
        return out;
    }

    private static JsonNode numberNode(Number number, String path, List<ChartError> errors) {
        double value = number.doubleValue();
        if (!Double.isFinite(value)) {
            errors.add(new ChartError(path, "禁止非有限数值"));
            return NullNode.getInstance();
        }
        if (number instanceof BigDecimal decimal) {
            return JsonNodeFactory.instance.numberNode(decimal);
        }
        if (number instanceof Integer || number instanceof Long || number instanceof Short || number instanceof Byte) {
            return JsonNodeFactory.instance.numberNode(number.longValue());
        }
        return DoubleNode.valueOf(value);
    }

    private static JsonNode precloneNode(JsonNode value, String path, List<ChartError> errors, int depth) {
        if (errors.size() >= MAX_CHART_OPTION_ERRORS) {
            return NullNode.getInstance();
        }
        if (value == null || value.isNull()) {
            return NullNode.getInstance();
        }
        if (value.isTextual()) {
            return TextNode.valueOf(value.textValue());
        }
        if (value.isBoolean()) {
            return BooleanNode.valueOf(value.booleanValue());
        }
        if (value.isNumber()) {
            if (!Double.isFinite(value.doubleValue())) {
                errors.add(new ChartError(path, "禁止非有限数值"));
                return NullNode.getInstance();
            }
            return value.deepCopy();
        }
        if (value.isArray()) {
            if (depth > MAX_PRECLONE_DEPTH) {
                errors.add(new ChartError(path, "嵌套层数超过上限"));
                return NullNode.getInstance();
            }
            if (value.size() > MAX_PRECLONE_ARRAY) {
                errors.add(new ChartError(path, "数组长度超过上限"));
                return NullNode.getInstance();
            }
            ArrayNode out = JsonNodeFactory.instance.arrayNode();
            for (int i = 0; i < value.size(); i++) {
                out.add(precloneNode(value.get(i), path + "[" + i + "]", errors, depth + 1));
            }
            return out;
        }
        if (value.isObject()) {
            if (depth > MAX_PRECLONE_DEPTH) {
                errors.add(new ChartError(path, "嵌套层数超过上限"));
                return NullNode.getInstance();
            }
            if (value.size() > MAX_PRECLONE_OBJECT_KEYS) {
                errors.add(new ChartError(path, "对象字段数量超过上限"));
                return NullNode.getInstance();
            }
            ObjectNode out = JsonNodeFactory.instance.objectNode();
            Iterator<Map.Entry<String, JsonNode>> fields = value.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                JsonNode child = precloneNode(entry.getValue(), path + "." + entry.getKey(), errors, depth + 1);
                out.set(entry.getKey(), child);
            }
            return out;
        }
        errors.add(new ChartError(path, "不可序列化值（" + value.getNodeType().name().toLowerCase() + "）"));
        return NullNode.getInstance();
    }

    /* ------------------------------------------------------------------ */
    /* 基础规则                                                             */
    /* ------------------------------------------------------------------ */

    private static boolean checkSafeString(Ctx ctx, String value, String path) {
        String reason = OutputSafetyRules.chartDangerousStringReason(value);
        if (reason != null) {
            return fail(ctx, path, reason);
        }
        return true;
    }

    private static Rule stringRule() {
        return (value, path, ctx) -> {
            if (value == null || !value.isTextual()) {
                return fail(ctx, path, "必须是字符串");
            }
            return checkSafeString(ctx, value.textValue(), path);
        };
    }

    private static Rule patternStringRule(Pattern pattern, String label) {
        return (value, path, ctx) -> {
            if (value == null || !value.isTextual()) {
                return fail(ctx, path, "必须是" + label);
            }
            String text = value.textValue();
            if (!checkSafeString(ctx, text, path)) {
                return false;
            }
            if (!pattern.matcher(text).matches()) {
                return fail(ctx, path, "不符合" + label + "格式");
            }
            return true;
        };
    }

    private static Rule numberRule() {
        return (value, path, ctx) -> {
            if (value == null || !value.isNumber() || !Double.isFinite(value.doubleValue())) {
                return fail(ctx, path, "必须是有限数值");
            }
            return true;
        };
    }

    private static Rule booleanRule() {
        return (value, path, ctx) -> {
            if (value == null || !value.isBoolean()) {
                return fail(ctx, path, "必须是布尔值");
            }
            return true;
        };
    }

    private static Rule nullRule() {
        return (value, path, ctx) -> {
            if (value == null || !value.isNull()) {
                return fail(ctx, path, "必须为 null");
            }
            return true;
        };
    }

    private static Rule enumRule(String... values) {
        Set<String> allowed = Set.of(values);
        return (value, path, ctx) -> {
            if (value == null || !value.isTextual()) {
                return fail(ctx, path, "必须是字符串枚举值");
            }
            String text = value.textValue();
            if (!checkSafeString(ctx, text, path)) {
                return false;
            }
            if (!allowed.contains(text)) {
                return fail(ctx, path, "不在允许枚举内（" + text + "）");
            }
            return true;
        };
    }

    private static Rule unionRule(Rule... rules) {
        return (value, path, ctx) -> {
            for (Rule rule : rules) {
                Ctx trial = new Ctx();
                if (rule.validate(value, path, trial)) {
                    return true;
                }
            }
            Ctx trial = new Ctx();
            if (rules.length > 0) {
                rules[0].validate(value, path, trial);
            }
            String message = trial.errors().isEmpty() ? "字段值不符合允许的类型" : trial.errors().get(0).message();
            return fail(ctx, path, message);
        };
    }

    private static Rule arrayRule(Rule item, int maxLength) {
        return (value, path, ctx) -> {
            if (value == null || !value.isArray()) {
                return fail(ctx, path, "必须是数组");
            }
            if (value.size() > maxLength) {
                return fail(ctx, path, "数组长度超过上限 " + maxLength);
            }
            boolean ok = true;
            for (int i = 0; i < value.size(); i++) {
                if (!item.validate(value.get(i), path + "[" + i + "]", ctx)) {
                    ok = false;
                }
            }
            return ok;
        };
    }

    private static Map<String, Rule> fields(Object... keyRulePairs) {
        Map<String, Rule> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyRulePairs.length; i += 2) {
            map.put((String) keyRulePairs[i], (Rule) keyRulePairs[i + 1]);
        }
        return map;
    }

    private static Rule objectRule(Map<String, Rule> fields) {
        return objectRule(fields, null);
    }

    private static Rule objectRule(Map<String, Rule> fields, List<String> requireOneOf) {
        return (value, path, ctx) -> {
            if (value == null || !value.isObject()) {
                return fail(ctx, path, "必须是纯对象");
            }
            boolean ok = true;
            Iterator<Map.Entry<String, JsonNode>> iterator = value.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                String key = entry.getKey();
                if ("__proto__".equals(key) || "constructor".equals(key) || "prototype".equals(key)) {
                    ok = fail(ctx, path + "." + key, "禁止的字段名");
                    continue;
                }
                Rule rule = fields.get(key);
                if (rule == null) {
                    ok = fail(ctx, path + "." + key, "不在白名单字段内");
                    continue;
                }
                if (!rule.validate(entry.getValue(), path + "." + key, ctx)) {
                    ok = false;
                }
            }
            if (requireOneOf != null) {
                boolean any = false;
                for (String key : requireOneOf) {
                    if (value.has(key)) {
                        any = true;
                        break;
                    }
                }
                if (!any) {
                    ok = fail(ctx, path, "至少需要以下字段之一（" + String.join(", ", requireOneOf) + "）");
                }
            }
            return ok;
        };
    }

    /* ------------------------------------------------------------------ */
    /* 样式类复用规则                                                       */
    /* ------------------------------------------------------------------ */

    private static final Rule COLOR_RULE = (value, path, ctx) -> {
        if (value == null || !value.isTextual()) {
            return fail(ctx, path, "颜色必须是字符串");
        }
        String text = value.textValue();
        if (!checkSafeString(ctx, text, path)) {
            return false;
        }
        if (!HEX_COLOR.matcher(text).matches()
                && !FUNC_COLOR.matcher(text).matches()
                && !NAMED_COLOR.matcher(text).matches()) {
            return fail(ctx, path, "颜色格式不在允许范围（hex/rgb/hsl/颜色名）");
        }
        return true;
    };

    private static final Rule POSITION_RULE = unionRule(
            numberRule(),
            patternStringRule(POSITION_KEYWORD, "位置关键字"),
            patternStringRule(POSITION_PERCENT, "百分比位置")
    );

    private static final Rule FONT_WEIGHT_RULE = unionRule(
            numberRule(),
            enumRule("normal", "bold", "bolder", "lighter")
    );

    private static final Rule TEXT_STYLE_RULE = objectRule(fields(
            "color", COLOR_RULE,
            "fontSize", numberRule(),
            "fontWeight", FONT_WEIGHT_RULE,
            "fontFamily", stringRule(),
            "lineHeight", numberRule()
    ));

    private static final Rule LINE_STYLE_RULE = objectRule(fields(
            "color", COLOR_RULE,
            "width", numberRule(),
            "type", enumRule("solid", "dashed", "dotted"),
            "opacity", numberRule(),
            "curveness", numberRule()
    ));

    private static final Rule COLOR_STOP_RULE = (value, path, ctx) -> {
        if (value == null || !value.isArray() || value.size() != 2) {
            return fail(ctx, path, "需为 [比例, 颜色]");
        }
        boolean a = numberRule().validate(value.get(0), path + "[0]", ctx);
        boolean b = COLOR_RULE.validate(value.get(1), path + "[1]", ctx);
        return a && b;
    };

    private static final Rule COLOR_STOPS_RULE = arrayRule(COLOR_STOP_RULE, 8);

    private static final Rule GAUGE_LINE_STYLE_RULE = objectRule(fields(
            "color", unionRule(COLOR_RULE, COLOR_STOPS_RULE),
            "width", numberRule(),
            "type", enumRule("solid", "dashed", "dotted"),
            "opacity", numberRule()
    ));

    private static final Rule ITEM_STYLE_RULE = objectRule(fields(
            "color", COLOR_RULE,
            "borderColor", COLOR_RULE,
            "borderWidth", numberRule(),
            "borderRadius", unionRule(numberRule(), arrayRule(numberRule(), 4)),
            "opacity", numberRule()
    ));

    private static final Rule LABEL_RULE = objectRule(fields(
            "show", booleanRule(),
            "position", enumRule("inside", "outside", "top", "left", "right", "bottom",
                    "insideLeft", "insideRight", "insideTop", "insideBottom", "center"),
            "color", COLOR_RULE,
            "fontSize", numberRule(),
            "fontWeight", FONT_WEIGHT_RULE,
            "formatter", stringRule(),
            "rotate", numberRule(),
            "distance", numberRule()
    ));

    private static final Rule AXIS_POINTER_RULE = objectRule(fields(
            "type", enumRule("line", "shadow", "none"),
            "lineStyle", LINE_STYLE_RULE
    ));

    /* ------------------------------------------------------------------ */
    /* 数据项 / 连线规则（递归）                                             */
    /* ------------------------------------------------------------------ */

    private static Rule dataItemRule(int depth) {
        return (value, path, ctx) -> {
            if (depth > 6) {
                return fail(ctx, path, "数据嵌套过深（超过 6 层）");
            }
            if (value == null || value.isNull() || value.isBoolean()) {
                return true;
            }
            if (value.isNumber()) {
                if (!Double.isFinite(value.doubleValue())) {
                    return fail(ctx, path, "禁止非有限数值");
                }
                return true;
            }
            if (value.isTextual()) {
                return checkSafeString(ctx, value.textValue(), path);
            }
            if (value.isArray()) {
                if (value.size() > 2000) {
                    return fail(ctx, path, "数据数组过长");
                }
                boolean ok = true;
                for (int i = 0; i < value.size(); i++) {
                    if (!dataItemRule(depth + 1).validate(value.get(i), path + "[" + i + "]", ctx)) {
                        ok = false;
                    }
                }
                return ok;
            }
            if (value.isObject()) {
                Rule childrenRule = arrayRule(dataItemRule(depth + 1), 1000);
                return objectRule(fields(
                        "name", stringRule(),
                        "value", unionRule(numberRule(), stringRule(), arrayRule(numberRule(), 10), nullRule()),
                        "children", childrenRule,
                        "itemStyle", ITEM_STYLE_RULE,
                        "label", LABEL_RULE,
                        "areaStyle", objectRule(fields("color", COLOR_RULE, "opacity", numberRule())),
                        "lineStyle", LINE_STYLE_RULE,
                        "category", unionRule(stringRule(), numberRule()),
                        "symbolSize", numberRule(),
                        "id", stringRule(),
                        "source", unionRule(stringRule(), numberRule()),
                        "target", unionRule(stringRule(), numberRule())
                )).validate(value, path, ctx);
            }
            return fail(ctx, path, "不支持的数据项类型");
        };
    }

    private static final Rule LINK_ITEM_RULE = objectRule(fields(
            "source", unionRule(stringRule(), numberRule()),
            "target", unionRule(stringRule(), numberRule()),
            "value", numberRule(),
            "lineStyle", objectRule(fields(
                    "color", COLOR_RULE,
                    "width", numberRule(),
                    "type", enumRule("solid", "dashed", "dotted"),
                    "opacity", numberRule(),
                    "curveness", numberRule()
            ))
    ));

    /* ------------------------------------------------------------------ */
    /* 顶层组件规则                                                         */
    /* ------------------------------------------------------------------ */

    private static final Rule TITLE_RULE = objectRule(fields(
            "text", stringRule(),
            "subtext", stringRule(),
            "left", POSITION_RULE,
            "right", POSITION_RULE,
            "top", POSITION_RULE,
            "bottom", POSITION_RULE,
            "textAlign", enumRule("auto", "left", "center", "right"),
            "textStyle", TEXT_STYLE_RULE,
            "subtextStyle", TEXT_STYLE_RULE
    ));

    private static final Rule TOOLTIP_RULE = objectRule(fields(
            "show", booleanRule(),
            "trigger", enumRule("item", "axis", "none"),
            "confine", booleanRule(),
            "renderMode", enumRule("richText"),
            "backgroundColor", COLOR_RULE,
            "borderColor", COLOR_RULE,
            "borderWidth", numberRule(),
            "formatter", stringRule(),
            "textStyle", TEXT_STYLE_RULE,
            "axisPointer", AXIS_POINTER_RULE
    ));

    private static final Rule LEGEND_RULE = objectRule(fields(
            "show", booleanRule(),
            "type", enumRule("plain", "scroll"),
            "orient", enumRule("horizontal", "vertical"),
            "left", POSITION_RULE,
            "right", POSITION_RULE,
            "top", POSITION_RULE,
            "bottom", POSITION_RULE,
            "itemWidth", numberRule(),
            "itemHeight", numberRule(),
            "itemGap", numberRule(),
            "selectedMode", unionRule(booleanRule(), enumRule("single", "multiple")),
            "data", arrayRule(unionRule(stringRule(), numberRule()), 200),
            "textStyle", TEXT_STYLE_RULE
    ));

    private static final Rule GRID_RULE = objectRule(fields(
            "show", booleanRule(),
            "left", POSITION_RULE,
            "right", POSITION_RULE,
            "top", POSITION_RULE,
            "bottom", POSITION_RULE,
            "containLabel", booleanRule(),
            "backgroundColor", COLOR_RULE,
            "borderColor", COLOR_RULE,
            "borderWidth", numberRule()
    ));

    private static final Rule AXIS_RULE = objectRule(fields(
            "show", booleanRule(),
            "type", enumRule("category", "value", "time", "log"),
            "name", stringRule(),
            "nameLocation", enumRule("end", "middle", "start", "center"),
            "boundaryGap", unionRule(booleanRule(), arrayRule(unionRule(numberRule(), stringRule()), 2)),
            "inverse", booleanRule(),
            "min", unionRule(numberRule(), enumRule("dataMin")),
            "max", unionRule(numberRule(), enumRule("dataMax")),
            "interval", numberRule(),
            "data", arrayRule(unionRule(stringRule(), numberRule()), 1000),
            "axisLine", objectRule(fields("show", booleanRule(), "lineStyle", LINE_STYLE_RULE)),
            "axisTick", objectRule(fields("show", booleanRule(), "length", numberRule(), "lineStyle", LINE_STYLE_RULE)),
            "axisLabel", objectRule(fields(
                    "show", booleanRule(),
                    "color", COLOR_RULE,
                    "fontSize", numberRule(),
                    "rotate", numberRule(),
                    "interval", numberRule(),
                    "margin", numberRule(),
                    "fontWeight", FONT_WEIGHT_RULE
            )),
            "splitLine", objectRule(fields("show", booleanRule(), "lineStyle", LINE_STYLE_RULE)),
            "splitArea", objectRule(fields("show", booleanRule(),
                    "areaStyle", objectRule(fields("color", arrayRule(COLOR_RULE, 8))))),
            "nameTextStyle", TEXT_STYLE_RULE
    ));

    private static final Rule RADAR_RULE = objectRule(fields(
            "indicator", arrayRule(objectRule(fields(
                    "name", stringRule(),
                    "max", numberRule(),
                    "min", numberRule()
            )), 50),
            "shape", enumRule("polygon", "circle"),
            "splitNumber", numberRule(),
            "axisName", objectRule(fields("color", COLOR_RULE, "fontSize", numberRule())),
            "splitLine", objectRule(fields("lineStyle", LINE_STYLE_RULE)),
            "splitArea", objectRule(fields("show", booleanRule(),
                    "areaStyle", objectRule(fields("color", arrayRule(COLOR_RULE, 8))))),
            "axisLine", objectRule(fields("show", booleanRule(), "lineStyle", LINE_STYLE_RULE))
    ));

    private static final Rule VISUAL_MAP_RULE = objectRule(fields(
            "min", numberRule(),
            "max", numberRule(),
            "calculable", booleanRule(),
            "orient", enumRule("horizontal", "vertical"),
            "left", POSITION_RULE,
            "right", POSITION_RULE,
            "top", POSITION_RULE,
            "bottom", POSITION_RULE,
            "itemWidth", numberRule(),
            "itemHeight", numberRule(),
            "seriesIndex", numberRule(),
            "inRange", objectRule(fields("color", arrayRule(COLOR_RULE, 16))),
            "textStyle", TEXT_STYLE_RULE
    ));

    private static final Rule PRIMITIVE_RULE = unionRule(stringRule(), numberRule(), booleanRule(), nullRule());

    private static Rule recordRule(Rule valueRule, int maxKeys) {
        return (value, path, ctx) -> {
            if (value == null || !value.isObject()) {
                return fail(ctx, path, "必须是纯对象");
            }
            if (value.size() > maxKeys) {
                return fail(ctx, path, "字段数量超过上限 " + maxKeys);
            }
            boolean ok = true;
            Iterator<Map.Entry<String, JsonNode>> iterator = value.fields();
            while (iterator.hasNext()) {
                Map.Entry<String, JsonNode> entry = iterator.next();
                String key = entry.getKey();
                if (!checkSafeString(ctx, key, path + "." + key)) {
                    ok = false;
                }
                if (!valueRule.validate(entry.getValue(), path + "." + key, ctx)) {
                    ok = false;
                }
            }
            return ok;
        };
    }

    private static final Rule DATASET_RULE = objectRule(fields(
            "dimensions", arrayRule(unionRule(stringRule(), numberRule()), 100),
            "source", arrayRule(unionRule(
                    arrayRule(PRIMITIVE_RULE, 200),
                    recordRule(PRIMITIVE_RULE, 100)
            ), 5000),
            "seriesLayoutBy", enumRule("column", "row")
    ));

    private static final Rule SERIES_RULE = objectRule(fields(
            "type", enumRule(ALLOWED_SERIES_TYPES.toArray(String[]::new)),
            "name", stringRule(),
            "data", arrayRule(dataItemRule(0), 5000),
            "itemStyle", ITEM_STYLE_RULE,
            "lineStyle", LINE_STYLE_RULE,
            "label", LABEL_RULE,
            "areaStyle", objectRule(fields("color", COLOR_RULE, "opacity", numberRule())),
            "smooth", booleanRule(),
            "stack", stringRule(),
            "symbol", stringRule(),
            "symbolSize", numberRule(),
            "barWidth", numberRule(),
            "barMaxWidth", numberRule(),
            "radius", unionRule(stringRule(), arrayRule(unionRule(stringRule(), numberRule()), 4)),
            "center", arrayRule(unionRule(stringRule(), numberRule()), 2),
            "roseType", enumRule("radius", "area"),
            "min", numberRule(),
            "max", numberRule(),
            "splitNumber", numberRule(),
            "startAngle", numberRule(),
            "endAngle", numberRule(),
            "clockwise", booleanRule(),
            "progress", objectRule(fields(
                    "show", booleanRule(),
                    "width", numberRule(),
                    "itemStyle", ITEM_STYLE_RULE
            )),
            "axisLine", objectRule(fields("show", booleanRule(), "lineStyle", GAUGE_LINE_STYLE_RULE)),
            "axisTick", objectRule(fields("show", booleanRule(), "length", numberRule(), "lineStyle", LINE_STYLE_RULE)),
            "axisLabel", objectRule(fields(
                    "show", booleanRule(),
                    "color", COLOR_RULE,
                    "fontSize", numberRule(),
                    "rotate", numberRule(),
                    "interval", numberRule(),
                    "fontWeight", FONT_WEIGHT_RULE
            )),
            "splitLine", objectRule(fields("show", booleanRule(), "lineStyle", LINE_STYLE_RULE)),
            "splitArea", objectRule(fields("show", booleanRule(),
                    "areaStyle", objectRule(fields("color", arrayRule(COLOR_RULE, 8))))),
            "pointer", objectRule(fields("show", booleanRule(), "width", numberRule())),
            "detail", objectRule(fields(
                    "show", booleanRule(),
                    "color", COLOR_RULE,
                    "fontSize", numberRule(),
                    "fontWeight", FONT_WEIGHT_RULE,
                    "formatter", stringRule(),
                    "offsetCenter", arrayRule(unionRule(stringRule(), numberRule()), 2)
            )),
            "sort", enumRule("ascending", "descending", "none"),
            "gap", numberRule(),
            "funnelAlign", enumRule("center", "left", "right"),
            "left", POSITION_RULE,
            "right", POSITION_RULE,
            "top", POSITION_RULE,
            "bottom", POSITION_RULE,
            "width", POSITION_RULE,
            "height", POSITION_RULE,
            "roam", booleanRule(),
            "breadcrumb", objectRule(fields("show", booleanRule())),
            "layout", enumRule("none", "circular", "force"),
            "categories", arrayRule(objectRule(fields("name", stringRule())), 100),
            "links", arrayRule(LINK_ITEM_RULE, 2000)
    ));

    /** 顶层 option 白名单（与前端 CHART_OPTION_RULE 一致）。 */
    public static final Rule CHART_OPTION_RULE = objectRule(
            fields(
                    "color", arrayRule(COLOR_RULE, 32),
                    "backgroundColor", COLOR_RULE,
                    "title", TITLE_RULE,
                    "tooltip", TOOLTIP_RULE,
                    "legend", LEGEND_RULE,
                    "grid", GRID_RULE,
                    "xAxis", unionRule(AXIS_RULE, arrayRule(AXIS_RULE, 4)),
                    "yAxis", unionRule(AXIS_RULE, arrayRule(AXIS_RULE, 4)),
                    "radar", RADAR_RULE,
                    "visualMap", VISUAL_MAP_RULE,
                    "dataset", DATASET_RULE,
                    "series", arrayRule(SERIES_RULE, 24)
            ),
            List.of("series", "dataset", "title", "tooltip", "legend", "grid",
                    "xAxis", "yAxis", "radar", "visualMap", "color", "backgroundColor")
    );
}
