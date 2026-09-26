package org.flowengine.workflow.application.workflow.util;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;
import java.util.regex.Pattern;

/**
 * JavaScript表达式求值工具类
 * 用于执行动态计算的公式，如: ${field1} + ${field2}
 * <p>
 * 安全加固：表达式最终可追溯到 HTTP 请求（报表控件的 dataMethod），
 * 未经约束地交给脚本引擎执行等同于开放远程代码执行，因此必须先过白名单再求值。
 */
public final class JsEvaluator {

    /**
     * 安全表达式白名单：只允许数字、变量名与基础运算符、括号。
     * 禁止分号、引号、方括号、大括号与反斜杠，无法构造 Java 类引用或函数定义。
     */
    private static final Pattern SAFE_EXPRESSION_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9_\\s+\\-*/().%]*$"
    );

    /** 出现即拒绝的关键字，覆盖脚本引擎下访问 Java 类型的常见写法 */
    private static final String[] DANGEROUS_KEYWORDS = {
            "java.", "javax.", "runtime", "processbuilder", "system",
            "class", "forname", "newinstance", "getmethod", "invoke",
            "eval", "function", "import", "require", "export", "packages"
    };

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
        if (!isSafeExpression(expression)) {
            log.error("表达式未通过安全校验，拒绝求值: expression={}", expression);
            return expression;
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

    private static boolean isSafeExpression(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return false;
        }
        String lower = expression.toLowerCase();
        for (String keyword : DANGEROUS_KEYWORDS) {
            if (lower.contains(keyword)) {
                log.warn("表达式包含危险关键字: keyword={}, expression={}", keyword, expression);
                return false;
            }
        }
        return SAFE_EXPRESSION_PATTERN.matcher(expression).matches();
    }
}
