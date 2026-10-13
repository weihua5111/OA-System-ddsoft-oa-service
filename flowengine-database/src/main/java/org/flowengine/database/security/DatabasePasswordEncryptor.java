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

    /**
     * 20261013-chenweihua: 已废弃的硬编码默认密钥，<b>仅用于兼容存量密文</b>。
     *
     * <p>🔴 这个常量曾被直接当作加密密钥使用。密钥硬编码在代码里等于没有加密：
     * 只要 jar 包被反编译，密钥与算法一起暴露，任何人都能解密库里的连接密码。</p>
     *
     * <p>现在它的唯一用途是：配置里没给 {@code database.encrypt.key} 时，
     * 降级到旧密钥以保证<b>存量密文仍能解密</b>（换密钥会让所有已存的密码变成乱码）。
     * 生产环境必须显式配置 {@code DB_PASSWORD_KEY}，否则启动即失败（见构造器）。</p>
     *
     * @deprecated 20261013-chenweihua: 仅保留兼容能力，不要在新增代码里引用
     */
    @Deprecated
    static final String LEGACY_DEFAULT_KEY = "FlowEngine@2026";

    /**
     * 20261013-chenweihua: 未配置密钥时是否允许降级到旧默认密钥。
     *
     * <p>取值 {@code database.encrypt.allow-default-key}，默认 {@code false}：
     * 生产环境没配密钥就在启动时失败，而不是悄悄用代码里的默认密钥把服务跑起来 ——
     * 后者会让人误以为「已经加密了」，实际上一行 git log 就能拿到密钥。</p>
     */
    @org.springframework.beans.factory.annotation.Value(
            "${database.encrypt.allow-default-key:false}")
    private boolean allowDefaultKey;

    private final SymmetricCrypto aes;

    private final String activeKey;

    /**
     * 20261013-chenweihua: 生产环境缺密钥即启动失败（F6.4）。
     *
     * <p>判定逻辑：
     * <ul>
     *   <li>配置了 {@code DB_PASSWORD_KEY} → 正常使用</li>
     *   <li>没配且 {@code allow-default-key=true} → 降级到旧密钥 + 打 WARN（本地开发用）</li>
     *   <li>没配且未显式允许 → <b>抛异常，启动失败</b></li>
     * </ul></p>
     *
     * <p>为什么必须失败而不是打条日志继续跑：静默降级会让部署看起来是成功的，
     * 直到某天密钥泄露、存量密文被批量解密，才被发现「原来一直在用默认密钥」。</p>
     */
    public DatabasePasswordEncryptor(
            @Value("${database.encrypt.key:}") String key,
            @org.springframework.beans.factory.annotation.Value(
                    "${database.encrypt.allow-default-key:false}") boolean allowDefaultKey) {
        this.allowDefaultKey = allowDefaultKey;
        String effective;
        if (key != null && !key.isBlank()) {
            effective = key.trim();
        } else if (allowDefaultKey) {
            effective = LEGACY_DEFAULT_KEY;
            log.warn("[安全告警] 未配置 database.encrypt.key，已降级使用代码内置的默认密钥。"
                    + "该密钥在 jar 包里可见，等同于未加密。仅限本地开发，生产环境必须通过 "
                    + "环境变量 DB_PASSWORD_KEY 注入。");
        } else {
            throw new IllegalStateException(
                    "🔴 缺少数据库密码加密密钥：未配置 database.encrypt.key（环境变量 DB_PASSWORD_KEY）。"
                            + "出于安全考虑，服务拒绝使用代码内置的默认密钥启动。"
                            + "请通过环境变量注入密钥，例如：DB_PASSWORD_KEY=<你的密钥>；"
                            + "本地开发如需临时降级，可设置 database.encrypt.allow-default-key=true。");
        }
        this.activeKey = effective;
        byte[] keyBytes = padKey(effective);
        this.aes = new SymmetricCrypto(SymmetricAlgorithm.AES, keyBytes);
        log.info("数据库密码加密器已初始化（密钥来源: {}）",
                (key != null && !key.isBlank()) ? "环境变量/配置注入" : "代码内置默认密钥（不推荐）");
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
