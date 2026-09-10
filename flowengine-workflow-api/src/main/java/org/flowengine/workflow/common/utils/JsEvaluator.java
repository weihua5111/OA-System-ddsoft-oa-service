package org.flowengine.workflow.common.utils;

import lombok.extern.slf4j.Slf4j;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.util.regex.Pattern;

/**
 * JavaScript表达式求值工具类
 * 用于执行动态计算的公式，如: ${field1} + ${field2}
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 *
 * 安全加固：添加表达式白名单验证，防止RCE漏洞
 * 2026-09-11：ScriptEngine 改为 ThreadLocal，避免静态单例非线程安全问题
 */
@Slf4j
public class JsEvaluator {

    /**
     * 安全表达式白名单模式
     * 只允许：数字、变量名、基本运算符、括号、空格
     * 禁止：Java类引用、方法调用、字符串拼接等危险操作
     */
    private static final Pattern SAFE_EXPRESSION_PATTERN = Pattern.compile(
        "^[a-zA-Z0-9_\\s+\\-*/().%]*$"
    );

    private static final ThreadLocal<ScriptEngine> ENGINE = ThreadLocal.withInitial(() -> {
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine engine = manager.getEngineByName("JavaScript");
        if (engine == null) {
            engine = manager.getEngineByName("js");
        }
        return engine;
    });

    /**
     * 执行JavaScript表达式（带安全验证）
     *
     * @param expression JavaScript表达式
     * @return 计算结果
     */
    public static Object eval(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return null;
        }

        // 安全验证：检查表达式是否只包含安全字符
        if (!isSafeExpression(expression)) {
            log.error("JavaScript表达式包含非法字符，拒绝执行: expression={}", expression);
            return expression;
        }

        ScriptEngine engine = ENGINE.get();
        if (engine == null) {
            log.error("无可用的 JavaScript 引擎，跳过求值");
            return expression;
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

    /**
     * 验证表达式是否安全
     *
     * @param expression 待验证的表达式
     * @return true表示安全，false表示包含非法字符
     */
    private static boolean isSafeExpression(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return false;
        }

        // 检查是否包含危险关键字
        String[] dangerousKeywords = {
            "java.", "javax.", "Runtime", "ProcessBuilder", "System",
            "Class", "forName", "newInstance", "getMethod", "invoke",
            "eval", "Function", "import", "require", "export"
        };

        String lowerExpr = expression.toLowerCase();
        for (String keyword : dangerousKeywords) {
            if (lowerExpr.contains(keyword.toLowerCase())) {
                log.warn("表达式包含危险关键字: keyword={}, expression={}", keyword, expression);
                return false;
            }
        }

        // 检查字符白名单
        return SAFE_EXPRESSION_PATTERN.matcher(expression).matches();
    }
}
