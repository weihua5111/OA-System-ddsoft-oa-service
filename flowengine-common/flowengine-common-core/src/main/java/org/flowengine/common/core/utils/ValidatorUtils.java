package org.flowengine.common.core.utils;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.executable.ExecutableValidator;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 参数校验工具类
 * 使用 Jakarta Validation API 实现
 *
 * @author 陈伟华
 */
public class ValidatorUtils {

    private static final Validator VALIDATOR;

    static {
        VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private ValidatorUtils() {
    }

    /**
     * 校验对象
     *
     * @param object 待校验的对象
     * @param groups 待校验的组
     * @throws IllegalArgumentException 如果校验失败
     */
    public static void validate(Object object, Class<?>... groups) {
        Set<ConstraintViolation<Object>> constraintViolations = VALIDATOR.validate(object, groups);
        if (!constraintViolations.isEmpty()) {
            String message = constraintViolations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 校验对象的属性
     *
     * @param object 待校验的对象
     * @param propertyName 属性名
     * @param groups 待校验的组
     * @throws IllegalArgumentException 如果校验失败
     */
    public static void validateProperty(Object object, String propertyName, Class<?>... groups) {
        Set<ConstraintViolation<Object>> constraintViolations = VALIDATOR.validateProperty(object, propertyName, groups);
        if (!constraintViolations.isEmpty()) {
            String message = constraintViolations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 获取校验结果
     *
     * @param object 待校验的对象
     * @param groups 待校验的组
     * @return 校验结果
     */
    public static Set<ConstraintViolation<Object>> getValidationResult(Object object, Class<?>... groups) {
        return VALIDATOR.validate(object, groups);
    }

    /**
     * 校验方法参数
     *
     * @param object 对象
     * @param method 方法
     * @param params 参数值
     * @param groups 待校验的组
     * @throws IllegalArgumentException 如果校验失败
     */
    public static void validateParameters(Object object, Method method, Object[] params, Class<?>... groups) {
        ExecutableValidator executableValidator = VALIDATOR.forExecutables();
        Set<ConstraintViolation<Object>> constraintViolations = executableValidator.validateParameters(
            object, method, params, groups);
        if (!constraintViolations.isEmpty()) {
            String message = constraintViolations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 校验方法返回值
     *
     * @param object 对象
     * @param method 方法
     * @param returnValue 返回值
     * @param groups 待校验的组
     * @throws IllegalArgumentException 如果校验失败
     */
    public static void validateReturnValue(Object object, Method method, Object returnValue, Class<?>... groups) {
        ExecutableValidator executableValidator = VALIDATOR.forExecutables();
        Set<ConstraintViolation<Object>> constraintViolations = executableValidator.validateReturnValue(
            object, method, returnValue, groups);
        if (!constraintViolations.isEmpty()) {
            String message = constraintViolations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
            throw new IllegalArgumentException(message);
        }
    }
}
