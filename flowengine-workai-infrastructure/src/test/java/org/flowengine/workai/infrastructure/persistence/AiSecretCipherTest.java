package org.flowengine.workai.infrastructure.persistence;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 凭证加密单元测试：未配置 WORKAI_AI_SECRET 时明确拒绝且绝不使用内置默认串；
 * 配置密钥后可正常往返；错误信息不泄露密钥值。
 */
@Tag("local")
class AiSecretCipherTest {

    @Test
    void 未配置密钥时明确拒绝加解密且不回退内置默认串() {
        AiSecretCipher cipher = new AiSecretCipher("");
        assertFalse(cipher.isConfigured());

        AiSecretUnavailableException encryptError = assertThrows(AiSecretUnavailableException.class,
                () -> cipher.encrypt("unit-test-dummy-key"));
        assertTrue(encryptError.getMessage().contains("WORKAI_AI_SECRET"));
        assertFalse(encryptError.getMessage().contains("flowengine-workai-default-secret"),
                "不得再出现内置默认密钥串路径");
        assertFalse(encryptError.getMessage().contains("unit-test-dummy-key"));

        AiSecretUnavailableException decryptError = assertThrows(AiSecretUnavailableException.class,
                () -> cipher.decrypt("enc:v1:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"));
        assertTrue(decryptError.getMessage().contains("WORKAI_AI_SECRET"));
        assertFalse(decryptError.getMessage().contains("flowengine-workai-default-secret"));

        // 无需密钥的既有边界语义保持不变
        assertNull(cipher.encrypt("   "));
        assertEquals("", cipher.decrypt(""));
        assertEquals("legacy-plain-value", cipher.decrypt("legacy-plain-value"));
    }

    @Test
    void 配置密钥后可正常加解密且结果不含明文() {
        AiSecretCipher cipher = new AiSecretCipher("unit-test-only-secret");
        assertTrue(cipher.isConfigured());

        String plain = "sk-unit-test-dummy";
        String encrypted = cipher.encrypt(plain);
        assertTrue(encrypted.startsWith("enc:v1:"));
        assertFalse(encrypted.contains(plain));
        assertEquals(plain, cipher.decrypt(encrypted));
    }

    @Test
    void 不同密钥无法解密旧密文() {
        AiSecretCipher writer = new AiSecretCipher("unit-test-secret-a");
        AiSecretCipher reader = new AiSecretCipher("unit-test-secret-b");
        String encrypted = writer.encrypt("some-dummy-value");
        assertEquals("", reader.decrypt(encrypted), "保持既有解密失败返回空串语义");
    }
}
