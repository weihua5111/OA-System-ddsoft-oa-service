package org.flowengine.workai.domain.error;

/**
 * 对话链路统一异常（携带 {@link WaErrorCode}）。
 *
 * <p>为什么不用 {@code IllegalArgumentException}：应用层、接口层、SSE 推送三处都要按错误码
 * 决定「给前端什么引导」，靠异常类型和字符串猜码会把判断散落在各层。
 */
public class WaChatException extends RuntimeException {

    private final WaErrorCode code;

    public WaChatException(WaErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public WaChatException(WaErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public WaErrorCode code() {
        return code;
    }

    public static WaChatException providerUnconfigured() {
        // 文案单一来源在 WaErrorCode，避免同一句话两处维护；字符串逐字相同，对外输出不变。
        return new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                WaErrorCode.AI_PROVIDER_UNCONFIGURED.getMessage());
    }

    public static WaChatException busy() {
        return new WaChatException(WaErrorCode.AI_BUSY, WaErrorCode.AI_BUSY.getMessage());
    }

    public static WaChatException invalidRequest(String message) {
        return new WaChatException(WaErrorCode.AI_INVALID_REQUEST, message);
    }

    public static WaChatException aborted() {
        return new WaChatException(WaErrorCode.AI_ABORTED, WaErrorCode.AI_ABORTED.getMessage());
    }
}
