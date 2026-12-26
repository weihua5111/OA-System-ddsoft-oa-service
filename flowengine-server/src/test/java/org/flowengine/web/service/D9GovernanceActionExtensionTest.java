package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.flowengine.system.service.D9IdentityActionPort;
import org.flowengine.system.service.D9MobileActionPort;
import org.flowengine.system.service.D9OpenPlatformActionPort;
import org.flowengine.system.service.D9PaymentActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

/** D9 治理执行扩展：4 条契约 supports、参数解析与缺省幂等键、委派真实端口、缺必填与缺端口快速失败。 */
@Tag("local")
class D9GovernanceActionExtensionTest {

    private final D9IdentityActionPort identity = mock(D9IdentityActionPort.class);
    private final D9MobileActionPort mobile = mock(D9MobileActionPort.class);
    private final D9OpenPlatformActionPort open = mock(D9OpenPlatformActionPort.class);
    private final D9PaymentActionPort payment = mock(D9PaymentActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D9GovernanceActionExtension extension() {
        return new D9GovernanceActionExtension(provider(identity), provider(mobile), provider(open),
                provider(payment));
    }

    @Test
    void supportsExactlyTheFourD9Codes() {
        D9GovernanceActionExtension ext = extension();
        String[] codes = {
                "d9-identity-federation.create",
                "d9-mobile-workbench.create",
                "d9-open-platform.create",
                "d9-payment-governance.create"};
        for (String code : codes) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("d9.other"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalArgumentException.class, () -> ext.execute("unknown", Map.of(), "t1", 1L));
    }

    @Test
    void identityCreateDelegatesLinkWithExplicitRequestKey() {
        when(identity.link(anyString(), anyString(), any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Map.of("linkId", 7));

        Map<String, Object> result = extension().execute("d9-identity-federation.create", Map.of(
                "provider", "WECOM", "externalId", "ext-1", "userId", "42",
                "challengeId", "ch-1", "code", "123456", "secret", "sec-1", "requestKey", "rk-1"), "t1", 1L);

        assertEquals(7, result.get("linkId"));
        verify(identity).link("WECOM", "ext-1", 42L, "ch-1", "123456", "sec-1", "rk-1");
    }

    @Test
    void identityCreateGeneratesRequestKeyWhenAbsent() {
        when(identity.link(anyString(), anyString(), any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Map.of("linkId", 1));

        extension().execute("d9-identity-federation.create", Map.of(
                "provider", "SMS", "externalId", "ext-2", "userId", 9L,
                "challengeId", "ch-2", "code", "000000", "secret", "sec-2"), "t1", 1L);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(identity).link(eq("SMS"), eq("ext-2"), eq(9L), eq("ch-2"), eq("000000"), eq("sec-2"),
                keyCaptor.capture());
        assertTrue(keyCaptor.getValue().startsWith("d9-d9-identity-federation.create:"), keyCaptor.getValue());
    }

    @Test
    void mobileCreateDelegatesAckSync() {
        when(mobile.ackSync(anyString(), anyString(), anyString()))
                .thenReturn(Map.of("deviceId", "dev-1", "status", "ACKED"));

        Map<String, Object> result = extension().execute("d9-mobile-workbench.create",
                Map.of("deviceId", "dev-1", "syncCursor", "cur-1", "requestKey", "rk-m"), "t1", 1L);

        assertEquals("ACKED", result.get("status"));
        verify(mobile).ackSync("dev-1", "cur-1", "rk-m");
    }

    @Test
    @SuppressWarnings("unchecked")
    void openPlatformCreateDelegatesInstallPluginWithListOrCommaScopes() {
        when(open.installPlugin(anyString(), anyString(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenReturn(Map.of("id", 3, "status", "INSTALLED"));

        extension().execute("d9-open-platform.create", Map.of(
                "pluginCode", "plug-a", "version", "1.0.0", "manifest", "{}", "signature", "sig",
                "secret", "sec", "scopes", List.of("read:object", "write:task"), "requestKey", "rk-o"), "t1", 1L);
        verify(open).installPlugin("plug-a", "1.0.0", "{}", "sig", "sec",
                List.of("read:object", "write:task"), "rk-o");

        extension().execute("d9-open-platform.create", Map.of(
                "pluginCode", "plug-b", "version", "1.0.0", "manifest", "{}", "signature", "sig",
                "secret", "sec", "scopes", "read:object, notify:webhook"), "t1", 1L);

        ArgumentCaptor<List<String>> scopesCaptor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(open).installPlugin(eq("plug-b"), eq("1.0.0"), eq("{}"), eq("sig"), eq("sec"),
                scopesCaptor.capture(), keyCaptor.capture());
        assertEquals(List.of("read:object", "notify:webhook"), scopesCaptor.getValue());
        assertTrue(keyCaptor.getValue().startsWith("d9-d9-open-platform.create:"), keyCaptor.getValue());
    }

    @Test
    void paymentCreateDelegatesCreateOrderWithAiOriginatedDefaultTrue() {
        when(payment.createOrder(anyString(), anyLong(), anyString(), anyString(), anyBoolean()))
                .thenReturn(Map.of("id", 11, "status", "CREATED", "hitlRequired", true));

        Map<String, Object> result = extension().execute("d9-payment-governance.create", Map.of(
                "orderNo", "ORD-1", "amountCents", "250", "channel", "WECHAT_PAY", "requestKey", "rk-p"), "t1", 1L);

        assertEquals(11, result.get("id"));
        verify(payment).createOrder("ORD-1", 250L, "WECHAT_PAY", "rk-p", true);

        extension().execute("d9-payment-governance.create", Map.of(
                "orderNo", "ORD-2", "amountCents", 300, "channel", "OFFLINE",
                "aiOriginated", false, "requestKey", "rk-p2"), "t1", 1L);
        verify(payment).createOrder("ORD-2", 300L, "OFFLINE", "rk-p2", false);
    }

    @Test
    void missingRequiredArgAndMissingPortFailFast() {
        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d9-mobile-workbench.create", Map.of("deviceId", "dev-1"), "t1", 1L));
        assertTrue(missing.getMessage().contains("syncCursor"), missing.getMessage());

        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d9-payment-governance.create",
                        Map.of("orderNo", "ORD-3", "amountCents", "not-number", "channel", "ALIPAY"), "t1", 1L));
        assertTrue(bad.getMessage().contains("amountCents"), bad.getMessage());

        IllegalArgumentException noScopes = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d9-open-platform.create", Map.of(
                        "pluginCode", "plug-c", "version", "1.0.0", "manifest", "{}", "signature", "sig",
                        "secret", "sec"), "t1", 1L));
        assertTrue(noScopes.getMessage().contains("scopes"), noScopes.getMessage());

        D9GovernanceActionExtension noPorts = new D9GovernanceActionExtension(
                provider(null), provider(null), provider(null), provider(null));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("d9-mobile-workbench.create",
                        Map.of("deviceId", "dev-1", "syncCursor", "cur-1"), "t1", 1L));
        assertTrue(ex.getMessage().contains("D9_PORT_UNAVAILABLE"), ex.getMessage());
    }
}
