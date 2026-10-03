package org.flowengine.avue.application.formula;

/**
 * 20261003-chenweihua：G4 公式表达式非法时抛出的业务异常
 * <p>
 * 意图：表达式的语法错误、除零、未知函数等运行时错误统一走这一类，
 * 调用方才能用单一 catch 兜住并决定降级策略（表格展示置空 / 保存阻断），
 * 避免把底层解析异常裸抛到 Web 层。
 */
public class FormulaException extends RuntimeException {

    public FormulaException(String message) {
        super(message);
    }

    public FormulaException(String message, Throwable cause) {
        super(message, cause);
    }
}