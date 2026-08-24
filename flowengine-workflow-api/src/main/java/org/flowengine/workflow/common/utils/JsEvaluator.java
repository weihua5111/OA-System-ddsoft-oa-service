package org.flowengine.workflow.common.utils;

import lombok.extern.slf4j.Slf4j;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/**
 * JavaScript表达式求值工具类
 * 用于执行动态计算的公式，如: ${field1} + ${field2}
 */
@Slf4j
public class JsEvaluator {

    private static final ScriptEngine engine;

    static {
        ScriptEngineManager manager = new ScriptEngineManager();
        engine = manager.getEngineByName("JavaScript");
    }

    /**
     * 执行JavaScript表达式
     *
     * @param expression JavaScript表达式
     * @return 计算结果
     */
    public static Object eval(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return null;
        }
        try {
            return engine.eval(expression);
        } catch (ScriptException e) {
            log.error("JavaScript表达式执行失败: expression={}, error={}", expression, e.getMessage());
            return expression;
        }
    }

    /**
     * 安全执行JavaScript表达式，失败时返回默认值
     *
     * @param expression JavaScript表达式
     * @param defaultValue 默认值
     * @return 计算结果或默认值
     */
    public static Object evalSafe(String expression, Object defaultValue) {
        try {
            return eval(expression);
        } catch (Exception e) {
            log.warn("JavaScript表达式执行异常: {}", e.getMessage());
            return defaultValue;
        }
    }
}
