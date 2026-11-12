package org.flowengine.studio.application.ai;

import org.flowengine.studio.infrastructure.ai.AiHttpSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 上游错误脱敏与 URL 规范化单测。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Tag("dev")
@Tag("local")
class AiHttpSupportTest {

    @Test
    void sanitizesApiKeyInMessage() {
        String raw = "401 Unauthorized Authorization: Bearer sk-abcdefghijklmnop";
        String cleaned = AiHttpSupport.sanitizeMessage(raw);
        assertFalse(cleaned.contains("sk-abcdefghijklmnop"));
        assertTrue(cleaned.contains("Authorization: Bearer sk-***") || cleaned.contains("Authorization: ***"));
    }

    @Test
    void truncatesLongMessage() {
        String longText = "x".repeat(300);
        String truncated = AiHttpSupport.truncate(longText, 240);
        assertEquals(243, truncated.length());
        assertTrue(truncated.endsWith("..."));
    }

    @Test
    void normalizesBaseUrlTrailingSlash() {
        assertEquals("https://api.openai.com/v1", AiHttpSupport.normalizeBaseUrl("https://api.openai.com/v1/", ""));
        // SSRF 守卫（20261018）要求主机可 DNS 解析，fallback 用真实公网域名
        assertEquals("https://example.com", AiHttpSupport.normalizeBaseUrl("", "https://example.com/"));
    }
}
