package org.flowengine.dynamic.domain.model.dynamic.value;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 字段验证规则值对象
 * 定义字段的验证规则和错误提示
 *
 * @author 陈伟华 Team
 */
public class FieldValidationRule {

    private final String ruleType;
    private final String ruleValue;
    private final String errorMessage;
    private final LocalDateTime createTime;

    public FieldValidationRule(String ruleType, String ruleValue, String errorMessage) {
        if (ruleType == null || ruleType.trim().isEmpty()) {
            throw new IllegalArgumentException("规则类型不能为空");
        }
        this.ruleType = ruleType;
        this.ruleValue = ruleValue != null ? ruleValue : "";
        this.errorMessage = errorMessage != null ? errorMessage : "验证失败";
        this.createTime = LocalDateTime.now();
    }

    /**
     * 创建必填验证规则
     */
    public static FieldValidationRule required(String errorMessage) {
        return new FieldValidationRule("required", "true", errorMessage);
    }

    /**
     * 创建最大长度验证规则
     */
    public static FieldValidationRule maxLength(int maxLength, String errorMessage) {
        return new FieldValidationRule("maxLength", String.valueOf(maxLength), errorMessage);
    }

    /**
     * 创建最小长度验证规则
     */
    public static FieldValidationRule minLength(int minLength, String errorMessage) {
        return new FieldValidationRule("minLength", String.valueOf(minLength), errorMessage);
    }

    /**
     * 创建正则验证规则
     */
    public static FieldValidationRule pattern(String regex, String errorMessage) {
        return new FieldValidationRule("pattern", regex, errorMessage);
    }

    /**
     * 创建数值范围验证规则
     */
    public static FieldValidationRule range(double min, double max, String errorMessage) {
        return new FieldValidationRule("range", min + "," + max, errorMessage);
    }

    /**
     * 创建邮箱验证规则
     */
    public static FieldValidationRule email(String errorMessage) {
        return new FieldValidationRule("email", "true", errorMessage);
    }

    /**
     * 创建手机号验证规则
     */
    public static FieldValidationRule phone(String errorMessage) {
        return new FieldValidationRule("phone", "true", errorMessage);
    }

    /**
     * 创建身份证验证规则
     */
    public static FieldValidationRule idCard(String errorMessage) {
        return new FieldValidationRule("idCard", "true", errorMessage);
    }

    public String getRuleType() {
        return ruleType;
    }

    public String getRuleValue() {
        return ruleValue;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 是否为必填规则
     */
    public boolean isRequired() {
        return "required".equals(ruleType);
    }

    /**
     * 是否为长度规则
     */
    public boolean isLengthRule() {
        return "maxLength".equals(ruleType) || "minLength".equals(ruleType);
    }

    /**
     * 是否为正则规则
     */
    public boolean isPatternRule() {
        return "pattern".equals(ruleType);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FieldValidationRule that = (FieldValidationRule) o;
        return Objects.equals(ruleType, that.ruleType) &&
               Objects.equals(ruleValue, that.ruleValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ruleType, ruleValue);
    }

    @Override
    public String toString() {
        return "FieldValidationRule{" +
                "ruleType='" + ruleType + '\'' +
                ", ruleValue='" + ruleValue + '\'' +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}
