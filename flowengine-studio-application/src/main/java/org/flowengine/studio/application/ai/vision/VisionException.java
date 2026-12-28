package org.flowengine.studio.application.ai.vision;

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉复刻业务异常（稳定错误码 + 脱敏消息）。
 */
public class VisionException extends RuntimeException {

    private final String code;
    private final boolean retryable;

    public VisionException(String code, String message) {
        this(code, message, false);
    }

    public VisionException(String code, String message, boolean retryable) {
        super(message == null || message.isBlank() ? code : message);
        this.code = code == null || code.isBlank() ? VisionConstants.ERR_INTERNAL : code;
        this.retryable = retryable;
    }

    public VisionException(String code, String message, Throwable cause) {
        super(message == null || message.isBlank() ? code : message, cause);
        this.code = code == null || code.isBlank() ? VisionConstants.ERR_INTERNAL : code;
        this.retryable = false;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }
}
