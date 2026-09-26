package org.flowengine.studio.infrastructure.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Studio AI API Key 加密器（AES/GCM，随机 IV）。
 * <p>
 * 与数据库密码加密使用独立密钥，避免跨域复用。密钥带内置默认值、可用环境变量
 * STUDIO_AI_ENCRYPT_KEY / 配置 studio.ai.encrypt.key 覆盖，生产部署时应注入独立强密钥。
 * 采用 GCM 而非默认的 ECB，避免相同明文产生相同密文，同时具备完整性校验。
 */
@Slf4j
@Component
public class StudioAiSecretEncryptor {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec keySpec;

    public StudioAiSecretEncryptor(@Value("${studio.ai.encrypt.key:StudioAi@2026Key}") String key) {
        this.keySpec = new SecretKeySpec(sha256(key), "AES");
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return "";
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            // 密文前 12 字节存放 IV，解密时按同一布局拆出
            byte[] payload = new byte[IV_LENGTH + cipherText.length];
            System.arraycopy(iv, 0, payload, 0, IV_LENGTH);
            System.arraycopy(cipherText, 0, payload, IV_LENGTH, cipherText.length);
            return Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) {
            log.error("[StudioAI] API Key 加密失败");
            throw new IllegalStateException("API Key 加密失败", e);
        }
    }

    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            return "";
        }
        try {
            byte[] payload = Base64.getDecoder().decode(ciphertext);
            if (payload.length <= IV_LENGTH) {
                throw new IllegalArgumentException("密文长度不足");
            }
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(payload, 0, iv, 0, IV_LENGTH);
            byte[] cipherText = new byte[payload.length - IV_LENGTH];
            System.arraycopy(payload, IV_LENGTH, cipherText, 0, cipherText.length);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("[StudioAI] API Key 解密失败");
            throw new IllegalStateException("API Key 解密失败", e);
        }
    }

    /** 把任意长度的配置密钥摘要为 32 字节，满足 AES-256 的密钥长度要求 */
    private static byte[] sha256(String key) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("密钥摘要失败", e);
        }
    }
}
