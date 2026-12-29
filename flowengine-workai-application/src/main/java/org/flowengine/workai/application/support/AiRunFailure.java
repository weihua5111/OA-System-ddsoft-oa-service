package org.flowengine.workai.application.support;

/**
 * Agent Runtime 运行期可预期失败（§8.2 / §11.3）：携带规范错误码、HTTP 语义码与 retryable，
 * 供应用服务转成 run.failed 事件顶层 code/message/retryable 或 REST 错误。
 */
public class AiRunFailure extends RuntimeException {

    private final String code;
    private final int httpCode;
    private final boolean retryable;

    public AiRunFailure(String code, String message, int httpCode, boolean retryable) {
        super(message);
        this.code = code;
        this.httpCode = httpCode;
        this.retryable = retryable;
    }

    public String code() {
        return code;
    }

    public int httpCode() {
        return httpCode;
    }

    public boolean retryable() {
        return retryable;
    }
}
