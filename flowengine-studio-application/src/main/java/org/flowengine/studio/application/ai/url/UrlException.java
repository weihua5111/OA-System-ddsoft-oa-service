package org.flowengine.studio.application.ai.url;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取/复刻业务异常（稳定错误码 + 脱敏消息）。
 */
public class UrlException extends RuntimeException {

    private final String code;
    private final boolean retryable;

    public UrlException(String code, String message) {
        this(code, message, false);
    }

    public UrlException(String code, String message, boolean retryable) {
        super(message == null || message.isBlank() ? code : message);
        this.code = code == null || code.isBlank() ? UrlConstants.ERR_INTERNAL : code;
        this.retryable = retryable;
    }

    public UrlException(String code, String message, Throwable cause) {
        super(message == null || message.isBlank() ? code : message, cause);
        this.code = code == null || code.isBlank() ? UrlConstants.ERR_INTERNAL : code;
        this.retryable = false;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }
}
