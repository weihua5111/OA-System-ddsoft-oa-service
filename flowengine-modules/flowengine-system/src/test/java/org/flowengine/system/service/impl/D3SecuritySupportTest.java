package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D3 安全原语：密钥强度、摘要/HMAC、确认载荷规范化、只读 SQL、HTML 清洗与凭据检测单测。 */
@Tag("dev")
@Tag("local")
class D3SecuritySupportTest {

    private static final String SECRET = "test-signing-secret-key-0123456789";

    private final D3SecuritySupport security = new D3SecuritySupport(SECRET);
    private final ObjectMapper mapper = new ObjectMapper();

    private static void assertQueryForbidden(Runnable action) {
        ServiceException ex = assertThrows(ServiceException.class, action::run);
        assertTrue(ex.getMessage().contains("[D3_QUERY_SQL_FORBIDDEN]"), ex.getMessage());
    }

    @Test
    void constructorRejectsWeakSecretAndAcceptsMinimumLength() {
        IllegalStateException nullEx = assertThrows(IllegalStateException.class,
                () -> new D3SecuritySupport(null));
        assertTrue(nullEx.getMessage().contains("[D3_SECRET_WEAK]"));

        IllegalStateException emptyEx = assertThrows(IllegalStateException.class,
                () -> new D3SecuritySupport(""));
        assertTrue(emptyEx.getMessage().contains("[D3_SECRET_WEAK]"));

        IllegalStateException shortEx = assertThrows(IllegalStateException.class,
                () -> new D3SecuritySupport("123456789012345"));
        assertTrue(shortEx.getMessage().contains("[D3_SECRET_WEAK]"));

        assertNotNull(new D3SecuritySupport("0123456789abcdef"));
    }

    @Test
    void randomTokenIs64HexCharsAndUnique() {
        String first = security.randomToken();
        String second = security.randomToken();
        assertTrue(first.matches("[0-9a-f]{64}"));
        assertTrue(second.matches("[0-9a-f]{64}"));
        assertNotEquals(first, second);
    }

    @Test
    void sha256HexHandlesNullEmptyKnownInputAndMatchesMessageDigest() throws Exception {
        String emptyDigest = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        assertEquals(emptyDigest, security.sha256Hex(null));
        assertEquals(emptyDigest, security.sha256Hex(""));

        String abcDigest = security.sha256Hex("abc");
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", abcDigest);
        assertEquals(64, abcDigest.length());

        String expected = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest("abc".getBytes(StandardCharsets.UTF_8)));
        assertEquals(expected, abcDigest);
    }

    @Test
    void canonicalConfirmPayloadReturnsBlankInvalidAndNonObjectRaw() {
        assertEquals("", D3SecuritySupport.canonicalConfirmPayload(null));
        assertEquals("", D3SecuritySupport.canonicalConfirmPayload("   "));
        assertEquals("{not-json", D3SecuritySupport.canonicalConfirmPayload("  {not-json  "));
        assertEquals("[1,2]", D3SecuritySupport.canonicalConfirmPayload("[1,2]"));
        assertEquals("123", D3SecuritySupport.canonicalConfirmPayload("123"));
        assertEquals("\"hello\"", D3SecuritySupport.canonicalConfirmPayload("  \"hello\"  "));
    }

    @Test
    void canonicalConfirmPayloadRemovesTokenSortsKeysAndNormalizesTypes() {
        String raw = "{\"confirmToken\":\"tok-1\",\"b\":2,\"a\":\"x\","
                + "\"nested\":{\"z\":true,\"a\":null},"
                + "\"arr\":[3,{\"y\":\"t\",\"x\":false}],"
                + "\"f\":1.5,\"int\":12345678901234567890,\"neg\":-2}";
        String expected = "{\"a\":\"x\",\"arr\":[3,{\"x\":false,\"y\":\"t\"}],\"b\":2,"
                + "\"f\":1.5,\"int\":12345678901234567890,\"neg\":-2,"
                + "\"nested\":{\"a\":null,\"z\":true}}";
        assertEquals(expected, D3SecuritySupport.canonicalConfirmPayload(raw));

        assertEquals("{\"a\":2,\"b\":1}",
                D3SecuritySupport.canonicalConfirmPayload("{\"b\":1,\"a\":2}"));
        assertEquals(D3SecuritySupport.canonicalConfirmPayload("{\"b\":1,\"a\":2}"),
                D3SecuritySupport.canonicalConfirmPayload(
                        "  {\"a\":2,\"confirmToken\":\"tok\",\"b\":1}  "));
    }

    @Test
    void confirmDigestBindsAllFieldsAndIgnoresConfirmToken() {
        String issued = security.confirmDigest("publish", "D3FormDesign", "10", "{\"b\":1,\"a\":2}");
        String executed = security.confirmDigest("publish", "D3FormDesign", "10",
                "{\"a\":2,\"confirmToken\":\"tok\",\"b\":1}");
        assertEquals(issued, executed);
        assertTrue(issued.matches("[0-9a-f]{64}"));

        assertNotEquals(issued, security.confirmDigest("publish", "D3FormDesign", "10", "{\"a\":3,\"b\":1}"));
        assertNotEquals(issued, security.confirmDigest("publish", "D3FormDesign", "10",
                "{\"a\":2,\"b\":1,\"extra\":true}"));
        assertNotEquals(issued, security.confirmDigest("archive", "D3FormDesign", "10", "{\"a\":2,\"b\":1}"));
        assertNotEquals(issued, security.confirmDigest("publish", "OtherType", "10", "{\"a\":2,\"b\":1}"));
        assertNotEquals(issued, security.confirmDigest("publish", "D3FormDesign", "11", "{\"a\":2,\"b\":1}"));

        assertEquals(security.confirmDigest("publish", "D3FormDesign", "10", null),
                security.confirmDigest("publish", "D3FormDesign", "10", "   "));
    }

    @Test
    void signIsDeterministic64HexAndMatchesJdkHmac() throws Exception {
        String canonical = "tenant-1:form:10:2:1700000000:nonce-1";
        String sig = security.sign(canonical);
        assertEquals(sig, security.sign(canonical));
        assertTrue(sig.matches("[0-9a-f]{64}"));
        assertNotEquals(sig, security.sign(canonical + "x"));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String expected = HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        assertEquals(expected, sig);
    }

    @Test
    void constantTimeEqualsHandlesNullEqualDifferentAndLengthMismatch() {
        assertFalse(security.constantTimeEquals(null, null));
        assertFalse(security.constantTimeEquals("a", null));
        assertFalse(security.constantTimeEquals(null, "a"));
        assertTrue(security.constantTimeEquals("same", "same"));
        assertFalse(security.constantTimeEquals("same", "diff"));
        assertFalse(security.constantTimeEquals("short", "longer"));
    }

    @Test
    void callbackCanonicalJoinsAllPartsAndHandlesNullNonce() {
        assertEquals("t1:biz:10:2:1700000000:",
                security.callbackCanonical("t1", "biz", "10", "2", 1700000000L, null));
        assertEquals("t1:biz:10:2:1700000000:n1",
                security.callbackCanonical("t1", "biz", "10", "2", 1700000000L, "n1"));
    }

    @Test
    void verifyCallbackAcceptsValidRejectsTamperedExpiredAndSkewed() {
        long now = System.currentTimeMillis() / 1000;
        String nonce = "nonce-1";
        String valid = security.sign(security.callbackCanonical("t1", "biz", "10", "2", now, nonce));

        assertTrue(security.verifyCallback("t1", "biz", "10", "2", now, nonce, valid));

        String tampered = valid.substring(0, 63) + (valid.endsWith("0") ? "1" : "0");
        assertFalse(security.verifyCallback("t1", "biz", "10", "2", now, nonce, tampered));

        long expired = now - 10_000;
        String expiredSign = security.sign(security.callbackCanonical("t1", "biz", "10", "2", expired, nonce));
        assertFalse(security.verifyCallback("t1", "biz", "10", "2", expired, nonce, expiredSign));

        long future = now + 10_000;
        String futureSign = security.sign(security.callbackCanonical("t1", "biz", "10", "2", future, nonce));
        assertFalse(security.verifyCallback("t1", "biz", "10", "2", future, nonce, futureSign));
    }

    @Test
    void assertReadOnlySelectAcceptsSimpleTrailingSemicolonAndComplexJoin() {
        security.assertReadOnlySelect("select 1");
        security.assertReadOnlySelect("select 1;");
        security.assertReadOnlySelect("  select 1 ;  ");
        security.assertReadOnlySelect(
                "select a.id from t a join u b on a.id = b.id where a.x = 1 order by a.id ; ");
    }

    @Test
    void assertReadOnlySelectRejectsBlankAndOverlongSql() {
        assertQueryForbidden(() -> security.assertReadOnlySelect(null));
        assertQueryForbidden(() -> security.assertReadOnlySelect("   "));
        assertQueryForbidden(() -> security.assertReadOnlySelect("select " + "1".repeat(4000)));
    }

    @Test
    void assertReadOnlySelectRejectsMultiStatement() {
        assertQueryForbidden(() -> security.assertReadOnlySelect("select 1; select 2"));
    }

    @Test
    void assertReadOnlySelectRejectsSyntaxErrorAndNonSelectStatements() {
        assertQueryForbidden(() -> security.assertReadOnlySelect("not a sql"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("insert into t(a) values (1)"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("update t set a = 1"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("delete from t"));
    }

    @Test
    void assertReadOnlySelectRejectsCteAndSelectInto() {
        assertQueryForbidden(() -> security.assertReadOnlySelect("with x as (select 1) select * from x"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("select * into t from x"));
    }

    @Test
    void assertReadOnlySelectRejectsDangerousFunctionsAndRowLocks() {
        assertQueryForbidden(() -> security.assertReadOnlySelect("select pg_sleep(1)"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("select pg_read_file('/etc/passwd')"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("select 1 for update"));
        assertQueryForbidden(() -> security.assertReadOnlySelect("select 1 for share"));
    }

    @Test
    void sanitizeHtmlHandlesNullKeepsWhitelistAndStripsDangerousMarkup() {
        assertEquals("", security.sanitizeHtml(null));
        assertEquals("<b>ok</b>", security.sanitizeHtml("<b>ok</b>"));
        assertEquals("<b>ok</b>", security.sanitizeHtml("<script>alert(1)</script><b>ok</b>"));

        String anchor = security.sanitizeHtml(
                "<a href=\"https://example.com\" title=\"t\" onclick=\"x()\">link</a>");
        assertTrue(anchor.contains("href=\"https://example.com\""));
        assertTrue(anchor.contains("title=\"t\""));
        assertFalse(anchor.contains("onclick"));
        assertFalse(anchor.contains("javascript:"));

        String jsLink = security.sanitizeHtml("<a href=\"javascript:alert(1)\">x</a>");
        assertFalse(jsLink.contains("javascript:"));
        assertTrue(jsLink.contains("x"));

        String img = security.sanitizeHtml("<img src=x onerror=alert(1)>");
        assertFalse(img.contains("onerror"));
        assertFalse(img.contains("<img"));
    }

    @Test
    void assertNoUnsafeHtmlAllowsNullOrSafeTextAndContainers() throws Exception {
        security.assertNoUnsafeHtml(null, "D3_HTML_UNSAFE");
        security.assertNoUnsafeHtml(mapper.getNodeFactory().textNode("plain text"), "D3_HTML_UNSAFE");
        security.assertNoUnsafeHtml(mapper.getNodeFactory().textNode("<b>ok</b>"), "D3_HTML_UNSAFE");
        security.assertNoUnsafeHtml(mapper.readTree(
                "{\"title\":\"hello\",\"tags\":[\"a\",\"b\"],\"nested\":{\"n\":1,\"ok\":true,\"none\":null}}"),
                "D3_HTML_UNSAFE");
        security.assertNoUnsafeHtml(
                mapper.getNodeFactory().textNode("a&colon;b&tab;c&newline;d&sol;e&quot;f&apos;g"),
                "D3_HTML_UNSAFE");
    }

    @Test
    void assertNoUnsafeHtmlRejectsRawAndNestedDangerousPayloads() throws Exception {
        String[] rawPayloads = {
                "<script>alert(1)</script>",
                "<img src=x onerror=alert(1)>",
                "<a href=\"javascript:alert(1)\">x</a>",
                "<iframe src=\"https://evil\"></iframe>",
                "<b onclick=\"x()\">hi</b>"
        };
        for (String payload : rawPayloads) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> security.assertNoUnsafeHtml(mapper.getNodeFactory().textNode(payload), "D3_HTML_UNSAFE"),
                    payload);
            assertTrue(ex.getMessage().contains("[D3_HTML_UNSAFE]"), payload);
        }

        JsonNode nested = mapper.readTree(
                "{\"outer\":{\"inner\":[\"safe\",\"<script>alert(1)</script>\"]}}");
        ServiceException nestedEx = assertThrows(ServiceException.class,
                () -> security.assertNoUnsafeHtml(nested, "D3_HTML_UNSAFE"));
        assertTrue(nestedEx.getMessage().contains("[D3_HTML_UNSAFE]"));

        ServiceException customCode = assertThrows(ServiceException.class,
                () -> security.assertNoUnsafeHtml(
                        mapper.getNodeFactory().textNode("<script>x</script>"), "D3_CUSTOM_HTML_BLOCKED"));
        assertTrue(customCode.getMessage().contains("[D3_CUSTOM_HTML_BLOCKED]"));
    }

    @Test
    void assertNoUnsafeHtmlRejectsEntityAndUnicodeObfuscation() {
        String[] obfuscated = {
                "&#x3c;script&#x3e;alert(1)&#x3c;/script&#x3e;",
                "&#60;script&#62;alert(1)&#60;/script&#62;",
                "&lt;script&gt;alert(1)&lt;/script&gt;",
                "\\u003cscript\\u003ealert(1)\\u003c/script\\u003e",
                "&lt;scr&#x69;pt&gt;alert(1)&lt;/scr&#105;pt&gt;",
                "javascript&colon;alert(1)"
        };
        for (String payload : obfuscated) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> security.assertNoUnsafeHtml(mapper.getNodeFactory().textNode(payload), "D3_HTML_UNSAFE"),
                    payload);
            assertTrue(ex.getMessage().contains("[D3_HTML_UNSAFE]"), payload);
        }
    }

    @Test
    void containsPlaintextCredentialDetectsKnownKeysAndIgnoresOrdinaryFields() {
        assertFalse(security.containsPlaintextCredential(null));
        assertFalse(security.containsPlaintextCredential("   "));
        assertFalse(security.containsPlaintextCredential("{\"name\":\"x\",\"modelKey\":\"k\"}"));

        assertTrue(security.containsPlaintextCredential("{\"password\":\"p\"}"));
        assertTrue(security.containsPlaintextCredential("{\"passwd\":\"p\"}"));
        assertTrue(security.containsPlaintextCredential("{\"auth_token\":\"t\"}"));
        assertTrue(security.containsPlaintextCredential("{\"apiKey\":\"k\"}"));
        assertTrue(security.containsPlaintextCredential("{\"API_KEY\":\"k\"}"));
        assertTrue(security.containsPlaintextCredential("{\"secret_key\":\"s\"}"));
        assertTrue(security.containsPlaintextCredential("{\"credential\":\"c\"}"));
        assertTrue(security.containsPlaintextCredential("{\"authorization\":\"Bearer x\"}"));
        assertTrue(security.containsPlaintextCredential("{\"access_key\":\"a\"}"));
        assertTrue(security.containsPlaintextCredential("{\"private_key\":\"p\"}"));
    }
}
