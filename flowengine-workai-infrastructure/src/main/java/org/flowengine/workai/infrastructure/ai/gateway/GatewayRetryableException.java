package org.flowengine.workai.infrastructure.ai.gateway;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;

/**
 * 可重试失败（内部信号）：连接失败、HTTP 429、HTTP 5xx。
 *
 * <p>只应由协议适配器在「还没开始向调用方吐流」之前抛出；一旦 SSE 已经开始消费，
 * 中途失败不能重试（会重复回调增量），应直接抛 {@link WaChatException}。
 * 消息在创建前已经过脱敏，不携带请求头与密钥。
 */
public class GatewayRetryableException extends RuntimeException {

    private final int statusCode;
    private final long retryAfterMs;

    public GatewayRetryableException(String message, int statusCode, long retryAfterMs, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.retryAfterMs = retryAfterMs > 0 ? retryAfterMs : 0L;
    }

    public static GatewayRetryableException connectionFailure(String message, Throwable cause) {
        return new GatewayRetryableException(message, 0, 0L, cause);
    }

    public static GatewayRetryableException retryableStatus(int statusCode, String message, long retryAfterMs) {
        return new GatewayRetryableException(message, statusCode, retryAfterMs, null);
    }

    public int statusCode() {
        return statusCode;
    }

    public long retryAfterMs() {
        return retryAfterMs;
    }

    /** 重试耗尽后对外抛出的终态异常：统一归为上游错误，保留脱敏后的消息 */
    public WaChatException toTerminalException() {
        return new WaChatException(WaErrorCode.AI_UPSTREAM_ERROR, getMessage(), this);
    }
}
