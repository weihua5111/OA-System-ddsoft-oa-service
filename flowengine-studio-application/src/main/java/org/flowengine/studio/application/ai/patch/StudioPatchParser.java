package org.flowengine.studio.application.ai.patch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.flowengine.studio.application.ai.validation.OutputSafetyRules;
import org.flowengine.studio.application.ai.validation.StudioAiValidationLimits;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 多轮元素级编辑模型输出解析（STUDIO-AI-10）：
 * <ul>
 *   <li>只接受 {@code {"ops":[...]}}（可选 {@code baseRevision}）；</li>
 *   <li>整页重写结构（根含 {@code nodes}/{@code pages}/{@code components}）显式拒绝 →
 *       {@code PATCH_REWRITE_REJECTED}；</li>
 *   <li>op 白名单 add/update/remove/move/props/style/layout，按 op 校验字段白名单、必填项与几何；</li>
 *   <li>递归安全扫描（脚本注入 / 事件属性 / 危险 URL）→ {@code UNSAFE_CONTENT}；</li>
 *   <li>声明 baseRevision 与期望不一致 → {@code REVISION_CONFLICT}。</li>
 * </ul>
 * 所有失败归一为 {@link GenerationValidationIssue}，供编排器进入修复轮（≤2 轮）。
 * 20261227-chenweihua STUDIO-AI-10
 */
public final class StudioPatchParser {

    public static final int MAX_OPS = 60;
    public static final int MAX_ID_LENGTH = 64;
    public static final int MAX_TYPE_LENGTH = 64;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> OP_TYPES = Set.of(
            "add", "update", "remove", "move", "props", "style", "layout");
    private static final Set<String> FORBIDDEN_ROOT_FIELDS = Set.of("nodes", "pages", "components");
    private static final Set<String> ROOT_FIELDS = Set.of("ops", "baseRevision");
    private static final Pattern EVENT_HANDLER_KEY = Pattern.compile("(?i)^on[a-z]+$");

    private static final Map<String, Set<String>> ALLOWED_KEYS = Map.of(
            "add", Set.of("op", "id", "type", "parentId", "name", "left", "top", "width", "height",
                    "rotate", "style", "props"),
            "update", Set.of("op", "id", "type", "parentId", "name", "left", "top", "width", "height", "rotate"),
            "remove", Set.of("op", "id"),
            "move", Set.of("op", "id", "left", "top", "parentId"),
            "props", Set.of("op", "id", "props"),
            "style", Set.of("op", "id", "style"),
            "layout", Set.of("op", "id", "left", "top", "width", "height", "rotate")
    );

    private StudioPatchParser() {
    }

    public record ParseResult(List<PatchOperation> ops, List<GenerationValidationIssue> issues) {
        public ParseResult {
            ops = ops == null ? List.of() : List.copyOf(ops);
            issues = issues == null ? List.of() : List.copyOf(issues);
        }

        public boolean ok() {
            return issues.isEmpty() && !ops.isEmpty();
        }
    }

    public static ParseResult parse(String rawText) {
        return parse(rawText, null);
    }

    /**
     * @param rawText              模型原始输出
     * @param expectedBaseRevision 请求携带的页面 baseRevision（可空；非空时校验模型声明的 baseRevision）
     */
    public static ParseResult parse(String rawText, Integer expectedBaseRevision) {
        if (rawText == null || rawText.isBlank()) {
            return fail(issue("$", "EMPTY_OUTPUT", "模型未返回内容"));
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(extractJson(rawText));
        } catch (Exception e) {
            return fail(issue("$", "INVALID_JSON", "模型输出不是合法 JSON",
                    "只输出 {\"ops\":[...]}，不要 markdown 围栏或解释文本"));
        }
        if (root == null || !root.isObject()) {
            return fail(issue("$", "INVALID_JSON", "模型输出必须是 JSON 对象"));
        }
        // 1) 整页重写显式拒绝（不静默降级）
        for (String forbidden : FORBIDDEN_ROOT_FIELDS) {
            if (root.has(forbidden)) {
                return fail(issue("$." + forbidden, "PATCH_REWRITE_REJECTED",
                        "多轮编辑禁止整页重写（检测到 " + forbidden + "），只允许按元素 id 的 ops",
                        "输出 {\"ops\":[{\"op\":\"style\",\"id\":\"节点id\",...}]}，不要输出 nodes/pages/components"));
            }
        }
        List<GenerationValidationIssue> issues = new ArrayList<>();
        Iterator<String> fieldNames = root.fieldNames();
        while (fieldNames.hasNext()) {
            String field = fieldNames.next();
            if (!ROOT_FIELDS.contains(field)) {
                issues.add(issue("$." + field, "PATCH_INVALID", "未知顶层字段: " + field,
                        "只允许 ops 与可选 baseRevision"));
            }
        }
        JsonNode declaredRevision = root.get("baseRevision");
        if (declaredRevision != null && !declaredRevision.isNull()) {
            if (!declaredRevision.isIntegralNumber()) {
                issues.add(issue("$.baseRevision", "PATCH_INVALID", "baseRevision 必须为整数"));
            } else if (expectedBaseRevision != null && declaredRevision.asInt() != expectedBaseRevision) {
                issues.add(issue("$.baseRevision", "REVISION_CONFLICT",
                        "模型声明 baseRevision=" + declaredRevision.asInt()
                                + " 与请求 baseRevision=" + expectedBaseRevision + " 不一致"));
            }
        }
        JsonNode opsNode = root.get("ops");
        if (opsNode == null || !opsNode.isArray()) {
            issues.add(issue("$.ops", "PATCH_INVALID", "ops 必须是非空数组",
                    "输出 {\"ops\":[{\"op\":\"...\",\"id\":\"...\"}]}"));
            return new ParseResult(List.of(), issues);
        }
        if (opsNode.isEmpty()) {
            issues.add(issue("$.ops", "PATCH_INVALID", "ops 不能为空数组"));
            return new ParseResult(List.of(), issues);
        }
        if (opsNode.size() > MAX_OPS) {
            issues.add(issue("$.ops", "PATCH_INVALID", "ops 数量超过上限 " + MAX_OPS));
            return new ParseResult(List.of(), issues);
        }
        List<PatchOperation> ops = new ArrayList<>(opsNode.size());
        for (int i = 0; i < opsNode.size(); i++) {
            String prefix = "ops[" + i + "]";
            JsonNode item = opsNode.get(i);
            if (item == null || !item.isObject()) {
                issues.add(issue(prefix, "PATCH_INVALID", "每个 op 必须是 JSON 对象"));
                continue;
            }
            PatchOperation parsed = parseOp(item, prefix, issues);
            if (parsed != null) {
                ops.add(parsed);
            }
        }
        if (!issues.isEmpty()) {
            return new ParseResult(List.of(), issues);
        }
        return new ParseResult(ops, List.of());
    }

    private static PatchOperation parseOp(JsonNode item, String prefix, List<GenerationValidationIssue> issues) {
        int before = issues.size();
        String op = text(item, "op");
        if (op == null || op.isBlank()) {
            issues.add(issue(prefix + ".op", "PATCH_OP_UNSUPPORTED", "缺少 op 类型"));
            return null;
        }
        op = op.trim().toLowerCase(Locale.ROOT);
        if (!OP_TYPES.contains(op)) {
            issues.add(issue(prefix + ".op", "PATCH_OP_UNSUPPORTED",
                    "不支持的 op 类型: " + op,
                    "允许的 op: add/update/remove/move/props/style/layout"));
            return null;
        }
        String id = text(item, "id");
        if (id == null || id.isBlank()) {
            issues.add(issue(prefix + ".id", "PATCH_INVALID", "op 缺少 id"));
        } else if (id.trim().length() > MAX_ID_LENGTH) {
            issues.add(issue(prefix + ".id", "PATCH_INVALID", "id 长度超过上限 " + MAX_ID_LENGTH));
        }
        // 字段白名单
        Set<String> allowed = ALLOWED_KEYS.get(op);
        Iterator<String> names = item.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            if (!allowed.contains(name)) {
                issues.add(issue(prefix + "." + name, "PATCH_INVALID",
                        "op=" + op + " 不允许字段: " + name));
            }
        }
        // 递归安全扫描（脚本/事件属性/危险 URL）
        String unsafe = unsafeReason(item, prefix);
        if (unsafe != null) {
            issues.add(issue(prefix, "UNSAFE_CONTENT", "补丁内容包含不安全片段: " + unsafe,
                    "禁止输出 HTML、脚本、事件属性、javascript: 或白名单外 URL"));
        }
        String type = null;
        if (item.has("type")) {
            type = text(item, "type");
            if (type == null || type.isBlank()) {
                issues.add(issue(prefix + ".type", "PATCH_INVALID", "type 必须是非空字符串"));
            } else {
                type = type.trim();
                if (type.length() > MAX_TYPE_LENGTH) {
                    issues.add(issue(prefix + ".type", "PATCH_INVALID", "type 过长"));
                }
            }
        }
        String parentId = null;
        if (item.has("parentId") && !item.get("parentId").isNull()) {
            if (!item.get("parentId").isTextual()) {
                issues.add(issue(prefix + ".parentId", "PATCH_INVALID", "parentId 必须为字符串或 null"));
            } else {
                String rawParent = item.get("parentId").asText().trim();
                if (rawParent.length() > MAX_ID_LENGTH) {
                    issues.add(issue(prefix + ".parentId", "PATCH_INVALID", "parentId 过长"));
                }
                parentId = rawParent.isEmpty() ? null : rawParent;
            }
        }
        String name = null;
        if (item.has("name") && !item.get("name").isNull()) {
            name = text(item, "name");
            if (name == null) {
                issues.add(issue(prefix + ".name", "PATCH_INVALID", "name 必须为字符串"));
            } else if (name.length() > StudioAiValidationLimits.DEFAULT_MAX_NAME_LENGTH) {
                issues.add(issue(prefix + ".name", "PATCH_INVALID",
                        "name 长度超过上限 " + StudioAiValidationLimits.DEFAULT_MAX_NAME_LENGTH));
            }
        }
        Double left = readNumber(item, "left", prefix, issues);
        Double top = readNumber(item, "top", prefix, issues);
        Double width = readNumber(item, "width", prefix, issues);
        Double height = readNumber(item, "height", prefix, issues);
        Double rotate = readNumber(item, "rotate", prefix, issues);
        if (width != null && width <= 0) {
            issues.add(issue(prefix + ".width", "PATCH_INVALID", "width 必须大于 0"));
        }
        if (height != null && height <= 0) {
            issues.add(issue(prefix + ".height", "PATCH_INVALID", "height 必须大于 0"));
        }
        Map<String, Object> props = readObject(item, "props", prefix, issues);
        Map<String, Object> style = readObject(item, "style", prefix, issues);
        boolean hasProps = item.has("props") && !item.get("props").isNull();
        boolean hasStyle = item.has("style") && !item.get("style").isNull();

        switch (op) {
            case "add" -> {
                if (type == null || type.isBlank()) {
                    issues.add(issue(prefix + ".type", "PATCH_INVALID", "add 必须指定 type"));
                }
                if (width == null || height == null) {
                    issues.add(issue(prefix + ".width", "PATCH_INVALID", "add 必须指定正数 width/height"));
                }
            }
            case "update" -> {
                if (!item.has("type") && !item.has("parentId") && !item.has("name")
                        && left == null && top == null && width == null && height == null && rotate == null) {
                    issues.add(issue(prefix, "PATCH_INVALID",
                            "update 必须至少指定 type/parentId/name/left/top/width/height/rotate 之一"));
                }
            }
            case "move" -> {
                if (left == null && top == null && !item.has("parentId")) {
                    issues.add(issue(prefix, "PATCH_INVALID", "move 必须至少指定 left/top/parentId 之一"));
                }
            }
            case "props" -> {
                if (!hasProps || props == null || props.isEmpty()) {
                    issues.add(issue(prefix + ".props", "PATCH_INVALID", "props 必须是非空对象"));
                }
            }
            case "style" -> {
                if (!hasStyle || style == null || style.isEmpty()) {
                    issues.add(issue(prefix + ".style", "PATCH_INVALID", "style 必须是非空对象"));
                }
            }
            case "layout" -> {
                if (!item.has("left") && !item.has("top") && !item.has("width")
                        && !item.has("height") && !item.has("rotate")) {
                    issues.add(issue(prefix, "PATCH_INVALID",
                            "layout 必须至少指定 left/top/width/height/rotate 之一"));
                }
            }
            default -> {
                // remove 无需额外字段
            }
        }
        if (issues.size() > before || id == null || id.isBlank()) {
            return null;
        }
        return new PatchOperation(op, id.trim(), type == null ? null : type.trim(), parentId,
                item.has("parentId"), name, left, top, width, height, rotate, props, style, hasProps, hasStyle);
    }

    private static Double readNumber(JsonNode item, String field, String prefix,
                                     List<GenerationValidationIssue> issues) {
        if (!item.has(field) || item.get(field).isNull()) {
            return null;
        }
        JsonNode value = item.get(field);
        if (!value.isNumber()) {
            issues.add(issue(prefix + "." + field, "PATCH_INVALID", field + " 必须为数字"));
            return null;
        }
        double number = value.asDouble();
        if (!Double.isFinite(number)) {
            issues.add(issue(prefix + "." + field, "PATCH_INVALID", field + " 必须为有限数字"));
            return null;
        }
        return number;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readObject(JsonNode item, String field, String prefix,
                                                  List<GenerationValidationIssue> issues) {
        if (!item.has(field) || item.get(field).isNull()) {
            return null;
        }
        JsonNode value = item.get(field);
        if (!value.isObject()) {
            issues.add(issue(prefix + "." + field, "PATCH_INVALID", field + " 必须是 JSON 对象"));
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> fields = value.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            map.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
        }
        return map;
    }

    private static String text(JsonNode item, String field) {
        JsonNode value = item.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.isTextual() ? value.asText() : null;
    }

    /** 递归安全扫描：字符串/键名脚本注入、事件处理器键、URL 字段白名单。 */
    static String unsafeReason(Object value, String path) {
        if (value instanceof JsonNode node) {
            return scanJson(node);
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = entry.getKey() == null ? "" : String.valueOf(entry.getKey());
                if (EVENT_HANDLER_KEY.matcher(key.trim()).matches()) {
                    return "禁止事件处理器属性: " + key;
                }
                String keyUnsafe = OutputSafetyRules.scriptInjectionReason(key);
                if (keyUnsafe != null) {
                    return keyUnsafe;
                }
                if (OutputSafetyRules.isUrlPropKey(key.trim()) && entry.getValue() instanceof String url) {
                    String reason = OutputSafetyRules.unsafeUrlValueReason(url);
                    if (reason != null) {
                        return reason;
                    }
                }
                String nested = unsafeReason(entry.getValue(), path + "." + key);
                if (nested != null) {
                    return nested;
                }
            }
            return null;
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                String nested = unsafeReason(item, path);
                if (nested != null) {
                    return nested;
                }
            }
            return null;
        }
        if (value instanceof String text) {
            String reason = OutputSafetyRules.scriptInjectionReason(text);
            if (reason != null) {
                return reason;
            }
            String embedded = OutputSafetyRules.embeddedUnsafeUrlReason(text);
            if (embedded != null) {
                return embedded;
            }
        }
        return null;
    }

    private static String scanJson(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isTextual()) {
            String text = node.asText();
            String reason = OutputSafetyRules.scriptInjectionReason(text);
            if (reason != null) {
                return reason;
            }
            return OutputSafetyRules.embeddedUnsafeUrlReason(text);
        }
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String key = entry.getKey() == null ? "" : entry.getKey();
                if (EVENT_HANDLER_KEY.matcher(key.trim()).matches()) {
                    return "禁止事件处理器属性: " + key;
                }
                String keyReason = OutputSafetyRules.scriptInjectionReason(key);
                if (keyReason != null) {
                    return keyReason;
                }
                JsonNode child = entry.getValue();
                if (OutputSafetyRules.isUrlPropKey(key.trim()) && child != null && child.isTextual()) {
                    String urlReason = OutputSafetyRules.unsafeUrlValueReason(child.asText());
                    if (urlReason != null) {
                        return urlReason;
                    }
                }
                String nested = scanJson(child);
                if (nested != null) {
                    return nested;
                }
            }
            return null;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                String nested = scanJson(item);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static String extractJson(String rawText) {
        String trimmed = rawText.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("(?is)^```(?:json)?\\s*", "")
                    .replaceFirst("(?is)\\s*```$", "");
        }
        int first = trimmed.indexOf('{');
        int last = trimmed.lastIndexOf('}');
        if (first >= 0 && last > first) {
            return trimmed.substring(first, last + 1);
        }
        return trimmed;
    }

    private static GenerationValidationIssue issue(String path, String code, String message) {
        return GenerationValidationIssue.of(path, code, message);
    }

    private static GenerationValidationIssue issue(String path, String code, String message, String hint) {
        return new GenerationValidationIssue(path, code, message, hint);
    }

    private static ParseResult fail(GenerationValidationIssue issue) {
        return new ParseResult(List.of(), List.of(issue));
    }
}
