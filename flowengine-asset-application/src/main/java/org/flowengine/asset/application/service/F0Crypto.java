package org.flowengine.asset.application.service;

import org.flowengine.common.core.exception.ServiceException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * F0 开放 API 凭据工具。为什么只存哈希：数据库泄露时不能反推出可用密钥；
 * 明文只在创建响应里返回一次，后续无法找回只能重置。
 */
public final class F0Crypto {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int SECRET_BYTES = 24;

    private F0Crypto() {
    }

    /** 生成随机密钥明文（十六进制），用于一次性返回。 */
    public static String newSecret() {
        byte[] buf = new byte[SECRET_BYTES];
        RANDOM.nextBytes(buf);
        return HexFormat.of().formatHex(buf);
    }

    /** 生成访问键：ak_{tenant}_{随机}，tenant 前缀让鉴权查询仍可带 tenant_id。 */
    public static String newAccessKey(String tenantId) {
        byte[] buf = new byte[12];
        RANDOM.nextBytes(buf);
        return "ak_" + tenantId + "_" + HexFormat.of().formatHex(buf);
    }

    /** 从访问键解析租户；格式由 newAccessKey 保证，异常键返回 null 交给调用方拒绝。 */
    public static String tenantOf(String accessKey) {
        if (accessKey == null || !accessKey.startsWith("ak_")) {
            return null;
        }
        int idx = accessKey.indexOf('_', 3);
        return idx < 0 ? null : accessKey.substring(3, idx);
    }

    public static String sha256(String value) {
        if (value == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new ServiceException("[ASSET_010] 摘要算法不可用");
        }
    }

    /** 常量时间比较，避免通过响应时间逐字节猜密钥。 */
    public static boolean safeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}
