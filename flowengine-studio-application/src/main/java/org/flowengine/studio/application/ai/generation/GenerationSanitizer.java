package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.AiHttpSupport;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 生成链路脱敏工具：提示词/引用只落摘要，错误消息移除密钥样式片段，日志与摘要不保存原文。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public final class GenerationSanitizer {

    private GenerationSanitizer() {
    }

    public static String clip(String value, int max) {
        if (value == null) {
            return null;
        }
        if (max <= 0) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    public static String sha256Hex(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((raw == null ? "" : raw).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return "0".repeat(64);
        }
    }

    /** 复用既有上游错误脱敏口径（移除 apiKey/Authorization/sk-* 片段并截断），不含密钥原文。 */
    public static String sanitizeMessage(String message) {
        return AiHttpSupport.sanitizeMessage(message);
    }

    /** 引用脱敏：URL 只落 sha256 摘要前缀，受管资产 id 原样截断到 128。 */
    public static String digestReference(String referenceRef) {
        if (referenceRef == null) {
            return null;
        }
        String trimmed = referenceRef.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return "sha256:" + sha256Hex(trimmed).substring(0, 32);
        }
        return clip(trimmed, 128);
    }
}
