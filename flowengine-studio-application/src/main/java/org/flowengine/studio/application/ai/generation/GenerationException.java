package org.flowengine.studio.application.ai.generation;

import java.util.List;

/**
 * 生成流水线异常：稳定错误码 + 可重试标记 + 脱敏消息。
 * <p>
 * 取消/超时/上游异常分别映射为 run 终态 CANCELLED / FAILED + errorCode，绝不落草稿。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public class GenerationException extends RuntimeException {

    private final String code;
    private final boolean retryable;

    public GenerationException(String code, String message, boolean retryable) {
        super(message);
        this.code = code;
        this.retryable = retryable;
    }

    public GenerationException(String code, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.retryable = retryable;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }

    /** 取消（客户端断开 / 显式 cancel / 线程中断 / SSE 超时）。 */
    public static final class Cancelled extends GenerationException {
        public Cancelled(String message) {
            super("CANCELLED", message == null || message.isBlank() ? "生成已取消" : message, false);
        }
    }

    /** 生成超时（整体运行超过 timeoutMs）。 */
    public static final class Timeout extends GenerationException {
        public Timeout(String message) {
            super("MODEL_TIMEOUT", message == null || message.isBlank() ? "生成超时" : message, true);
        }
    }

    /** 上游模型异常（网关不可用/限流/截断/协议失败等，由模型端口抛出）。 */
    public static final class Upstream extends GenerationException {
        public Upstream(String code, String message, boolean retryable) {
            super(code == null || code.isBlank() ? "MODEL_UPSTREAM_ERROR" : code,
                    message == null || message.isBlank() ? "模型调用失败" : message, retryable);
        }
    }

    /** 流水线内部失败（页面不可用 / 草稿创建失败等）。 */
    public static final class Failure extends GenerationException {
        public Failure(String code, String message, boolean retryable) {
            super(code, message, retryable);
        }
    }

    /** 校验失败（解析/Catalog/UI Document 校验在修复轮耗尽后仍不通过）。 */
    public static final class ValidationFailed extends GenerationException {
        private final List<GenerationValidationIssue> issues;

        public ValidationFailed(String code, String message, List<GenerationValidationIssue> issues) {
            super(code, message, false);
            this.issues = issues == null ? List.of() : List.copyOf(issues);
        }

        public List<GenerationValidationIssue> issues() {
            return issues;
        }
    }
}
