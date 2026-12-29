package org.flowengine.workai.application.support;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 运行态轻量 JSON Schema 子集校验（与 ActionGatewayActionService#validateInput 同口径）：
 * Planner 计划步骤在发布 tool.started 之前必须先用该 Action 的 input_schema 校验 args。
 */
public final class AiRunSchemaValidator {

    private AiRunSchemaValidator() {
    }

    /** 返回首个错误信息，通过返回 null。 */
    public static String validate(Map<String, Object> schema, Map<String, Object> args) {
        if (schema == null) {
            return "缺少参数 Schema";
        }
        return validateObject(schema, args == null ? Map.of() : args, "");
    }

    private static String validateObject(Map<String, Object> schema, Map<String, Object> data, String prefix) {
        Object req = schema.get("required");
        if (req instanceof List<?> list) {
            for (Object field : list) {
                if (!data.containsKey(String.valueOf(field))) {
                    return "缺少必填参数: " + prefix + field;
                }
            }
        }
        Boolean additional = schema.get("additionalProperties") instanceof Boolean b ? b : null;
        Object propsObj = schema.get("properties");
        Map<String, Object> props = propsObj instanceof Map<?, ?> pm ? stringMap(pm) : Map.of();
        if (Boolean.FALSE.equals(additional)) {
            for (String key : data.keySet()) {
                if (!props.containsKey(key)) {
                    return "包含未声明参数: " + prefix + key;
                }
            }
        }
        for (Map.Entry<String, Object> e : data.entrySet()) {
            Object rule = props.get(e.getKey());
            if (!(rule instanceof Map<?, ?> rm) || e.getValue() == null) {
                continue;
            }
            String err = validateFieldValue(stringMap(rm), e.getValue(), prefix + e.getKey());
            if (err != null) {
                return err;
            }
        }
        return null;
    }

    private static String validateFieldValue(Map<String, Object> r, Object v, String field) {
        Object typeSpec = r.get("type");
        if (typeSpec instanceof String ts) {
            if (!matchesJsonType(v, ts)) {
                return "参数类型错误: " + field + " 应为 " + ts;
            }
        } else if (typeSpec instanceof List<?> tl && !tl.isEmpty()) {
            boolean ok = false;
            for (Object t : tl) {
                if (matchesJsonType(v, String.valueOf(t))) {
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                return "参数类型错误: " + field + " 应为 " + tl + " 之一";
            }
        }
        if (r.get("enum") instanceof List<?> en && !en.contains(v)) {
            return "参数取值不在允许集合: " + field;
        }
        if (v instanceof String s) {
            if (r.get("minLength") instanceof Number mn && s.length() < mn.intValue()) {
                return "参数长度不足: " + field;
            }
            if (r.get("maxLength") instanceof Number mx && s.length() > mx.intValue()) {
                return "参数长度超限: " + field + " 最大 " + mx.intValue();
            }
            if (r.get("pattern") instanceof String p && !p.isEmpty()
                    && !Pattern.compile(p).matcher(s).matches()) {
                return "参数格式不合法: " + field;
            }
        }
        if (v instanceof Number n) {
            if (r.get("minimum") instanceof Number min && n.doubleValue() < min.doubleValue()) {
                return "参数低于最小值: " + field;
            }
            if (r.get("maximum") instanceof Number max && n.doubleValue() > max.doubleValue()) {
                return "参数高于最大值: " + field;
            }
        }
        if (v instanceof List<?> items && r.get("items") instanceof Map<?, ?> im) {
            Map<String, Object> itemRule = stringMap(im);
            for (int i = 0; i < items.size(); i++) {
                Object item = items.get(i);
                if (item == null) {
                    continue;
                }
                String err = validateFieldValue(itemRule, item, field + "[" + i + "]");
                if (err != null) {
                    return err;
                }
            }
        }
        if (v instanceof Map<?, ?> sub && r.get("properties") instanceof Map<?, ?> sp) {
            Map<String, Object> subData = new LinkedHashMap<>();
            for (Map.Entry<?, ?> en : sub.entrySet()) {
                subData.put(String.valueOf(en.getKey()), en.getValue());
            }
            Map<String, Object> subSchema = new LinkedHashMap<>();
            subSchema.put("required", r.get("required"));
            subSchema.put("properties", sp);
            subSchema.put("additionalProperties", r.get("additionalProperties"));
            return validateObject(subSchema, subData, field + ".");
        }
        return null;
    }

    private static boolean matchesJsonType(Object v, String type) {
        return switch (type) {
            case "string" -> v instanceof String;
            case "integer" -> v instanceof Integer || v instanceof Long || v instanceof Short
                    || v instanceof Byte || v instanceof BigInteger;
            case "number" -> v instanceof Number;
            case "boolean" -> v instanceof Boolean;
            case "object" -> v instanceof Map<?, ?>;
            case "array" -> v instanceof List<?>;
            case "null" -> v == null;
            default -> true;
        };
    }

    private static Map<String, Object> stringMap(Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            out.put(String.valueOf(e.getKey()), e.getValue());
        }
        return out;
    }
}
