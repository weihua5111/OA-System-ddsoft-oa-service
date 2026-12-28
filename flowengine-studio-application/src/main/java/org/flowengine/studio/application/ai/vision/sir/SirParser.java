package org.flowengine.studio.application.ai.vision.sir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.vision.VisionConstants;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-21：SIR 解析与截断/非法 JSON 检测。
 * 解析只接受 JSON 对象；不完整 JSON（括号不闭合/截断）标记 truncated=true，供分片重试或续写。
 */
public final class SirParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SirParser() {
    }

    public static final class ChunkParseResult {
        public final boolean ok;
        public final boolean truncated;
        public final boolean invalidJson;
        public final String message;
        public final String pageTitle;
        public final String pageArchetype;
        public final List<SirDocument.Tokens> tokensList = new ArrayList<>();
        public final List<SirDocument.Section> sections = new ArrayList<>();
        public final List<SirDocument.Unmapped> unmapped = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();

        ChunkParseResult(boolean ok, boolean truncated, boolean invalidJson, String message,
                         String pageTitle, String pageArchetype) {
            this.ok = ok;
            this.truncated = truncated;
            this.invalidJson = invalidJson;
            this.message = message;
            this.pageTitle = pageTitle;
            this.pageArchetype = pageArchetype;
        }
    }

    public static ChunkParseResult parse(String content, int chunkWidth, int chunkHeight, String chunkIdPrefix) {
        if (content == null || content.isBlank()) {
            return new ChunkParseResult(false, false, true, "VLM 返回空内容", null, null);
        }
        String json = extractJson(content);
        if (json == null || json.isBlank()) {
            boolean truncated = looksTruncated(content);
            return new ChunkParseResult(false, truncated, true,
                    truncated ? "模型输出疑似被截断（未闭合 JSON）" : "模型输出不是 JSON 对象", null, null);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            boolean truncated = looksTruncated(content);
            return new ChunkParseResult(false, truncated, true,
                    truncated ? "模型输出 JSON 被截断或不完整" : "模型输出 JSON 解析失败", null, null);
        }
        if (root == null || !root.isObject()) {
            return new ChunkParseResult(false, false, true, "模型输出根节点必须是 JSON 对象", null, null);
        }
        String title = text(root.path("page"), "title");
        String archetype = text(root.path("page"), "archetype");
        ChunkParseResult result = new ChunkParseResult(true, false, false, null, title, archetype);

        JsonNode tokensNode = root.path("tokens");
        if (tokensNode.isObject()) {
            result.tokensList.add(parseTokens(tokensNode));
        }
        JsonNode sectionsNode = root.path("sections");
        if (!sectionsNode.isArray() || sectionsNode.isEmpty()) {
            result.warnings.add("sections 为空或缺失");
            return new ChunkParseResult(false, looksTruncated(content), true,
                    "模型输出缺少非空 sections 数组", title, archetype);
        }
        int totalChildren = 0;
        int sectionIndex = 0;
        boolean[] capped = {false};
        for (JsonNode sectionNode : sectionsNode) {
            if (sectionIndex >= VisionConstants.MAX_SECTIONS) {
                result.warnings.add("sections 超过上限 " + VisionConstants.MAX_SECTIONS + "，多余分块已忽略");
                break;
            }
            if (sectionNode == null || !sectionNode.isObject()) {
                continue;
            }
            sectionIndex++;
            int[] remaining = {VisionConstants.MAX_SIR_CHILDREN - totalChildren};
            SirDocument.Section section = parseSection(sectionNode, chunkIdPrefix, sectionIndex,
                    chunkWidth, chunkHeight, remaining, capped);
            if (section.getChildren() != null) {
                totalChildren += SirDocument.countDescendants(section.getChildren());
            }
            result.sections.add(section);
        }
        if (capped[0]) {
            result.warnings.add("children 超过上限 " + VisionConstants.MAX_SIR_CHILDREN + "（含嵌套），多余项已忽略");
        }
        JsonNode unmappedNode = root.path("unmapped");
        if (unmappedNode.isArray()) {
            for (JsonNode item : unmappedNode) {
                if (!item.isObject()) {
                    continue;
                }
                result.unmapped.add(new SirDocument.Unmapped()
                        .setElementId(text(item, "elementId"))
                        .setReason(text(item, "reason"))
                        .setSuggestion(text(item, "suggestion")));
            }
        }
        if (result.sections.isEmpty()) {
            return new ChunkParseResult(false, looksTruncated(content), true,
                    "模型输出没有可用 section", title, archetype);
        }
        return result;
    }

    private static SirDocument.Section parseSection(JsonNode node, String prefix, int index,
                                                    int chunkWidth, int chunkHeight,
                                                    int[] remaining, boolean[] capped) {
        String id = firstNonBlank(text(node, "id"), "s" + index);
        String sectionId = prefix + "-" + id;
        SirDocument.Section section = new SirDocument.Section()
                .setId(sectionId)
                .setRole(firstNonBlank(text(node, "role"), "content"))
                .setLayout(parseLayout(node.path("layout")))
                .setBbox(parseBbox(node.path("bbox")))
                .setConfidence(parseConfidence(node.path("confidence")))
                .setChunkId(prefix)
                .setChildren(new ArrayList<>());
        JsonNode children = node.path("children");
        if (children.isArray()) {
            section.setChildren(parseChildren(children, sectionId, chunkWidth, chunkHeight,
                    remaining, capped, new int[]{0}, 0));
        }
        return section;
    }

    private static final int MAX_NESTING_DEPTH = 8;

    /**
     * 20261227-chenweihua：保留 VLM 返回的嵌套 children 层级（容器节点携带自己的 children），
     * 不再一律展平；由 SIR→Catalog 映射按层级重建 UI Document 的区块/容器结构。
     */
    private static List<SirDocument.Child> parseChildren(JsonNode array, String sectionId,
                                                         int chunkWidth, int chunkHeight,
                                                         int[] remaining, boolean[] capped,
                                                         int[] counter, int depth) {
        List<SirDocument.Child> out = new ArrayList<>();
        if (array == null || !array.isArray() || depth > MAX_NESTING_DEPTH) {
            return out;
        }
        for (JsonNode childNode : array) {
            if (childNode == null || !childNode.isObject()) {
                continue;
            }
            if (remaining[0] <= 0) {
                capped[0] = true;
                break;
            }
            remaining[0]--;
            counter[0]++;
            SirDocument.Child child = parseChild(childNode, sectionId + "c" + counter[0], chunkWidth, chunkHeight);
            if (child != null) {
                JsonNode nested = childNode.path("children");
                if (nested.isArray() && !nested.isEmpty() && depth < MAX_NESTING_DEPTH) {
                    List<SirDocument.Child> nestedChildren = parseChildren(nested, sectionId, chunkWidth, chunkHeight,
                            remaining, capped, counter, depth + 1);
                    if (!nestedChildren.isEmpty()) {
                        child.setChildren(nestedChildren);
                    }
                }
                out.add(child);
            }
        }
        return out;
    }

    private static SirDocument.Child parseChild(JsonNode node, String fallbackId, int chunkWidth, int chunkHeight) {
        String catalogType = firstNonBlank(text(node, "catalogType"), text(node, "type"), text(node, "component"));
        String textValue = firstNonBlank(text(node, "text"), text(node.path("props"), "text"),
                text(node.path("props"), "label"), text(node.path("props"), "placeholder"));
        Map<String, Object> props = toMap(node.path("props"));
        if (!props.isEmpty()) {
            for (String key : List.of("title", "placeholder", "label", "value")) {
                if (!props.containsKey(key)) {
                    String v = text(node, key);
                    if (v != null) {
                        props.put(key, v);
                    }
                }
            }
        }
        SirDocument.Child child = new SirDocument.Child()
                .setId(firstNonBlank(text(node, "id"), fallbackId))
                .setCatalogType(catalogType)
                .setText(textValue)
                .setProps(props)
                .setConfidence(parseConfidence(node.path("confidence")))
                .setBbox(parseBbox(node.path("bbox")))
                .setChart(parseChart(node.path("chart")))
                .setIcon(text(node, "icon"))
                .setInteractive(node.path("interactive").isBoolean() ? node.path("interactive").asBoolean() : null)
                .setStyle(toMap(node.path("style")))
                .setTextSource(textValue == null ? null : "vlm");
        if (child.getCatalogType() == null || child.getCatalogType().isBlank()) {
            // 未给组件类型的子项：有文本按 text，可交互按 button，其余忽略
            if (textValue != null) {
                child.setCatalogType("text");
            } else if (child.getChart() != null) {
                child.setCatalogType("chart");
            } else if (Boolean.TRUE.equals(child.getInteractive())) {
                child.setCatalogType("button");
            } else {
                return null;
            }
        }
        if (child.getBbox() == null) {
            // 无 bbox 时给保守默认框（映射阶段按 section/顺序排布）
            child.setBbox(new double[]{16, 16, 160, 28});
        }
        if (chunkWidth > 0 && chunkHeight > 0) {
            clampBbox(child.getBbox(), chunkWidth, chunkHeight);
        }
        return child;
    }

    private static void clampBbox(double[] bbox, int width, int height) {
        if (bbox == null || bbox.length < 4) {
            return;
        }
        bbox[0] = clamp(bbox[0], 0, Math.max(0, width - 1));
        bbox[1] = clamp(bbox[1], 0, Math.max(0, height - 1));
        bbox[2] = clamp(bbox[2], 1, Math.max(1, width - bbox[0]));
        bbox[3] = clamp(bbox[3], 1, Math.max(1, height - bbox[1]));
    }

    private static double clamp(double v, double min, double max) {
        if (Double.isNaN(v)) {
            return min;
        }
        return Math.max(min, Math.min(max, v));
    }

    private static SirDocument.Layout parseLayout(JsonNode node) {
        if (node == null || !node.isObject()) {
            return new SirDocument.Layout().setType("column");
        }
        return new SirDocument.Layout()
                .setType(firstNonBlank(text(node, "type"), "column"))
                .setAlign(text(node, "align"))
                .setJustify(text(node, "justify"))
                .setGap(node.path("gap").isNumber() ? node.path("gap").asInt() : null)
                .setColumns(node.path("columns").isNumber() ? node.path("columns").asInt() : null)
                .setDirection(text(node, "direction"));
    }

    private static SirDocument.Chart parseChart(JsonNode node) {
        if (node == null || !node.isObject() || node.isEmpty()) {
            return null;
        }
        SirDocument.Chart chart = new SirDocument.Chart()
                .setType(firstNonBlank(text(node, "type"), text(node, "chartType")))
                .setTitle(text(node, "title"));
        chart.setSeries(toStringList(node.path("series")));
        chart.setCategories(firstNonBlankList(toStringList(node.path("categories")), toStringList(node.path("xAxis"))));
        return chart;
    }

    private static SirDocument.Tokens parseTokens(JsonNode node) {
        SirDocument.Tokens tokens = new SirDocument.Tokens();
        tokens.setColors(toStringList(node.path("colors")));
        String fontFamily = text(node, "fontFamily");
        if (fontFamily != null) {
            tokens.setFontFamily(fontFamily);
        }
        List<Integer> sizes = new ArrayList<>();
        JsonNode sizesNode = node.path("fontSizes");
        if (sizesNode.isArray()) {
            for (JsonNode item : sizesNode) {
                if (item.isNumber()) {
                    sizes.add(item.asInt());
                }
            }
        }
        tokens.setFontSizes(sizes);
        if (node.path("radius").isNumber()) {
            tokens.setRadius(node.path("radius").asInt());
        }
        return tokens;
    }

    private static double[] parseBbox(JsonNode node) {
        if (node == null || !node.isArray() || node.size() < 4) {
            return null;
        }
        double[] out = new double[4];
        for (int i = 0; i < 4; i++) {
            JsonNode v = node.get(i);
            if (!v.isNumber()) {
                return null;
            }
            out[i] = v.asDouble();
        }
        return out;
    }

    private static Double parseConfidence(JsonNode node) {
        return node != null && node.isNumber() ? node.asDouble() : null;
    }

    private static Map<String, Object> toMap(JsonNode node) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (node == null || !node.isObject()) {
            return out;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            out.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
        }
        return out;
    }

    private static List<String> toStringList(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return out;
        }
        for (JsonNode item : node) {
            if (item.isTextual()) {
                out.add(item.asText());
            } else if (item.isObject()) {
                String name = firstNonBlank(text(item, "name"), text(item, "label"), text(item, "value"));
                if (name != null) {
                    out.add(name);
                }
            } else if (!item.isNull()) {
                out.add(item.asText());
            }
        }
        return out;
    }

    private static List<String> firstNonBlankList(List<String> a, List<String> b) {
        return a != null && !a.isEmpty() ? a : (b == null ? new ArrayList<>() : b);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.isObject()) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isValueNode()) {
            return null;
        }
        String text = value.asText(null);
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    /** 20261227-chenweihua：VLM 文本补漏（第二遍核对）返回的闭集文本项。 */
    public record AuditText(String text, double[] bbox) {
    }

    public static final class TextAuditResult {
        public final boolean ok;
        public final String message;
        public final List<AuditText> items = new ArrayList<>();

        TextAuditResult(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    /**
     * 解析文本补漏 JSON：{"texts":[{"text":"...","bbox":[x,y,w,h]}]}（兼容裸数组 / items 字段）。
     * 解析失败返回 ok=false（调用方只记录告警，不阻断主链路）。
     */
    public static TextAuditResult parseTextAudit(String content) {
        if (content == null || content.isBlank()) {
            return new TextAuditResult(false, "文本补漏返回空内容");
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("(?is)^```(?:json)?\\s*", "")
                    .replaceFirst("(?is)\\s*```$", "");
        }
        int obj = trimmed.indexOf('{');
        int arr = trimmed.indexOf('[');
        String json;
        if (obj >= 0 && (arr < 0 || obj < arr)) {
            json = extractJson(trimmed);
        } else if (arr >= 0) {
            int last = trimmed.lastIndexOf(']');
            json = last > arr ? trimmed.substring(arr, last + 1) : trimmed.substring(arr);
        } else {
            json = null;
        }
        if (json == null || json.isBlank()) {
            return new TextAuditResult(false, "文本补漏输出不是 JSON");
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            return new TextAuditResult(false, "文本补漏 JSON 解析失败");
        }
        JsonNode array = null;
        if (root != null && root.isArray()) {
            array = root;
        } else if (root != null && root.isObject()) {
            for (String field : List.of("texts", "items", "list", "data")) {
                JsonNode candidate = root.get(field);
                if (candidate != null && candidate.isArray()) {
                    array = candidate;
                    break;
                }
            }
        }
        if (array == null) {
            return new TextAuditResult(false, "文本补漏缺少 texts 数组");
        }
        TextAuditResult result = new TextAuditResult(true, null);
        for (JsonNode item : array) {
            if (result.items.size() >= 240) {
                break;
            }
            if (item == null || item.isNull()) {
                continue;
            }
            String textValue;
            double[] bbox = null;
            if (item.isTextual()) {
                textValue = item.asText();
            } else if (item.isObject()) {
                textValue = firstNonBlank(text(item, "text"), text(item, "title"), text(item, "label"),
                        text(item, "value"), text(item, "content"));
                bbox = parseBbox(item.path("bbox"));
                if (bbox == null && item.path("rect").isArray()) {
                    bbox = parseBbox(item.path("rect"));
                }
            } else {
                continue;
            }
            if (textValue == null || textValue.isBlank()) {
                continue;
            }
            result.items.add(new AuditText(textValue.trim(), bbox));
        }
        if (result.items.isEmpty()) {
            return new TextAuditResult(false, "文本补漏 texts 为空");
        }
        return result;
    }

    public static String extractJson(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("(?is)^```(?:json)?\\s*", "")
                    .replaceFirst("(?is)\\s*```$", "");
        }
        int first = trimmed.indexOf('{');
        if (first < 0) {
            return null;
        }
        int last = trimmed.lastIndexOf('}');
        if (last > first) {
            return trimmed.substring(first, last + 1);
        }
        return trimmed.substring(first);
    }

    /** 括号/引号平衡检测 + 尾部特征判断是否被截断。 */
    public static boolean looksTruncated(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String trimmed = raw.trim();
        int brace = 0;
        int bracket = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (inString) {
                if (escape) {
                    escape = false;
                } else if (c == '\\') {
                    escape = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            switch (c) {
                case '"' -> inString = true;
                case '{' -> brace++;
                case '}' -> brace--;
                case '[' -> bracket++;
                case ']' -> bracket--;
                default -> {
                }
            }
        }
        if (inString || brace > 0 || bracket > 0) {
            return true;
        }
        char last = trimmed.charAt(trimmed.length() - 1);
        return last == ',' || last == ':' || last == '"' || last == '[' || last == '{';
    }
}
