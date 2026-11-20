package org.flowengine.workflow.application.workflow.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import javax.script.ScriptEngineManager;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JsEvaluator 安全校验单元测试
 *
 * <p>20261106-chenweihua-审计整改（BE-06）：审计要求「保留受限引擎的前提下，
 * 补单测覆盖 isSafeExpression 绕过 payload」。本测试通过反射调用私有静态
 * {@code isSafeExpression}（避免依赖 JVM 是否内置 JS 引擎，只验证安全判定本身），
 * 并从黑盒侧断言 {@code eval} 对危险表达式一律拒绝（原样返回、不执行）。
 *
 * <p>判定规则（见 JsEvaluator 实现）：
 * <ul>
 *   <li>白名单正则仅允许：数字、变量名、空白、四则运算符、括号、点、百分号 ——
 *       引号 / 分号 / 方括号 / 大括号 / 反斜杠均不可出现；</li>
 *   <li>危险关键字 {@code java./javax./runtime/processbuilder/system/class/forname/newinstance/
 *       getmethod/invoke/eval/function/import/require/export/packages} 全小写包含即拒。</li>
 * </ul>
 */
@Tag("dev")
@Tag("local")
class JsEvaluatorTest {

    private static boolean isSafeExpression(String expression) throws Exception {
        Method m = JsEvaluator.class.getDeclaredMethod("isSafeExpression", String.class);
        m.setAccessible(true);
        return (boolean) m.invoke(null, expression);
    }

    // ==================== 审计点名的 RCE 绕过 payload ====================

    @Test
    void shouldRejectConstructorChainProcessAccess() throws Exception {
        // 审计原文示例：constructor.constructor("return process")()。
        // 含引号与括号链，不在白名单字符集内（引号禁止），必须拒绝。
        String payload = "constructor.constructor(\"return process\")()";
        assertFalse(isSafeExpression(payload), "constructor 链式取 Function 应被拒");
        assertSame(payload, JsEvaluator.eval(payload), "eval 应对危险表达式原样返回");
    }

    @Test
    void shouldRejectBracketNotationRuntimeAccess() throws Exception {
        // this["constructor"]["constructor"]("return this.process")() —— 方括号索引不在白名单
        String payload = "this[\"constructor\"][\"constructor\"](\"return this.process\")()";
        assertFalse(isSafeExpression(payload));
        assertSame(payload, JsEvaluator.eval(payload));
    }

    @Test
    void shouldRejectFunctionKeywordWrappedPayload() throws Exception {
        // (function(){return process})() —— 含 function 关键字，必须拒绝
        String payload = "(function(){return process})()";
        assertFalse(isSafeExpression(payload));
        assertSame(payload, JsEvaluator.eval(payload));
    }

    // ==================== Java 类型穿透类 payload ====================

    @Test
    void shouldRejectJavaTypeAccess() throws Exception {
        String payload = "Java.type(\"java.lang.Runtime\")";
        assertFalse(isSafeExpression(payload), "Java.type 含 java. 关键字与引号，应被拒");
        assertSame(payload, JsEvaluator.eval(payload));
    }

    @Test
    void shouldRejectRuntimeExecChain() throws Exception {
        String payload = "java.lang.Runtime.getRuntime().exec(\"id\")";
        assertFalse(isSafeExpression(payload));
        assertSame(payload, JsEvaluator.eval(payload));
    }

    @Test
    void shouldRejectRequireNodeProcess() throws Exception {
        // process.mainModule.require("child_process") 型逃逸
        String payload = "process.mainModule.require(\"child_process\")";
        assertFalse(isSafeExpression(payload), "require 关键字应被拒");
        assertSame(payload, JsEvaluator.eval(payload));
    }

    @Test
    void shouldRejectSemicolonInjection() throws Exception {
        String payload = "1+1;process.exit()";
        assertFalse(isSafeExpression(payload), "分号不在白名单字符集");
        assertSame(payload, JsEvaluator.eval(payload));
    }

    @Test
    void shouldRejectQuotedStringLiteral() throws Exception {
        String payload = "\"1+2\"";
        assertFalse(isSafeExpression(payload), "引号字符未被白名单放行");
        assertSame(payload, JsEvaluator.eval(payload));
    }

    // ==================== 合法表达式必须放行 ====================

    @Test
    void shouldAllowPlainArithmetic() throws Exception {
        assertTrue(isSafeExpression("1+1"));
        assertTrue(isSafeExpression("(a + b) * 2"));
        assertTrue(isSafeExpression("100 / (1 + 3) * 5 % 7"));
        // 变量名 + 运算符 + 括号 + 数字都是白名单字符
        assertTrue(isSafeExpression("field1 + field2 - 0.5"));
    }

    @Test
    void shouldAllowFieldNameOnly() throws Exception {
        assertTrue(isSafeExpression("costAmount"));
        assertTrue(isSafeExpression("_total_2026"));
    }

    @Test
    void shouldRejectNullOrBlank() throws Exception {
        assertFalse(isSafeExpression(null));
        assertFalse(isSafeExpression(""));
        assertFalse(isSafeExpression("   "));
    }

    // ==================== 黑盒：eval 空表达式与危险表达式 ===

    @Test
    void evalShouldReturnNullForBlank() {
        assertSame(null, JsEvaluator.eval(null));
        assertSame(null, JsEvaluator.eval("   "));
    }

    @Test
    void evalShouldReturnOriginalExpressionWhenRejected() {
        // 危险 payload 一律原样返回 —— 等价于「未执行」的强证据
        String p = "constructor.constructor(\"return process\")()";
        assertSame(p, JsEvaluator.eval(p));
    }

    // ==================== 引擎可用性：防止 JDK 25 下公式静默不计算 ====================

    @Test
    void shouldProvideJavaScriptEngineOnCurrentJdk() {
        // JDK 25 已移除 Nashorn，引擎必须由 workflow-application/pom.xml 的 GraalJS 依赖提供
        assertNotNull(new ScriptEngineManager().getEngineByName("JavaScript"));
    }

    @Test
    void shouldActuallyEvaluateArithmetic() {
        Object result = JsEvaluator.eval("1+1");
        assertNotNull(result, "合法表达式不应因引擎缺失而原样返回");
        assertEquals(2.0, ((Number) result).doubleValue());
    }
}