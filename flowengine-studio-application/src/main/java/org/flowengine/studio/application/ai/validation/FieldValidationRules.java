package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 20261227-chenweihua STUDIO-AI-12：表单字段校验规则（fieldValidation）。
 * <p>
 * 与前端已有 {@code props.validation}（types/datasource.ts FieldValidation / core/data/validateField.ts
 * readFieldValidation）保持同形状：
 * {@code {required?:boolean, rules?:('email'|'phone'|'number'|'url'|'regex'|'length')[],
 * pattern?:string, min?:number, max?:number, message?:string}}。
 * <p>
 * 生成协议中的节点级 {@code fieldValidation} 与既有 {@code props.validation} 均由本类校验，
 * 编译后统一落入节点的 {@code props.validation}。
 */
public final class FieldValidationRules {

    public static final String PROP_NAME = "validation";
    public static final Set<String> ALLOWED_RULES = Set.of("email", "phone", "number", "url", "regex", "length");
    private static final Set<String> ALLOWED_KEYS = Set.of("required", "rules", "pattern", "min", "max", "message");
    private static final int MAX_PATTERN_LENGTH = 512;
    private static final int MAX_MESSAGE_LENGTH = 500;

    private FieldValidationRules() {
    }

    /** 单个校验问题（path 相对调用方给定的 basePath，便于聚合到生成校验问题列表）。 */
    public record Problem(String path, String code, String message) {
    }

    /**
     * 校验 fieldValidation / props.validation 值；返回结构化问题列表（空表示合法）。
     * {@code node} 为 null/null 节点时不产生问题（可选字段）。
     */
    public static List<Problem> validate(JsonNode node, String basePath) {
        List<Problem> problems = new ArrayList<>();
        String path = basePath == null || basePath.isBlank() ? FieldValidationRules.PROP_NAME : basePath;
        if (node == null || node.isNull()) {
            return problems;
        }
        if (!node.isObject()) {
            problems.add(new Problem(path, "FIELD_VALIDATION_INVALID", "fieldValidation 必须是对象"));
            return problems;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            String key = entry.getKey();
            JsonNode value = entry.getValue();
            String fieldPath = path + "." + key;
            if (!ALLOWED_KEYS.contains(key)) {
                problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                        "不支持的 fieldValidation 字段: " + key
                                + "（仅允许 required/rules/pattern/min/max/message）"));
                continue;
            }
            switch (key) {
                case "required" -> {
                    if (value == null || !value.isBoolean()) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "required 必须为 boolean"));
                    }
                }
                case "rules" -> {
                    if (value == null || !value.isArray()) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "rules 必须为数组"));
                        break;
                    }
                    for (int i = 0; i < value.size(); i++) {
                        JsonNode rule = value.get(i);
                        if (rule == null || !rule.isTextual() || !ALLOWED_RULES.contains(rule.textValue())) {
                            problems.add(new Problem(fieldPath + "[" + i + "]", "FIELD_VALIDATION_INVALID",
                                    "rules 仅允许 email/phone/number/url/regex/length（实际 "
                                            + (rule == null ? "null" : rule.asText()) + "）"));
                        }
                    }
                }
                case "pattern" -> {
                    if (value == null || !value.isTextual() || value.textValue().isEmpty()) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "pattern 必须为非空正则字符串"));
                    } else if (value.textValue().length() > MAX_PATTERN_LENGTH) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "pattern 长度超过上限 " + MAX_PATTERN_LENGTH));
                    } else {
                        try {
                            Pattern.compile(value.textValue());
                        } catch (RuntimeException e) {
                            problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                    "pattern 不是合法正则: " + e.getMessage()));
                        }
                    }
                }
                case "min", "max" -> {
                    if (value == null || !value.isNumber() || !Double.isFinite(value.doubleValue())) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                key + " 必须为有限数值"));
                    }
                }
                case "message" -> {
                    if (value == null || !value.isTextual()) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "message 必须为字符串"));
                    } else if (value.textValue().length() > MAX_MESSAGE_LENGTH) {
                        problems.add(new Problem(fieldPath, "FIELD_VALIDATION_INVALID",
                                "message 长度超过上限 " + MAX_MESSAGE_LENGTH));
                    }
                }
                default -> {
                    // 已由 ALLOWED_KEYS 拦截
                }
            }
        }
        JsonNode min = node.get("min");
        JsonNode max = node.get("max");
        if (min != null && max != null && min.isNumber() && max.isNumber()
                && Double.isFinite(min.doubleValue()) && Double.isFinite(max.doubleValue())
                && min.doubleValue() > max.doubleValue()) {
            problems.add(new Problem(path, "FIELD_VALIDATION_INVALID", "min 不能大于 max"));
        }
        return problems;
    }
}
