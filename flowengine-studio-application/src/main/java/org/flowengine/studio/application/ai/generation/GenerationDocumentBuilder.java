package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 把归一化后的 AI 节点编译为 v1 兼容页面内容 {@code {nodes:[...]}}（可被
 * {@code UiDocumentMapper.compile} 升级为 UI Document v2）。
 * <p>
 * 画布节点字段与既有草稿预览（StudioAiDraftApplicationService.toCanvasUpsert）同口径：
 * 补齐布局默认字段，style 按 ComponentStyle 白名单归一（丢弃契约外键，避免模型夹带字段
 * 触发 UI Document Schema 校验失败）；不修改任何既有类。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public final class GenerationDocumentBuilder {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GenerationDocumentBuilder() {
    }

    public static ObjectNode buildV1Document(List<AiGeneratedNode> nodes) {
        return buildV1Document(nodes, null);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-12：编译携带数据/事件扩展的 v1 页面文档：
     * 节点额外写入 {@code props.validation} / {@code condition} / {@code repeat} / {@code events}，
     * 文档根写入已校验的 {@code dataSources} / {@code variables} / {@code events}（非空时）。
     */
    public static ObjectNode buildV1Document(List<AiGeneratedNode> nodes, GeneratedPageData data) {
        ObjectNode root = MAPPER.createObjectNode();
        ArrayNode array = root.putArray("nodes");
        int index = 0;
        for (AiGeneratedNode node : nodes == null ? List.<AiGeneratedNode>of() : nodes) {
            ObjectNode canvas = toCanvasNode(node, ++index);
            if (data != null && node != null && data.nodeExtras() != null) {
                GeneratedPageData.NodeExtras extras = data.nodeExtras().get(node.id());
                if (extras != null) {
                    GeneratedPageData.applyNodeExtras(canvas, extras);
                }
            }
            array.add(canvas);
        }
        if (data != null) {
            if (data.dataSources() != null && !data.dataSources().isEmpty()) {
                root.set("dataSources", MAPPER.valueToTree(data.dataSources()));
            }
            if (data.variables() != null && !data.variables().isEmpty()) {
                root.set("variables", MAPPER.valueToTree(data.variables()));
            }
            if (data.events() != null && !data.events().isEmpty()) {
                root.set("events", MAPPER.valueToTree(data.events()));
            }
        }
        return root;
    }

    public static ObjectNode toCanvasNode(AiGeneratedNode node, int zIndex) {
        ObjectNode out = MAPPER.createObjectNode();
        out.put("id", node.id());
        out.put("type", node.type());
        out.put("left", node.left());
        out.put("top", node.top());
        out.put("width", node.width());
        out.put("height", node.height());
        out.put("rotate", node.rotate());
        out.put("name", node.name());
        out.put("zIndex", zIndex);
        out.put("locked", false);
        out.put("hidden", false);
        out.putNull("groupId");
        if (node.parentId() == null || node.parentId().isBlank()) {
            out.putNull("parentId");
        } else {
            out.put("parentId", node.parentId());
        }
        out.set("style", MAPPER.valueToTree(normalizeStyle(node.style())));
        Map<String, Object> props = node.props() == null ? Map.of() : node.props();
        out.put("radius", props.get("radius") instanceof Number n && Double.isFinite(n.doubleValue())
                ? n.doubleValue() : 0d);
        out.put("opacity", props.get("opacity") instanceof Number n && Double.isFinite(n.doubleValue())
                ? n.doubleValue() : 1d);
        out.set("props", MAPPER.valueToTree(props));
        return out;
    }

    /** ComponentStyle 白名单归一（与 UI Document v2 Schema 的 componentStyle 对齐）。 */
    static Map<String, Object> normalizeStyle(Map<String, Object> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            switch (key) {
                case "fill" -> {
                    Map<String, Object> paint = normalizePaint(value);
                    if (paint != null) {
                        out.put("fill", paint);
                    }
                }
                case "stroke" -> {
                    Map<String, Object> stroke = normalizeStroke(value);
                    if (stroke != null) {
                        out.put("stroke", stroke);
                    }
                }
                case "textPaint" -> {
                    if (value instanceof String color && !color.isBlank()) {
                        out.putIfAbsent("color", color.trim());
                    } else if (value instanceof Map<?, ?> map && isGradientType(map.get("type"))) {
                        Map<String, Object> paint = normalizePaint(value);
                        if (paint != null) {
                            out.put("textPaint", paint);
                        }
                    }
                }
                case "color", "fontFamily", "blendMode" -> {
                    if (value instanceof String text && !text.isBlank()) {
                        out.put(key, text.trim());
                    }
                }
                case "fontStyle" -> {
                    if (value instanceof String text && List.of("normal", "italic").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "textAlign" -> {
                    if (value instanceof String text && List.of("left", "center", "right", "justify").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "vAlign" -> {
                    if (value instanceof String text && List.of("top", "middle", "bottom").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "textDecoration" -> {
                    if (value instanceof String text && List.of("none", "underline", "line-through").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "textCase" -> {
                    if (value instanceof String text && List.of("none", "upper", "lower", "title").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "textOverflow" -> {
                    if (value instanceof String text
                            && List.of("clip", "ellipsis", "middle", "wrap", "cut", "visible").contains(text.trim())) {
                        out.put(key, text.trim());
                    }
                }
                case "fontSize", "fontWeight", "lineHeight", "letterSpacing", "paragraphSpacing", "backdropBlur" -> {
                    if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
                        double v = number.doubleValue();
                        if (!List.of("fontSize", "lineHeight", "letterSpacing", "paragraphSpacing", "backdropBlur")
                                .contains(key) || v >= 0) {
                            out.put(key, number);
                        }
                    }
                }
                case "clip" -> {
                    if (value instanceof Boolean flag) {
                        out.put(key, flag);
                    }
                }
                case "shadow", "innerShadow" -> {
                    List<Map<String, Object>> shadows = normalizeShadows(value);
                    if (!shadows.isEmpty()) {
                        out.put(key, shadows);
                    }
                }
                default -> {
                    // 契约外样式键丢弃
                }
            }
        }
        return out;
    }

    private static boolean isGradientType(Object raw) {
        if (!(raw instanceof String text)) {
            return false;
        }
        String type = text.trim().toLowerCase(Locale.ROOT);
        return "linear".equals(type) || "radial".equals(type);
    }

    private static Map<String, Object> normalizePaint(Object value) {
        if (value instanceof String text) {
            String color = text.trim();
            if (color.isEmpty() || "transparent".equalsIgnoreCase(color)) {
                return null;
            }
            if ("none".equalsIgnoreCase(color)) {
                return Map.of("type", "none");
            }
            return solidPaint(color, 1d);
        }
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        Object rawType = map.get("type");
        String type = rawType instanceof String s ? s.trim().toLowerCase(Locale.ROOT) : "";
        if (type.isEmpty()) {
            if (map.get("color") instanceof String color && !color.isBlank()) {
                return solidPaint(color.trim(), readOpacity(map.get("opacity")));
            }
            return null;
        }
        switch (type) {
            case "none" -> {
                return Map.of("type", "none");
            }
            case "solid" -> {
                if (!(map.get("color") instanceof String color) || color.isBlank()) {
                    return null;
                }
                return solidPaint(color.trim(), readOpacity(map.get("opacity")));
            }
            case "linear", "radial" -> {
                List<Map<String, Object>> stops = normalizeStops(map.get("stops"));
                if (stops.isEmpty()) {
                    return null;
                }
                Map<String, Object> paint = new LinkedHashMap<>();
                paint.put("type", type);
                if ("linear".equals(type)) {
                    paint.put("angle", map.get("angle") instanceof Number n && Double.isFinite(n.doubleValue())
                            ? n.doubleValue() : 0d);
                } else if (map.get("center") instanceof Map<?, ?> center
                        && center.get("x") instanceof Number x && center.get("y") instanceof Number y) {
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("x", x.doubleValue());
                    point.put("y", y.doubleValue());
                    paint.put("center", point);
                }
                paint.put("stops", stops);
                return paint;
            }
            case "image" -> {
                if (!(map.get("url") instanceof String url) || url.isBlank()
                        || url.trim().toLowerCase(Locale.ROOT).startsWith("javascript:")) {
                    return null;
                }
                Map<String, Object> paint = new LinkedHashMap<>();
                paint.put("type", "image");
                paint.put("url", url.trim());
                // 图像 paint 在 UI Document v2 Schema 中 fit 为必填枚举，缺失按 cover 兜底
                String fit = map.get("fit") instanceof String f ? f.trim().toLowerCase(Locale.ROOT) : "";
                paint.put("fit", List.of("fill", "contain", "cover", "tile", "none").contains(fit) ? fit : "cover");
                if (map.get("repeat") instanceof String repeat
                        && List.of("repeat", "repeat-x", "repeat-y").contains(repeat.trim())) {
                    paint.put("repeat", repeat.trim());
                }
                if (map.get("opacity") instanceof Number opacity && Double.isFinite(opacity.doubleValue())) {
                    paint.put("opacity", clamp01(opacity.doubleValue()));
                }
                return paint;
            }
            default -> {
                return null;
            }
        }
    }

    private static Map<String, Object> solidPaint(String color, double opacity) {
        Map<String, Object> paint = new LinkedHashMap<>();
        paint.put("type", "solid");
        paint.put("color", color);
        paint.put("opacity", opacity);
        return paint;
    }

    private static double readOpacity(Object raw) {
        return raw instanceof Number n && Double.isFinite(n.doubleValue()) ? clamp01(n.doubleValue()) : 1d;
    }

    private static double clamp01(double value) {
        return Math.max(0d, Math.min(1d, value));
    }

    private static List<Map<String, Object>> normalizeStops(Object raw) {
        List<Map<String, Object>> stops = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return stops;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            if (!(map.get("color") instanceof String color) || color.isBlank()) {
                continue;
            }
            Map<String, Object> stop = new LinkedHashMap<>();
            stop.put("pos", map.get("pos") instanceof Number n && Double.isFinite(n.doubleValue())
                    ? clamp01(n.doubleValue()) : 0d);
            stop.put("color", color.trim());
            if (map.get("opacity") instanceof Number o && Double.isFinite(o.doubleValue())) {
                stop.put("opacity", clamp01(o.doubleValue()));
            }
            stops.add(stop);
        }
        return stops;
    }

    private static Map<String, Object> normalizeStroke(Object value) {
        if (value instanceof String text && !text.isBlank()) {
            Map<String, Object> stroke = new LinkedHashMap<>();
            stroke.put("color", text.trim());
            stroke.put("width", 1d);
            return stroke;
        }
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        if (!(map.get("color") instanceof String color) || color.isBlank()) {
            return null;
        }
        Map<String, Object> stroke = new LinkedHashMap<>();
        stroke.put("color", color.trim());
        stroke.put("width", map.get("width") instanceof Number n && Double.isFinite(n.doubleValue())
                && n.doubleValue() >= 0 ? n.doubleValue() : 1d);
        if (map.get("align") instanceof String align
                && List.of("center", "inside", "outside").contains(align.trim())) {
            stroke.put("align", align.trim());
        }
        if (map.get("lineJoin") instanceof String join
                && List.of("miter", "round", "bevel").contains(join.trim())) {
            stroke.put("lineJoin", join.trim());
        }
        return stroke;
    }

    private static List<Map<String, Object>> normalizeShadows(Object raw) {
        List<Map<String, Object>> shadows = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return shadows;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            if (!(map.get("color") instanceof String color) || color.isBlank()) {
                continue;
            }
            Map<String, Object> shadow = new LinkedHashMap<>();
            shadow.put("x", finiteOr(map.get("x"), 0d));
            shadow.put("y", finiteOr(map.get("y"), 0d));
            shadow.put("blur", Math.max(0d, finiteOr(map.get("blur"), 0d)));
            shadow.put("spread", finiteOr(map.get("spread"), 0d));
            shadow.put("color", color.trim());
            shadows.add(shadow);
        }
        return shadows;
    }

    private static double finiteOr(Object raw, double fallback) {
        return raw instanceof Number n && Double.isFinite(n.doubleValue()) ? n.doubleValue() : fallback;
    }
}
