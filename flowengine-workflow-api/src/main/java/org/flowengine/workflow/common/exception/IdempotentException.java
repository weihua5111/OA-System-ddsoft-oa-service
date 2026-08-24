package org.flowengine.workflow.common.exception;

/**
 * 幂等性冲突异常
 * 当检测到重复请求时抛出此异常
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public class IdempotentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public IdempotentException(String message) {
        super(message);
    }

    public IdempotentException(String message, Throwable cause) {
        super(message, cause);
    }
}
