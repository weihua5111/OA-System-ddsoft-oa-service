package org.flowengine.studio.application.ai;

import org.flowengine.studio.domain.ai.AiHttpSupport;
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
    void masksBearerTokensQuerySecretsCookiesAndUrlUserInfo() {
        String raw = "POST https://svc-user:s3cretPw@api.example.com/v1?token=tok-query-123&page=2 failed; "
                + "password=hunter2 passwd: p@ssw0rd client_secret=cs_abcdef\n"
                + "Cookie: session=abc123; uid=9\n"
                + "Set-Cookie: sid=zzz\n"
                + "extra Bearer abcdef123456";
        String cleaned = AiHttpSupport.sanitizeMessage(raw);
        for (String secret : new String[]{"s3cretPw", "tok-query-123", "hunter2", "p@ssw0rd", "cs_abcdef",
                "abc123", "zzz", "abcdef123456"}) {
            assertFalse(cleaned.contains(secret), "敏感值不得出现在脱敏消息中: " + secret + " => " + cleaned);
        }
        assertTrue(cleaned.contains("api.example.com"), "主机名应保留便于排障: " + cleaned);
        assertTrue(cleaned.contains("page=2"), "非敏感查询参数应保留: " + cleaned);
        assertTrue(cleaned.contains("https://***:***@api.example.com"), "URL userinfo 应被掩码: " + cleaned);
        assertTrue(cleaned.contains("token=***"), "token 查询参数应被掩码: " + cleaned);
        assertTrue(cleaned.contains("password=***"), "password 参数应被掩码: " + cleaned);
        assertTrue(cleaned.contains("Bearer ***"), "Bearer 令牌应被掩码: " + cleaned);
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
        // 一律用 IP 字面量，零 DNS 依赖：域名解析被劫持到 127.0.0.1 的环境（部分网络）会假红。
        // 203.0.113.10（TEST-NET-3）公网语义、http+本机字面量是 Ollama 场景的守卫放行路径。
        assertEquals("https://203.0.113.10/v1", AiHttpSupport.normalizeBaseUrl("https://203.0.113.10/v1/", ""));
        assertEquals("http://127.0.0.1:11434", AiHttpSupport.normalizeBaseUrl("", "http://127.0.0.1:11434/"));
    }
}
