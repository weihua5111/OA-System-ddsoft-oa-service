package org.flowengine.database.security;

import cn.hutool.crypto.symmetric.SymmetricAlgorithm;
import cn.hutool.crypto.symmetric.SymmetricCrypto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * 数据库密码加密器
 *
 * <p>使用AES对称加密算法对数据库密码进行加密存储。
 * 密钥从配置中读取，确保密码不会以明文形式存储在数据库中。
 *
 * @author 陈伟华
 */
@Slf4j
@Component
public class DatabasePasswordEncryptor {

    // 默认密钥（实际使用时应在配置文件中配置）
    private static final String DEFAULT_KEY = "FlowEngine@2026";

    private final SymmetricCrypto aes;

    public DatabasePasswordEncryptor() {
        // 使用默认密钥初始化（生产环境应从配置读取）
        this(DEFAULT_KEY);
    }

    public DatabasePasswordEncryptor(@Value("${database.encrypt.key:FlowEngine@2026}") String key) {
        byte[] keyBytes = padKey(key);
        this.aes = new SymmetricCrypto(SymmetricAlgorithm.AES, keyBytes);
    }

    /**
     * 加密密码
     *
     * @param plaintext 明文密码
     * @return 加密后的密码(Base64编码)
     */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return plaintext;
        }
        try {
            byte[] encrypted = aes.encrypt(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encrypted);
        } catch (Exception e) {
            log.error("密码加密失败", e);
            throw new RuntimeException("密码加密失败", e);
        }
    }

    /**
     * 解密密码
     *
     * @param ciphertext 加密密码(Base64编码)
     * @return 明文密码
     */
    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            return ciphertext;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(ciphertext);
            byte[] decrypted = aes.decrypt(decoded);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("密码解密失败", e);
            throw new RuntimeException("密码解密失败", e);
        }
    }

    /**
     * 验证密码是否匹配
     *
     * @param plaintext    明文密码
     * @param ciphertext   加密密码
     * @return 是否匹配
     */
    public boolean verify(String plaintext, String ciphertext) {
        if (plaintext == null || ciphertext == null) {
            return false;
        }
        try {
            String decrypted = decrypt(ciphertext);
            return plaintext.equals(decrypted);
        } catch (Exception e) {
            log.error("密码验证失败", e);
            return false;
        }
    }

    /**
     * 检查密码是否已加密
     *
     * @param password 密码
     * @return 是否已加密
     */
    public boolean isEncrypted(String password) {
        if (password == null || password.isBlank()) {
            return false;
        }
        try {
            Base64.getDecoder().decode(password);
            // 尝试解密，如果成功则说明已加密
            decrypt(password);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 密钥填充（确保密钥长度为16/24/32字节）
     */
    private byte[] padKey(String key) {
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        int length = 16; // 默认使用128位 AES
        if (keyBytes.length >= 32) {
            length = 32; // 256位
        } else if (keyBytes.length >= 24) {
            length = 24; // 192位
        }

        byte[] paddedKey = new byte[length];
        System.arraycopy(keyBytes, 0, paddedKey, 0, Math.min(keyBytes.length, length));
        return paddedKey;
    }

    /**
     * 生成随机密钥（用于初始化）
     */
    public static String generateKey() {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(128);
            SecretKey secretKey = keyGenerator.generateKey();
            return Base64.getEncoder().encodeToString(secretKey.getEncoded());
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("密钥生成失败", e);
        }
    }
}
