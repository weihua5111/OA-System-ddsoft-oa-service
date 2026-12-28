package org.flowengine.studio.application.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.Map;

/**
 * STUDIO-AI-03-WP2：JSON 节点比较/路径/数字格式化工具（与前端 WP1 jsonSchema.ts 口径一致）。
 * 20261227-chenweihua
 */
final class UiDocumentJson {

    static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String IDENTIFIER_PATTERN = "^[A-Za-z_$][A-Za-z0-9_$]*$";

    private UiDocumentJson() {
    }

    static boolean isPlainRecord(JsonNode value) {
        return value != null && value.isObject();
    }

    static JsonNode deepCopy(JsonNode value) {
        return value == null ? null : value.deepCopy();
    }

    /** 对象键拼接路径：标识符用 `.key`，其余用 `["key"]`（与前端 childPath 一致）。 */
    static String childPath(String base, String key) {
        if (key != null && key.matches(IDENTIFIER_PATTERN)) {
            return base + "." + key;
        }
        return base + "[" + quote(key) + "]";
    }

    static String quote(String text) {
        try {
            return MAPPER.writeValueAsString(text);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static String jsonText(JsonNode node) {
        if (node == null) {
            return "undefined";
        }
        try {
            return MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            return String.valueOf(node);
        }
    }

    /** 与前端 typeName 对齐：null / array / string / number / boolean / object。 */
    static String typeName(JsonNode value) {
        if (value == null || value.isMissingNode()) {
            return "undefined";
        }
        if (value.isNull()) {
            return "null";
        }
        if (value.isArray()) {
            return "array";
        }
        if (value.isNumber() && !Double.isFinite(value.doubleValue())) {
            return "non-finite number";
        }
        if (value.isBoolean()) {
            return "boolean";
        }
        if (value.isTextual()) {
            return "string";
        }
        if (value.isNumber()) {
            return "number";
        }
        if (value.isObject()) {
            return "object";
        }
        return value.getNodeType().name().toLowerCase();
    }

    /** JSON 值深比较（对象键序无关；数值按数值语义比较，与前端 jsonEquals 一致）。 */
    static boolean jsonEquals(JsonNode left, JsonNode right) {
        JsonNode a = left == null ? NullNode.instance : left;
        JsonNode b = right == null ? NullNode.instance : right;
        if (a == b) {
            return true;
        }
        if (a.isNull() || b.isNull()) {
            return a.isNull() && b.isNull();
        }
        if (a.isBoolean() || b.isBoolean()) {
            return a.isBoolean() && b.isBoolean() && a.booleanValue() == b.booleanValue();
        }
        if (a.isNumber() || b.isNumber()) {
            if (!(a.isNumber() && b.isNumber())) {
                return false;
            }
            return numberEquals(a, b);
        }
        if (a.isTextual() || b.isTextual()) {
            return a.isTextual() && b.isTextual() && a.textValue().equals(b.textValue());
        }
        if (a.isArray() || b.isArray()) {
            if (!(a.isArray() && b.isArray()) || a.size() != b.size()) {
                return false;
            }
            for (int i = 0; i < a.size(); i++) {
                if (!jsonEquals(a.get(i), b.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (a.isObject() || b.isObject()) {
            if (!(a.isObject() && b.isObject()) || a.size() != b.size()) {
                return false;
            }
            for (Map.Entry<String, JsonNode> entry : a.properties()) {
                if (!b.has(entry.getKey()) || !jsonEquals(entry.getValue(), b.get(entry.getKey()))) {
                    return false;
                }
            }
            return true;
        }
        return a.equals(b);
    }

    private static boolean numberEquals(JsonNode a, JsonNode b) {
        try {
            return a.decimalValue().compareTo(b.decimalValue()) == 0;
        } catch (RuntimeException e) {
            return Double.compare(a.doubleValue(), b.doubleValue()) == 0;
        }
    }

    /** JS 数值字符串化（String(number)）：整数不带 .0，小数去尾零。 */
    static String jsNumberToString(double value) {
        if (!Double.isFinite(value)) {
            return Double.toString(value);
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e21) {
            return BigDecimal.valueOf(value).toBigInteger().toString();
        }
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    /** double → JSON 数值节点：整数值输出 LongNode，与 JS JSON.stringify 的整数字面量一致。 */
    static JsonNode numberNode(double value) {
        if (Double.isFinite(value) && value == Math.rint(value)
                && Math.abs(value) <= 9_007_199_254_740_991d) {
            return MAPPER.getNodeFactory().numberNode((long) value);
        }
        return MAPPER.getNodeFactory().numberNode(value);
    }
}
