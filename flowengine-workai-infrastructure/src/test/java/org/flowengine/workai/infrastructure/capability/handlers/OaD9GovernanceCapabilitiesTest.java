package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** D9 治理域 4 条能力：能力码对齐契约、WRITE 标记、经网关委派参数与缺装配保护。 */
@Tag("local")
class OaD9GovernanceCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final List<String> CODES = List.of(
            "d9-identity-federation.create",
            "d9-mobile-workbench.create",
            "d9-open-platform.create",
            "d9-payment-governance.create");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaD9GovernanceCapabilities capabilities = new OaD9GovernanceCapabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> emptyProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> null);
    }

    private List<WaCapabilityHandler> handlers(ObjectProvider<OaActionGateway> g) {
        return List.of(
                capabilities.d9IdentityFederationCreate(g),
                capabilities.d9MobileWorkbenchCreate(g),
                capabilities.d9OpenPlatformCreate(g),
                capabilities.d9PaymentGovernanceCreate(g));
    }

    @Test
    void allFourBeansRegisterWithExpectedWriteSideEffects() {
        Map<String, String> sideEffects = new LinkedHashMap<>();
        for (WaCapabilityHandler handler : handlers(gatewayProvider())) {
            sideEffects.put(handler.code(), handler.sideEffect());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
            assertFalse(handler.description().isBlank(), handler.code());
        }
        assertEquals(new TreeSet<>(CODES), new TreeSet<>(sideEffects.keySet()));
        for (String code : CODES) {
            assertEquals("WRITE", sideEffects.get(code), code);
        }
    }

    @Test
    void executeDelegatesThroughGatewayWithKernelRequestKey() {
        Map<String, Map<String, Object>> argsByCode = new LinkedHashMap<>();
        argsByCode.put("d9-identity-federation.create", Map.of(
                "provider", "WECOM", "externalId", "ext-1", "userId", 42L,
                "challengeId", "ch-1", "code", "123456", "secret", "sec-1"));
        argsByCode.put("d9-mobile-workbench.create", Map.of("deviceId", "dev-1", "syncCursor", "cur-1"));
        argsByCode.put("d9-open-platform.create", Map.of(
                "pluginCode", "plug-a", "version", "1.0.0", "manifest", "{}",
                "signature", "sig", "secret", "sec", "scopes", List.of("read:object")));
        argsByCode.put("d9-payment-governance.create", Map.of(
                "orderNo", "ORD-1", "amountCents", 250, "channel", "ALIPAY"));

        List<WaCapabilityHandler> handlers = handlers(gatewayProvider());
        for (int i = 0; i < handlers.size(); i++) {
            WaCapabilityHandler handler = handlers.get(i);
            Map<String, Object> args = argsByCode.get(handler.code());
            Map<String, Object> result = handler.execute(CTX, args);

            assertEquals(Boolean.TRUE, result.get("delegated"), handler.code());
            assertTrue(handler.parametersSchema().contains("\"required\""), handler.code());
            Object[] call = calls.get(i);
            assertEquals(TENANT, call[0]);
            assertEquals(USER, call[1]);
            assertEquals(handler.code(), call[2]);
            assertNull(call[3]);
            assertEquals(args, call[4]);
            assertTrue(String.valueOf(call[5]).startsWith("kernel:" + handler.code() + ":"), "requestKey=" + call[5]);
            assertEquals(Boolean.TRUE, call[6]);
            assertNull(call[7]);
            assertEquals(Boolean.FALSE, call[8]);
        }
    }

    @Test
    void missingGatewayFailsFastInsteadOfPretendingSuccess() {
        for (WaCapabilityHandler handler : handlers(emptyProvider())) {
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> handler.execute(CTX, new HashMap<>()), handler.code());
            assertTrue(ex.getMessage().contains("OaActionGateway"), handler.code());
        }
    }
}
