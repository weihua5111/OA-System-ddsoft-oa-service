package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * STUDIO-AI-03-WP2：轻量 JSON Schema（draft 2020-12 子集）解释器（与前端 WP1 jsonSchema.ts 同口径）。
 * <p>
 * 支持关键字（与 ui-document-v2.schema.json 实际使用集合一致）：
 * $ref（仅本文件内 #/$defs/... 指针）、$defs、type（含类型数组与 integer）、
 * enum、const、required、properties、additionalProperties（布尔或 Schema）、
 * items、minItems、maxItems、uniqueItems、minLength、maxLength、pattern、
 * minimum、maximum、exclusiveMinimum、exclusiveMaximum、minProperties、maxProperties、
 * oneOf、anyOf、allOf、not；布尔 Schema（true/false）同样支持。
 * description/title/default 等注解不参与校验。
 * <p>
 * 与前端「静默忽略未知关键字」不同：这里遇到未支持的关键字显式抛错，避免 Schema 漂移被悄悄跳过。
 * 20261227-chenweihua
 */
public final class JsonSchemaValidator {

    public static final int DEFAULT_MAX_ISSUES = 200;

    /** 本解释器支持的关键字 + Schema 注解（注解不参与校验） */
    private static final Set<String> SUPPORTED_KEYWORDS = Set.of(
            "$schema", "$id", "title", "description", "default", "examples", "$comment", "deprecated",
            "readOnly", "writeOnly",
            "$ref", "$defs", "type", "enum", "const", "required", "properties", "additionalProperties",
            "items", "minItems", "maxItems", "uniqueItems", "minLength", "maxLength", "pattern",
            "minimum", "maximum", "exclusiveMinimum", "exclusiveMaximum", "minProperties", "maxProperties",
            "oneOf", "anyOf", "allOf", "not"
    );

    private JsonSchemaValidator() {
    }

    /** 解释器输出问题（path 以 `$` 起头，keyword 为触发关键字）。 */
    public record JsonSchemaIssue(String path, String keyword, String message) {
    }

    /**
     * 显式校验 Schema 只使用本解释器支持的关键字。
     * 发现不支持关键字（如 if/then/else、prefixItems、patternProperties、$dynamicRef）直接抛 IllegalArgumentException。
     */
    public static void validateSchemaKeywords(JsonNode schema) {
        validateSchemaNode(schema, "$");
    }

    private static void validateSchemaNode(JsonNode schema, String path) {
        if (schema == null) {
            throw new IllegalArgumentException("JSON Schema 节点为空: " + path);
        }
        if (schema.isBoolean()) {
            return;
        }
        if (!schema.isObject()) {
            throw new IllegalArgumentException("JSON Schema 节点必须是对象或布尔值: " + path);
        }
        Iterator<String> fieldNames = schema.fieldNames();
        while (fieldNames.hasNext()) {
            String name = fieldNames.next();
            if (!SUPPORTED_KEYWORDS.contains(name)) {
                throw new IllegalArgumentException(
                        "JSON Schema 使用了不支持的关键字: " + name + "（位置 " + path + "）");
            }
        }
        JsonNode ref = schema.get("$ref");
        if (ref != null && !ref.isTextual()) {
            throw new IllegalArgumentException("$ref 必须是字符串: " + path);
        }
        JsonNode defs = schema.get("$defs");
        if (defs != null) {
            if (!defs.isObject()) {
                throw new IllegalArgumentException("$defs 必须是对象: " + path);
            }
            for (Map.Entry<String, JsonNode> entry : defs.properties()) {
                validateSchemaNode(entry.getValue(), path + ".$defs." + entry.getKey());
            }
        }
        JsonNode properties = schema.get("properties");
        if (properties != null) {
            if (!properties.isObject()) {
                throw new IllegalArgumentException("properties 必须是对象: " + path);
            }
            for (Map.Entry<String, JsonNode> entry : properties.properties()) {
                validateSchemaNode(entry.getValue(), path + ".properties." + entry.getKey());
            }
        }
        JsonNode additional = schema.get("additionalProperties");
        if (additional != null) {
            if (additional.isBoolean()) {
                // ok
            } else if (additional.isObject()) {
                validateSchemaNode(additional, path + ".additionalProperties");
            } else {
                throw new IllegalArgumentException("additionalProperties 必须是布尔或 Schema: " + path);
            }
        }
        JsonNode items = schema.get("items");
        if (items != null) {
            if (items.isBoolean() || items.isObject()) {
                validateSchemaNode(items, path + ".items");
            } else {
                throw new IllegalArgumentException("items 必须是 Schema 对象或布尔值: " + path);
            }
        }
        for (String key : List.of("oneOf", "anyOf", "allOf")) {
            JsonNode branches = schema.get(key);
            if (branches != null) {
                if (!branches.isArray()) {
                    throw new IllegalArgumentException(key + " 必须是 Schema 数组: " + path);
                }
                for (int i = 0; i < branches.size(); i++) {
                    validateSchemaNode(branches.get(i), path + "." + key + "[" + i + "]");
                }
            }
        }
        JsonNode not = schema.get("not");
        if (not != null) {
            validateSchemaNode(not, path + ".not");
        }
    }

    public static List<JsonSchemaIssue> validate(JsonNode instance, JsonNode schema) {
        return validate(instance, schema, DEFAULT_MAX_ISSUES);
    }

    public static List<JsonSchemaIssue> validate(JsonNode instance, JsonNode schema, int maxIssues) {
        if (schema == null || !(schema.isObject() || schema.isBoolean())) {
            throw new IllegalArgumentException("JSON Schema 根必须是对象或布尔值");
        }
        validateSchemaKeywords(schema);
        ValidateContext ctx = new ValidateContext(schema, Math.max(1, maxIssues));
        validateNode(instance, schema, "$", ctx);
        return ctx.out;
    }

    private static final class ValidateContext {
        final JsonNode root;
        final List<JsonSchemaIssue> out = new ArrayList<>();
        final int maxIssues;
        final Set<String> activeRefs = new HashSet<>();
        final Map<String, Pattern> patterns = new HashMap<>();

        ValidateContext(JsonNode root, int maxIssues) {
            this.root = root;
            this.maxIssues = maxIssues;
        }

        ValidateContext branch() {
            ValidateContext branch = new ValidateContext(root, maxIssues);
            return branch;
        }
    }

    private static void pushIssue(ValidateContext ctx, String path, String keyword, String message) {
        if (ctx.out.size() >= ctx.maxIssues) {
            return;
        }
        ctx.out.add(new JsonSchemaIssue(path, keyword, message));
    }

    private static Pattern getPattern(ValidateContext ctx, String pattern) {
        Pattern cached = ctx.patterns.get(pattern);
        if (cached != null) {
            return cached;
        }
        try {
            Pattern compiled = Pattern.compile(pattern);
            ctx.patterns.put(pattern, compiled);
            return compiled;
        } catch (PatternSyntaxException e) {
            throw new IllegalArgumentException("JSON Schema pattern 不是合法正则: " + pattern, e);
        }
    }

    private static boolean matchesType(JsonNode value, String expected) {
        switch (expected) {
            case "null":
                return value == null || value.isNull();
            case "boolean":
                return value != null && value.isBoolean();
            case "string":
                return value != null && value.isTextual();
            case "number":
                return value != null && value.isNumber() && Double.isFinite(value.doubleValue());
            case "integer":
                return value != null && value.isNumber() && isIntegerNode(value);
            case "array":
                return value != null && value.isArray();
            case "object":
                return value != null && value.isObject();
            default:
                throw new IllegalArgumentException("JSON Schema 不支持的 type 取值: " + expected);
        }
    }

    private static boolean isIntegerNode(JsonNode value) {
        if (value.isIntegralNumber()) {
            return true;
        }
        if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
            return false;
        }
        try {
            return value.decimalValue().stripTrailingZeros().scale() <= 0;
        } catch (RuntimeException e) {
            double d = value.doubleValue();
            return d == Math.rint(d);
        }
    }

    private static JsonNode resolveRef(JsonNode root, String ref) {
        if ("#".equals(ref)) {
            return root;
        }
        if (!ref.startsWith("#/")) {
            throw new IllegalArgumentException("JSON Schema $ref 仅支持本文件内指针（#/...）: " + ref);
        }
        String[] rawTokens = ref.substring(2).split("/", -1);
        JsonNode cursor = root;
        for (String raw : rawTokens) {
            String token = raw;
            try {
                token = URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8);
            } catch (RuntimeException ignored) {
                // 非法百分号编码按原样处理，交给后续查找报错
            }
            token = token.replace("~1", "/").replace("~0", "~");
            if (cursor != null && cursor.isArray()) {
                int index;
                try {
                    index = Integer.parseInt(token);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("JSON Schema $ref 指针无法解析: " + ref, e);
                }
                cursor = cursor.get(index);
            } else if (cursor != null && cursor.isObject()) {
                cursor = cursor.get(token);
            } else {
                cursor = null;
            }
            if (cursor == null) {
                throw new IllegalArgumentException("JSON Schema $ref 指针无法解析: " + ref);
            }
        }
        if (!cursor.isBoolean() && !cursor.isObject()) {
            throw new IllegalArgumentException("JSON Schema $ref 指向的不是 Schema 对象: " + ref);
        }
        return cursor;
    }

    private static List<JsonSchemaIssue> probeBranch(JsonNode instance, JsonNode schema, String path, ValidateContext ctx) {
        ValidateContext branchCtx = ctx.branch();
        branchCtx.activeRefs.clear();
        branchCtx.activeRefs.addAll(ctx.activeRefs);
        branchCtx.patterns.putAll(ctx.patterns);
        validateNode(instance, schema, path, branchCtx);
        return branchCtx.out;
    }

    private static String describeFirstIssue(List<JsonSchemaIssue> issues) {
        if (issues.isEmpty()) {
            return "";
        }
        JsonSchemaIssue first = issues.get(0);
        return "；首个分支问题：" + first.path() + " " + first.message();
    }

    private static void validateString(String instance, JsonNode schema, String path, ValidateContext ctx) {
        int length = instance.codePointCount(0, instance.length());
        JsonNode minLength = schema.get("minLength");
        if (minLength != null && minLength.isNumber() && length < minLength.doubleValue()) {
            pushIssue(ctx, path, "minLength",
                    "字符串长度不得小于 " + UiDocumentJson.jsonText(minLength) + "（实际 " + length + "）");
        }
        JsonNode maxLength = schema.get("maxLength");
        if (maxLength != null && maxLength.isNumber() && length > maxLength.doubleValue()) {
            pushIssue(ctx, path, "maxLength",
                    "字符串长度不得大于 " + UiDocumentJson.jsonText(maxLength) + "（实际 " + length + "）");
        }
        JsonNode pattern = schema.get("pattern");
        if (pattern != null && pattern.isTextual()
                && !getPattern(ctx, pattern.textValue()).matcher(instance).find()) {
            pushIssue(ctx, path, "pattern", "字符串不匹配模式 " + pattern.textValue());
        }
    }

    private static void validateNumber(JsonNode instance, JsonNode schema, String path, ValidateContext ctx) {
        double actual = instance.doubleValue();
        JsonNode minimum = schema.get("minimum");
        if (minimum != null && minimum.isNumber() && actual < minimum.doubleValue()) {
            pushIssue(ctx, path, "minimum",
                    "数值不得小于 " + UiDocumentJson.jsonText(minimum) + "（实际 " + UiDocumentJson.jsonText(instance) + "）");
        }
        JsonNode maximum = schema.get("maximum");
        if (maximum != null && maximum.isNumber() && actual > maximum.doubleValue()) {
            pushIssue(ctx, path, "maximum",
                    "数值不得大于 " + UiDocumentJson.jsonText(maximum) + "（实际 " + UiDocumentJson.jsonText(instance) + "）");
        }
        JsonNode exclusiveMinimum = schema.get("exclusiveMinimum");
        if (exclusiveMinimum != null && exclusiveMinimum.isNumber() && actual <= exclusiveMinimum.doubleValue()) {
            pushIssue(ctx, path, "exclusiveMinimum",
                    "数值必须大于 " + UiDocumentJson.jsonText(exclusiveMinimum) + "（实际 " + UiDocumentJson.jsonText(instance) + "）");
        }
        JsonNode exclusiveMaximum = schema.get("exclusiveMaximum");
        if (exclusiveMaximum != null && exclusiveMaximum.isNumber() && actual >= exclusiveMaximum.doubleValue()) {
            pushIssue(ctx, path, "exclusiveMaximum",
                    "数值必须小于 " + UiDocumentJson.jsonText(exclusiveMaximum) + "（实际 " + UiDocumentJson.jsonText(instance) + "）");
        }
    }

    private static void validateArray(JsonNode instance, JsonNode schema, String path, ValidateContext ctx) {
        int size = instance.size();
        JsonNode minItems = schema.get("minItems");
        if (minItems != null && minItems.isNumber() && size < minItems.doubleValue()) {
            pushIssue(ctx, path, "minItems",
                    "数组元素不得少于 " + UiDocumentJson.jsonText(minItems) + "（实际 " + size + "）");
        }
        JsonNode maxItems = schema.get("maxItems");
        if (maxItems != null && maxItems.isNumber() && size > maxItems.doubleValue()) {
            pushIssue(ctx, path, "maxItems",
                    "数组元素不得多于 " + UiDocumentJson.jsonText(maxItems) + "（实际 " + size + "）");
        }
        JsonNode uniqueItems = schema.get("uniqueItems");
        if (uniqueItems != null && uniqueItems.isBoolean() && uniqueItems.booleanValue()) {
            for (int i = 0; i < size; i++) {
                for (int j = i + 1; j < size; j++) {
                    if (UiDocumentJson.jsonEquals(instance.get(i), instance.get(j))) {
                        pushIssue(ctx, path + "[" + j + "]", "uniqueItems",
                                "数组元素重复（与下标 " + i + " 相同）");
                        break;
                    }
                }
            }
        }
        JsonNode items = schema.get("items");
        if (items != null) {
            for (int i = 0; i < size; i++) {
                validateNode(instance.get(i), items, path + "[" + i + "]", ctx);
            }
        }
    }

    private static void validateObject(JsonNode instance, JsonNode schema, String path, ValidateContext ctx) {
        int keyCount = instance.size();
        JsonNode minProperties = schema.get("minProperties");
        if (minProperties != null && minProperties.isNumber() && keyCount < minProperties.doubleValue()) {
            pushIssue(ctx, path, "minProperties",
                    "对象属性不得少于 " + UiDocumentJson.jsonText(minProperties) + "（实际 " + keyCount + "）");
        }
        JsonNode maxProperties = schema.get("maxProperties");
        if (maxProperties != null && maxProperties.isNumber() && keyCount > maxProperties.doubleValue()) {
            pushIssue(ctx, path, "maxProperties",
                    "对象属性不得多于 " + UiDocumentJson.jsonText(maxProperties) + "（实际 " + keyCount + "）");
        }
        JsonNode required = schema.get("required");
        if (required != null && required.isArray()) {
            for (JsonNode nameNode : required) {
                if (!nameNode.isTextual()) {
                    continue;
                }
                String name = nameNode.textValue();
                if (!instance.has(name)) {
                    pushIssue(ctx, UiDocumentJson.childPath(path, name), "required", "缺少必填属性 " + name);
                }
            }
        }
        JsonNode properties = schema.get("properties");
        boolean hasProps = properties != null && properties.isObject();
        if (hasProps) {
            for (Map.Entry<String, JsonNode> entry : properties.properties()) {
                if (!instance.has(entry.getKey())) {
                    continue;
                }
                validateNode(instance.get(entry.getKey()), entry.getValue(),
                        UiDocumentJson.childPath(path, entry.getKey()), ctx);
            }
        }
        JsonNode additional = schema.get("additionalProperties");
        if (additional != null) {
            Iterator<String> names = instance.fieldNames();
            while (names.hasNext()) {
                String key = names.next();
                if (hasProps && properties.has(key)) {
                    continue;
                }
                String valuePath = UiDocumentJson.childPath(path, key);
                if (additional.isBoolean() && !additional.booleanValue()) {
                    pushIssue(ctx, valuePath, "additionalProperties", "不允许未知属性 " + key);
                } else if (additional.isBoolean() && additional.booleanValue()) {
                    // true：任意值允许
                } else if (additional.isObject()) {
                    validateNode(instance.get(key), additional, valuePath, ctx);
                }
            }
        }
    }

    private static void validateNode(JsonNode instance, JsonNode schema, String path, ValidateContext ctx) {
        if (ctx.out.size() >= ctx.maxIssues) {
            return;
        }
        if (schema == null) {
            throw new IllegalArgumentException("JSON Schema 子节点为空: " + path);
        }
        if (schema.isBoolean()) {
            if (!schema.booleanValue()) {
                pushIssue(ctx, path, "false", "该位置不允许出现任何值");
            }
            return;
        }
        if (!schema.isObject()) {
            throw new IllegalArgumentException("JSON Schema 节点必须是对象或布尔值: " + path);
        }

        JsonNode refNode = schema.get("$ref");
        if (refNode != null && refNode.isTextual()) {
            String ref = refNode.textValue();
            String refKey = path + "|" + ref;
            if (!ctx.activeRefs.contains(refKey)) {
                JsonNode target = resolveRef(ctx.root, ref);
                ctx.activeRefs.add(refKey);
                try {
                    validateNode(instance, target, path, ctx);
                } finally {
                    ctx.activeRefs.remove(refKey);
                }
            }
        }

        if (schema.has("const") && !UiDocumentJson.jsonEquals(instance, schema.get("const"))) {
            pushIssue(ctx, path, "const",
                    "值必须等于 " + UiDocumentJson.jsonText(schema.get("const"))
                            + "（实际 " + UiDocumentJson.jsonText(instance) + "）");
        }
        JsonNode enumNode = schema.get("enum");
        if (enumNode != null && enumNode.isArray()) {
            boolean matched = false;
            for (JsonNode candidate : enumNode) {
                if (UiDocumentJson.jsonEquals(instance, candidate)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                pushIssue(ctx, path, "enum",
                        "取值不在允许集合内（实际 " + UiDocumentJson.jsonText(instance) + "）");
            }
        }

        JsonNode typeNode = schema.get("type");
        if (typeNode != null) {
            List<String> expected = new ArrayList<>();
            if (typeNode.isTextual()) {
                expected.add(typeNode.textValue());
            } else if (typeNode.isArray()) {
                for (JsonNode item : typeNode) {
                    if (!item.isTextual()) {
                        throw new IllegalArgumentException("JSON Schema type 数组必须全部为字符串: " + path);
                    }
                    expected.add(item.textValue());
                }
            } else {
                throw new IllegalArgumentException("JSON Schema type 必须是字符串或字符串数组: " + path);
            }
            boolean matched = false;
            for (String item : expected) {
                if (matchesType(instance, item)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                pushIssue(ctx, path, "type",
                        "类型应为 " + String.join(" | ", expected) + "（实际 " + UiDocumentJson.typeName(instance) + "）");
                return;
            }
        }

        if (instance != null && instance.isTextual()) {
            validateString(instance.textValue(), schema, path, ctx);
        } else if (instance != null && instance.isNumber() && Double.isFinite(instance.doubleValue())) {
            validateNumber(instance, schema, path, ctx);
        } else if (instance != null && instance.isArray()) {
            validateArray(instance, schema, path, ctx);
        } else if (instance != null && instance.isObject()) {
            validateObject(instance, schema, path, ctx);
        }

        JsonNode allOf = schema.get("allOf");
        if (allOf != null && allOf.isArray()) {
            for (JsonNode sub : allOf) {
                validateNode(instance, sub, path, ctx);
            }
        }
        JsonNode anyOf = schema.get("anyOf");
        if (anyOf != null && anyOf.isArray()) {
            List<List<JsonSchemaIssue>> branchIssues = new ArrayList<>();
            boolean anyMatched = false;
            for (JsonNode sub : anyOf) {
                List<JsonSchemaIssue> issues = probeBranch(instance, sub, path, ctx);
                branchIssues.add(issues);
                if (issues.isEmpty()) {
                    anyMatched = true;
                }
            }
            if (!anyMatched) {
                String detail = describeFirstIssue(branchIssues.isEmpty() ? List.of() : branchIssues.get(0));
                pushIssue(ctx, path, "anyOf",
                        "不满足任一允许的结构（共 " + anyOf.size() + " 种）" + detail);
            }
        }
        JsonNode oneOf = schema.get("oneOf");
        if (oneOf != null && oneOf.isArray()) {
            List<List<JsonSchemaIssue>> branchIssues = new ArrayList<>();
            int matchedCount = 0;
            for (JsonNode sub : oneOf) {
                List<JsonSchemaIssue> issues = probeBranch(instance, sub, path, ctx);
                branchIssues.add(issues);
                if (issues.isEmpty()) {
                    matchedCount++;
                }
            }
            if (matchedCount != 1) {
                String detail = matchedCount == 0 && !branchIssues.isEmpty()
                        ? describeFirstIssue(branchIssues.get(0)) : "";
                pushIssue(ctx, path, "oneOf",
                        "应恰好匹配 1 种允许的结构（共 " + oneOf.size() + " 种，实际匹配 " + matchedCount + " 种）" + detail);
            }
        }
        JsonNode not = schema.get("not");
        if (not != null) {
            List<JsonSchemaIssue> issues = probeBranch(instance, not, path, ctx);
            if (issues.isEmpty()) {
                pushIssue(ctx, path, "not", "命中了被禁止的结构");
            }
        }
    }
}
