package org.flowengine.studio.domain.ai;

/**
 * Provider 调用失败，message 不得包含 API Key、Authorization 或完整上游响应。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public class AiProviderException extends RuntimeException {
    public AiProviderException(String message) {
        super(message);
    }

    public AiProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
