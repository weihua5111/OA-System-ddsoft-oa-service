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
 * <p>
 * JDK 25 不再内置 Nashorn，JSR-223 引擎由 workflow-application 模块显式引入 GraalJS
 * 提供；缺依赖时求值会静默退化为原样返回，故测试里必须断言引擎存在并实际算出结果。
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

    /**
     * P2-6：原先 {@code flowengine-workflow-api} 下还存有一份同名实现，两份的白名单正则一致
     * 但危险关键字表不同（api 版缺 `packages`），安全加固容易只改一边而漂移。
     * 全仓核实 api 版零调用方，已删除，本类成为唯一实现。
     * <p>
     * 同时修掉一个更实际的问题：原来这里是 static 单例 ScriptEngine。
     * ScriptEngine 实例本身不是线程安全的（Nashorn 明确要求每线程独立实例或加 bindings 同步），
     * 报表统计是并发查询路径，多线程共用一个引擎会出现 Binding 串改、求值结果错乱。
     * 改为 ThreadLocal，与 api 版原先的正确写法对齐。
     */
    private static final ThreadLocal<ScriptEngine> ENGINE = ThreadLocal.withInitial(() -> {
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine engine = manager.getEngineByName("JavaScript");
        if (engine == null) {
            engine = manager.getEngineByName("js");
        }
        return engine;
    });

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
