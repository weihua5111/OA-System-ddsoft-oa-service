package org.flowengine.workai.infrastructure.persistence;

/**
 * 未配置 WORKAI_AI_SECRET 时执行凭证加解密明确抛出的可识别异常。
 * 不回退内置默认密钥、不静默明文落库；消息与堆栈均不包含任何密钥值。
 */
public class AiSecretUnavailableException extends IllegalStateException {

    public AiSecretUnavailableException(String message) {
        super(message);
    }
}
