package org.flowengine.workai.infrastructure.persistence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 模型 API Key 的落库加密（AES-256-GCM）。密钥只来自 flowengine.workai.ai-secret
 * （环境变量 WORKAI_AI_SECRET），**已移除内置默认密钥串**。
 *
 * <p><b>未配置密钥时的策略：启动不阻断（明确降级并告警），加解密调用明确拒绝</b>：
 * <ul>
 *   <li>启动期仅记录告警、关闭加密能力，原因：本组件被持久化仓库构造注入，
 *       若在构造期直接抛异常会导致整个应用（含与 AI 无关的模块）启动失败，
 *       而 WORKAI_AI_SECRET 按约定允许缺省；</li>
 *   <li>运行期 encrypt/decrypt 遇到需要密钥的请求时抛 {@link AiSecretUnavailableException}，
 *       绝不复用内置默认串、不回落明文落库、不静默返回空；</li>
 *   <li>日志只提示「未配置」，不打印任何密钥值或密文。</li>
 * </ul>
 */
@Slf4j
@Component
public class AiSecretCipher {

    private static final String PREFIX = "enc:v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final String MISSING_SECRET_MESSAGE =
            "未配置 WORKAI_AI_SECRET，AI 凭证加解密功能已停用（不回退内置默认密钥）；请通过环境变量配置独立密钥后重启";

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public AiSecretCipher(@Value("${flowengine.workai.ai-secret:}") String secret) {
        if (secret == null || secret.isBlank()) {
            this.key = null;
            log.warn("[WorkAi] 未配置 WORKAI_AI_SECRET：AI 凭证落库加密功能已停用，不回退内置默认密钥；"
                    + "写入或读取加密凭证将明确失败");
            return;
        }
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            this.key = new SecretKeySpec(sha.digest(secret.getBytes(StandardCharsets.UTF_8)), "AES");
        } catch (Exception e) {
            throw new IllegalStateException("初始化 AI 密钥加密器失败", e);
        }
    }

    /** 是否已配置独立密钥；false 表示加密能力已关闭 */
    public boolean isConfigured() {
        return key != null;
    }

    public String encrypt(String plain) {
        if (plain == null || plain.isBlank()) {
            return null;
        }
        if (plain.startsWith(PREFIX)) {
            return plain;
        }
        SecretKeySpec current = requireKey();
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, current, new GCMParameterSpec(TAG_BITS, iv));
            byte[] body = cipher.doFinal(plain.trim().getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + body.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(body, 0, out, iv.length, body.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("API Key 加密失败", e);
        }
    }

    public String decrypt(String stored) {
        if (stored == null || stored.isBlank()) {
            return "";
        }
        if (!stored.startsWith(PREFIX)) {
            return stored;
        }
        SecretKeySpec current = requireKey();
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(all, 0, iv, 0, IV_LENGTH);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, current, new GCMParameterSpec(TAG_BITS, iv));
            byte[] plain = cipher.doFinal(all, IV_LENGTH, all.length - IV_LENGTH);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            // 只提示失败，不打印密文/密钥；保持既有「解密失败返回空」语义
            log.warn("[WorkAi] 解密 AI 凭证失败（密钥不匹配或密文损坏）");
            return "";
        }
    }

    /** 只展示首尾 4 位，长度不足 8 一律 **** */
    public String mask(String plain) {
        if (plain == null || plain.isBlank()) {
            return "";
        }
        String s = plain.trim();
        if (s.length() <= 8) {
            return "****";
        }
        return s.substring(0, 4) + "****" + s.substring(s.length() - 4);
    }

    private SecretKeySpec requireKey() {
        if (key == null) {
            throw new AiSecretUnavailableException(MISSING_SECRET_MESSAGE);
        }
        return key;
    }
}
