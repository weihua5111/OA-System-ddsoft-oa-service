package org.flowengine.admin.security.device;

import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 设备准入签名串的唯一权威定义（客户端与服务端不得漂移）。
 *
 * <pre>
 * canonical = METHOD + "\n" + path + "\n" + bodyHash + "\n" + ts + "\n" + challenge
 * signature = RSASSA-PSS(SHA-256, MGF1-SHA256, saltLen=32), base64url(无 padding)
 * </pre>
 *
 * <p>bodyHash = base64url(sha256(bodyBytes))，无 body 时 bodyBytes 为空数组。
 * challenge 同时承担防重放一次性令牌职责，因此不再单独设置 nonce 字段。
 */
public final class SignCanonicalizer {

    private SignCanonicalizer() {}

    /** 构造参与签名的规范化串；path 必须是 request.getRequestURI()（不含 query） */
    public static String build(String method, String path, String bodyHash, String ts, String challenge) {
        return String.join("\n",
            nullToEmpty(method).toUpperCase(java.util.Locale.ROOT),
            nullToEmpty(path),
            nullToEmpty(bodyHash),
            nullToEmpty(ts),
            nullToEmpty(challenge));
    }

    /** 计算 body 摘要，输出 base64url 且不带 padding */
    public static String bodyHash(byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(body == null ? new byte[0] : body);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 生成 32 字节随机 challenge，输出 base64url 且不带 padding */
    public static String randomChallenge() {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 公钥指纹：对 PEM 规范化后的 DER 取 SHA-256，输出大写十六进制 */
    public static String keyFingerprint(String publicKeyPem) {
        try {
            byte[] der = parsePublicKeyDer(publicKeyPem);
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(der);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02X", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("公钥格式非法", e);
        }
    }

    /** 从 PEM 提取 DER 字节；容忍前后空白与 CRLF */
    public static byte[] parsePublicKeyDer(String publicKeyPem) {
        if (!StringUtils.hasText(publicKeyPem)) throw new IllegalArgumentException("公钥为空");
        String normalized = publicKeyPem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("-----BEGIN RSA PUBLIC KEY-----", "")
            .replace("-----END RSA PUBLIC KEY-----", "")
            .replaceAll("\\s", "");
        return Base64.getDecoder().decode(normalized);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 签名串的字节编码，固定 UTF-8 */
    public static byte[] bytes(String canonical) {
        return canonical.getBytes(StandardCharsets.UTF_8);
    }
}
