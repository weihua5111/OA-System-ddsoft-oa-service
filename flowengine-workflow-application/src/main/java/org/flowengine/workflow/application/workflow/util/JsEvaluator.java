package org.flowengine.workflow.application.workflow.util;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/**
 * JavaScript表达式求值工具类
 */
public final class JsEvaluator {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(JsEvaluator.class);

    private static final ScriptEngine ENGINE;

    static {
        ScriptEngineManager manager = new ScriptEngineManager();
        ENGINE = manager.getEngineByName("JavaScript");
    }

    private JsEvaluator() {
    }

    public static Object eval(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return null;
        }
        if (ENGINE == null) {
            return expression;
        }
        try {
            return ENGINE.eval(expression);
        } catch (ScriptException e) {
            log.error("JavaScript表达式执行失败: expression={}, error={}", expression, e.getMessage());
            return expression;
        }
    }

    public static Object evalSafe(String expression, Object defaultValue) {
        try {
            return eval(expression);
        } catch (Exception e) {
            log.warn("JavaScript表达式执行异常: {}", e.getMessage());
            return defaultValue;
        }
    }
}
