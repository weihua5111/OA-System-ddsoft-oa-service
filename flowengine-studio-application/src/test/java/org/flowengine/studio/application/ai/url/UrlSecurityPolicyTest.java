package org.flowengine.studio.application.ai.url;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-22 WP1 安全负例单元测试（SSRF / 协议 / 端口 / 域名 / DNS 重绑定 / 重定向逐跳 / 脱敏）：
 * 内网与环回、十进制/十六进制/八进制/简写 IPv4、IPv6 映射、userinfo、元数据主机、单标签内网主机、
 * 非 http/https 协议、DNS 解析到内网、混合公网+内网解析、DNS 重绑定二次解析、重定向跳转内网/非法协议、
 * 域名白名单与管理员内网白名单（元数据始终拒绝）、审计 URL 脱敏。
 */
@Tag("local")
class UrlSecurityPolicyTest {

    private static final String PUBLIC_IP = "93.184.216.34";
    private static final String PUBLIC_IP_V6 = "2606:2800:220:1:248:1893:25c8:1946";

    private static UrlSettings settings() {
        return UrlTestSupport.defaultSettings();
    }

    private static UrlSecurityPolicy policy(Function<String, List<String>> resolver) {
        return new UrlSecurityPolicy(settings(), host -> {
            List<String> out = resolver.apply(host);
            if (out == null) {
                throw new UnknownHostException(host);
            }
            return out;
        });
    }

    private static UrlSecurityPolicy publicDns(UrlSettings settings) {
        return new UrlSecurityPolicy(settings, host -> List.of(PUBLIC_IP));
    }

    private static UrlException reject(UrlSecurityPolicy policy, String url) {
        return assertThrows(UrlException.class, () -> policy.validate(url), "应拒绝: " + url);
    }

    private static void assertCode(String expected, UrlException e) {
        assertEquals(expected, e.code(), () -> "错误码不符，实际=" + e.code() + " 消息=" + e.getMessage());
    }

    @Test
    void allowsPublicHttpsAndReturnsResolvedAddresses() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP, PUBLIC_IP_V6));

        UrlSecurityPolicy.Target target = policy.validate("https://example.com/page?q=1");

        assertEquals("https", target.scheme());
        assertEquals("example.com", target.host());
        assertEquals(443, target.port());
        assertEquals(2, target.resolvedAddresses().size());
        assertTrue(target.resolvedAddresses().contains(PUBLIC_IP));
        assertFalse(target.internalAllowed());
    }

    @Test
    void rejectsPrivateLoopbackLinkLocalAndMetadataIpv4Literals() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        List<String> blocked = List.of(
                "http://127.0.0.1/",
                "http://127.255.255.254/",
                "http://10.0.0.1/",
                "http://10.255.255.1/",
                "http://172.16.0.1/",
                "http://172.31.255.255/",
                "http://192.168.0.1/",
                "http://192.168.255.254/",
                "http://169.254.169.254/latest/meta-data/",
                "http://169.254.0.1/",
                "http://0.0.0.0/",
                "http://100.64.0.1/",
                "http://100.100.100.200/",
                "http://198.18.0.1/",
                "http://224.0.0.1/",
                "http://255.255.255.255/");
        for (String url : blocked) {
            UrlException e = reject(policy, url);
            assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, e);
        }
    }

    @Test
    void rejectsDecimalHexOctalAndShorthandIpv4Evasion() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        Map<String, String> cases = Map.of(
                "http://2130706433/", "127.0.0.1",
                "http://0x7f000001/", "127.0.0.1",
                "http://0177.0.0.1/", "127.0.0.1",
                "http://127.1/", "127.0.0.1",
                "http://0xa9fea9fe/", "169.254.169.254",
                "http://2852039166/", "169.254.169.254",
                "http://3232235777/", "192.168.1.1");
        for (Map.Entry<String, String> entry : cases.entrySet()) {
            UrlException e = reject(policy, entry.getKey());
            assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, e);
            assertEquals(entry.getValue(), UrlSecurityPolicy.parseIpv4NumericHost(
                    entry.getKey().substring("http://".length(), entry.getKey().length() - 1)));
        }
        assertEquals("127.0.0.1", UrlSecurityPolicy.resolveIpLiteral("0177.0.0.1", false));
        assertEquals("169.254.169.254", UrlSecurityPolicy.resolveIpLiteral("0xa9fea9fe", false));
        assertEquals("127.0.0.1", UrlSecurityPolicy.resolveIpLiteral("127.1", false));
        // 非法数值写法（超出 IPv4 范围 / 畸形八进制）直接拒绝
        assertCode(UrlConstants.ERR_INVALID_HOST, reject(policy, "http://4294967296/"));
        assertCode(UrlConstants.ERR_INVALID_HOST, reject(policy, "http://09.0.0.1/"));
    }

    @Test
    void rejectsIpv6LoopbackMappedUniqueLocalLinkLocalAndAwsMetadata() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        List<String> blocked = List.of(
                "http://[::1]/",
                "http://[::]/",
                "http://[::ffff:127.0.0.1]/",
                "http://[::ffff:10.0.0.1]/",
                "http://[::ffff:169.254.169.254]/",
                "http://[fc00::1]/",
                "http://[fd12:3456:789a::1]/",
                "http://[fe80::1]/",
                "http://[fd00:ec2::254]/",
                "http://[ff02::1]/");
        for (String url : blocked) {
            UrlException e = reject(policy, url);
            assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, e);
        }
    }

    @Test
    void rejectsLocalhostReservedSuffixMetadataHostsAndSingleLabelHosts() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        for (String url : List.of(
                "http://localhost/",
                "http://LOCALHOST:80/admin",
                "http://app.localhost/",
                "http://printer.local/",
                "http://metadata.google.internal/computeMetadata/v1/",
                "http://metadata/",
                "http://instance-data/",
                "http://metadata.azure.internal/")) {
            assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(policy, url));
        }
        assertCode(UrlConstants.ERR_HOST_NOT_PUBLIC, reject(policy, "http://intranet/"));
        assertCode(UrlConstants.ERR_HOST_NOT_PUBLIC, reject(policy, "http://db-server/"));
    }

    @Test
    void rejectsUserInfoCredentialsInUrl() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        assertCode(UrlConstants.ERR_USERINFO_NOT_ALLOWED, reject(policy, "https://user:pass@example.com/"));
        assertCode(UrlConstants.ERR_USERINFO_NOT_ALLOWED, reject(policy, "https://example.com@evil.example.com/"));
        assertCode(UrlConstants.ERR_USERINFO_NOT_ALLOWED, reject(policy, "https://token@example.com/path"));
    }

    @Test
    void rejectsNonHttpSchemes() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        assertCode(UrlConstants.ERR_SCHEME_NOT_ALLOWED, reject(policy, "file:///etc/passwd"));
        assertCode(UrlConstants.ERR_SCHEME_NOT_ALLOWED, reject(policy, "gopher://example.com/"));
        assertCode(UrlConstants.ERR_SCHEME_NOT_ALLOWED, reject(policy, "ftp://example.com/"));
        assertCode(UrlConstants.ERR_SCHEME_NOT_ALLOWED, reject(policy, "ws://example.com/"));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, "javascript:alert(1)"));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, "data:text/html,<h1>x</h1>"));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, "/relative/path"));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, ""));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, "http://exa mple.com/"));
        assertCode(UrlConstants.ERR_INVALID_URL, reject(policy, "https://example.com/" + "a".repeat(2100)));
    }

    @Test
    void rejectsPortsOutsideAllowlist() {
        UrlSettings settings = settings();
        UrlSecurityPolicy policy = publicDns(settings);
        assertCode(UrlConstants.ERR_PORT_NOT_ALLOWED, reject(policy, "http://example.com:8080/"));
        assertCode(UrlConstants.ERR_PORT_NOT_ALLOWED, reject(policy, "http://example.com:6379/"));
        assertCode(UrlConstants.ERR_PORT_NOT_ALLOWED, reject(policy, "https://example.com:8443/"));
        assertNotNull(policy.validate("http://example.com:80/"));
        assertNotNull(policy.validate("https://example.com:443/"));

        settings.setAllowedPorts("80,443,8443");
        assertNotNull(policy.validate("https://example.com:8443/"));
        assertCode(UrlConstants.ERR_PORT_NOT_ALLOWED, reject(policy, "http://example.com:9000/"));
    }

    @Test
    void dnsResolvingToPrivateOrMixedAddressesIsBlocked() {
        UrlSecurityPolicy privateDns = policy(host -> List.of("10.1.2.3"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(privateDns, "https://intranet.example.com/"));

        UrlSecurityPolicy loopbackDns = policy(host -> List.of("127.0.0.1"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(loopbackDns, "https://loop.example.com/"));

        UrlSecurityPolicy mixedDns = policy(host -> List.of(PUBLIC_IP, "192.168.10.20"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(mixedDns, "https://mixed.example.com/"));

        UrlSecurityPolicy mappedDns = policy(host -> List.of("::ffff:169.254.169.254"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(mappedDns, "https://mapped.example.com/"));

        UrlSecurityPolicy metadataDns = policy(host -> List.of("100.100.100.200"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(metadataDns, "https://meta.example.com/"));
    }

    @Test
    void dnsFailureIsReportedAndRetryable() {
        UrlSecurityPolicy failing = policy(host -> null);
        UrlException e = reject(failing, "https://nx.example.com/");
        assertCode(UrlConstants.ERR_DNS_FAILED, e);
        assertTrue(e.retryable());

        UrlSecurityPolicy empty = policy(host -> new ArrayList<>());
        assertCode(UrlConstants.ERR_DNS_FAILED, reject(empty, "https://empty.example.com/"));
    }

    @Test
    void dnsRebindingSecondResolutionToPrivateIsBlocked() {
        AtomicInteger calls = new AtomicInteger();
        UrlSecurityPolicy policy = policy(host -> calls.getAndIncrement() == 0
                ? List.of(PUBLIC_IP) : List.of("127.0.0.1"));

        // 首次解析为公网：校验通过
        UrlSecurityPolicy.Target first = policy.validate("https://rebind.example.com/page");
        assertEquals(List.of(PUBLIC_IP), first.resolvedAddresses());
        // 模拟 TTL 过期后二次解析被重绑定到内网：再次校验必须拦截（worker 侧同样把校验后的 IP 固定用于连接）
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(policy, "https://rebind.example.com/page"));
        assertEquals(2, calls.get());
    }

    @Test
    void redirectsAreValidatedHopByHop() {
        UrlSecurityPolicy policy = policy(host -> List.of(PUBLIC_IP));
        UrlSecurityPolicy.Target start = policy.validate("https://example.com/start");

        UrlSecurityPolicy.Target next = policy.validateRedirect(start, "/next?x=1");
        assertEquals("https://example.com/next?x=1", next.normalizedUrl());
        assertNotNull(policy.validateRedirect(start, "https://other.example.com/final"));

        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                assertThrows(UrlException.class, () -> policy.validateRedirect(start, "http://127.0.0.1/admin")));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS,
                assertThrows(UrlException.class, () -> policy.validateRedirect(start, "http://169.254.169.254/latest/meta-data/")));
        assertCode(UrlConstants.ERR_SCHEME_NOT_ALLOWED,
                assertThrows(UrlException.class, () -> policy.validateRedirect(start, "file:///etc/passwd")));
        assertCode(UrlConstants.ERR_PORT_NOT_ALLOWED,
                assertThrows(UrlException.class, () -> policy.validateRedirect(start, "https://example.com:8443/x")));
        assertCode(UrlConstants.ERR_USERINFO_NOT_ALLOWED,
                assertThrows(UrlException.class, () -> policy.validateRedirect(start, "https://u:p@example.com/")));
    }

    @Test
    void domainAllowlistRestrictsHostsWhenConfigured() {
        UrlSettings settings = settings();
        settings.setAllowedDomains("allowed.example.com,*.trusted.test");
        UrlSecurityPolicy policy = publicDns(settings);

        assertNotNull(policy.validate("https://allowed.example.com/page"));
        assertNotNull(policy.validate("https://trusted.test/"));
        assertNotNull(policy.validate("https://sub.trusted.test/page"));
        assertCode(UrlConstants.ERR_DOMAIN_NOT_ALLOWED, reject(policy, "https://evil.example.com/"));
        assertCode(UrlConstants.ERR_DOMAIN_NOT_ALLOWED, reject(policy, "https://nottrusted.test/"));
        assertCode(UrlConstants.ERR_DOMAIN_NOT_ALLOWED, reject(policy, "https://allowed.example.com.evil.com/"));
    }

    @Test
    void internalAllowlistOnlyAllowsConfiguredHostsAndNeverMetadata() {
        UrlSettings settings = settings();
        settings.setInternalAllowlist("127.0.0.1,internal.example.test");
        UrlSecurityPolicy policy = new UrlSecurityPolicy(settings, host -> {
            if ("internal.example.test".equals(host)) {
                return List.of("10.0.0.5");
            }
            return List.of(PUBLIC_IP);
        });

        UrlSecurityPolicy.Target loopback = policy.validate("http://127.0.0.1:80/page");
        assertTrue(loopback.internalAllowed());
        assertEquals(List.of("127.0.0.1"), loopback.resolvedAddresses());

        UrlSecurityPolicy.Target internal = policy.validate("http://internal.example.test/page");
        assertTrue(internal.internalAllowed());
        assertEquals(List.of("10.0.0.5"), internal.resolvedAddresses());

        // 不在白名单的内网地址仍被拒绝
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(policy, "http://10.0.0.6/"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(policy, "http://192.168.1.1/"));

        // 即使管理员把元数据地址写入白名单，元数据/链路本地地址仍始终拒绝
        settings.setInternalAllowlist("169.254.169.254,metadata.google.internal");
        UrlSecurityPolicy metaPolicy = publicDns(settings);
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(metaPolicy, "http://169.254.169.254/latest/meta-data/"));
        assertCode(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, reject(metaPolicy, "http://metadata.google.internal/"));
    }

    @Test
    void defaultInternalAllowlistIsEmptyAndConfigViewNeverLeaksHosts() {
        UrlSettings settings = settings();
        assertTrue(settings.internalAllowlistEntries().isEmpty());
        assertFalse(settings.isInternalAllowlistConfigured());

        UrlPolicyService policyService = new UrlPolicyService(settings);
        Map<String, Object> config = policyService.config("tenant-a");
        assertEquals(true, config.get("enabled"));
        assertEquals(false, config.get("internalAllowlistConfigured"));
        assertEquals(true, config.get("readOnly"));
        assertEquals(true, config.get("noCredentialFill"));
        assertEquals(true, config.get("noExternalHotlink"));
        assertEquals(List.of("GET"), config.get("methodsAllowed"));
        assertEquals(Set.of("http", "https"), Set.copyOf((List<?>) config.get("allowedSchemes")));

        settings.setInternalAllowlist("secret-internal.corp");
        Map<String, Object> configured = new UrlPolicyService(settings).config("tenant-a");
        assertEquals(true, configured.get("internalAllowlistConfigured"));
        assertFalse(configured.toString().contains("secret-internal.corp"), "配置视图不得回显内网主机名清单");
    }

    @Test
    void tenantSwitchDisablesUrlFeature() {
        UrlSettings settings = settings();
        settings.setDisabledTenants("tenant-blocked");
        UrlPolicyService policyService = new UrlPolicyService(settings);
        assertEquals(false, policyService.config("tenant-blocked").get("enabled"));
        assertEquals(true, policyService.config("tenant-ok").get("enabled"));
        UrlException e = assertThrows(UrlException.class, () -> policyService.requireTenantEnabled("TENANT-BLOCKED"));
        assertCode(UrlConstants.ERR_TENANT_DISABLED, e);

        settings.setEnabled(false);
        assertCode(UrlConstants.ERR_TENANT_DISABLED,
                assertThrows(UrlException.class, () -> policyService.requireTenantEnabled("tenant-ok")));
    }

    @Test
    void sanitizeUrlForAuditStripsQueryFragmentAndUserInfo() {
        String sanitized = UrlSecurityPolicy.sanitizeUrlForAudit(
                "https://user:pass@example.com/path/to/page?token=secret123&x=1#section");
        assertEquals("https://example.com/path/to/page", sanitized);
        assertFalse(sanitized.contains("secret"));
        assertFalse(sanitized.contains("pass"));
        assertFalse(sanitized.contains("?"));
        assertEquals("https://example.com/", UrlSecurityPolicy.sanitizeUrlForAudit("https://example.com"));
        assertEquals(200, UrlSecurityPolicy.sanitizeUrlForAudit("https://example.com/" + "a".repeat(400)).length());
        assertEquals(64, UrlSecurityPolicy.sha256Hex("abc").length());
        assertEquals(UrlSecurityPolicy.sha256Hex("abc"), UrlSecurityPolicy.sha256Hex("abc"));
    }
}
