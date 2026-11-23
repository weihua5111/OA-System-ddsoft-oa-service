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
        return new WaChatException(WaErrorCode.AI_PROVIDER_UNCONFIGURED,
                "尚未配置可用的模型，请联系管理员配置模型地址、密钥与模型名称");
    }

    public static WaChatException busy() {
        return new WaChatException(WaErrorCode.AI_BUSY, "AI 服务繁忙，请稍后重试");
    }

    public static WaChatException invalidRequest(String message) {
        return new WaChatException(WaErrorCode.AI_INVALID_REQUEST, message);
    }

    public static WaChatException aborted() {
        return new WaChatException(WaErrorCode.AI_ABORTED, "已停止生成");
    }
}
