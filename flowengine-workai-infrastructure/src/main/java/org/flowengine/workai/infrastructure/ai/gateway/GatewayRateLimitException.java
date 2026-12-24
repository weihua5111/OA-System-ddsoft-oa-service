package org.flowengine.workai.infrastructure.ai.gateway;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;

/**
 * 网关限流触发的可识别异常：并发或速率超限时立即抛出，不排队阻塞请求线程。
 *
 * <p>继承 {@link WaChatException} 并携带 {@link WaErrorCode#AI_BUSY}，
 * 既有接口层（SSE error 事件的 retryable 判定）无需改动即可识别；
 * 需要区分具体原因时可读 {@link #scope()}。
 */
public class GatewayRateLimitException extends WaChatException {

    public enum Scope {
        /** 并发在途请求数超限（全局或单租户） */
        CONCURRENCY,
        /** 时间窗口内请求速率超限 */
        RATE
    }

    private final Scope scope;

    public GatewayRateLimitException(Scope scope, String message) {
        super(WaErrorCode.AI_BUSY, message);
        this.scope = scope;
    }

    public Scope scope() {
        return scope;
    }
}
