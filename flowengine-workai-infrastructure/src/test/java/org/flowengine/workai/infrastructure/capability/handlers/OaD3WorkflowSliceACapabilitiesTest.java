package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** D3 治理片 A 15 条能力：能力码逐字对齐契约、全部 WRITE、经网关委派、缺装配快速失败。 */
@Tag("local")
class OaD3WorkflowSliceACapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> CODES = Set.of(
            "d30101.save", "d30101.publish",
            "d30102.start", "d30102.decide", "d30102.transfer",
            "d30103.save", "d30103.act",
            "d30201.save", "d30201.act",
            "d30202.save", "d30202.act",
            "d30301.save", "d30301.act",
            "d30401.save", "d30401.act");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaD3WorkflowSliceACapabilities capabilities = new OaD3WorkflowSliceACapabilities();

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

    @Test
    void allFifteenBeansRegisterUniqueWriteCapabilitiesMatchingContractCodes() {
        ObjectProvider<OaActionGateway> gateways = gatewayProvider();
        List<WaCapabilityHandler> handlers = List.of(
                capabilities.d30101Save(gateways), capabilities.d30101Publish(gateways),
                capabilities.d30102Start(gateways), capabilities.d30102Decide(gateways),
                capabilities.d30102Transfer(gateways),
                capabilities.d30103Save(gateways), capabilities.d30103Act(gateways),
                capabilities.d30201Save(gateways), capabilities.d30201Act(gateways),
                capabilities.d30202Save(gateways), capabilities.d30202Act(gateways),
                capabilities.d30301Save(gateways), capabilities.d30301Act(gateways),
                capabilities.d30401Save(gateways), capabilities.d30401Act(gateways));

        Set<String> codes = new TreeSet<>();
        for (WaCapabilityHandler handler : handlers) {
            codes.add(handler.code());
            assertEquals("WRITE", handler.sideEffect(), handler.code());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
            assertFalse(handler.description().isBlank(), handler.code());
        }
        assertEquals(CODES, codes);
    }

    @Test
    void executeDelegatesWithActionCodeAndKernelRequestKey() {
        WaCapabilityHandler decide = capabilities.d30102Decide(gatewayProvider());
        Map<String, Object> args = Map.of("id", 12, "decision", "REJECT", "comment", "材料不全");
        Map<String, Object> result = decide.execute(CTX, args);

        assertEquals(Boolean.TRUE, result.get("delegated"));
        Object[] call = calls.get(0);
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals("d30102.decide", call[2]);
        assertNull(call[3]);
        assertEquals(args, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:d30102.decide:"));
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }

    @Test
    void allFifteenHandlersDelegateThroughGatewayWithEmptyArgsFallback() {
        ObjectProvider<OaActionGateway> gateways = gatewayProvider();
        List<WaCapabilityHandler> handlers = List.of(
                capabilities.d30101Save(gateways), capabilities.d30101Publish(gateways),
                capabilities.d30102Start(gateways), capabilities.d30102Decide(gateways),
                capabilities.d30102Transfer(gateways),
                capabilities.d30103Save(gateways), capabilities.d30103Act(gateways),
                capabilities.d30201Save(gateways), capabilities.d30201Act(gateways),
                capabilities.d30202Save(gateways), capabilities.d30202Act(gateways),
                capabilities.d30301Save(gateways), capabilities.d30301Act(gateways),
                capabilities.d30401Save(gateways), capabilities.d30401Act(gateways));

        for (WaCapabilityHandler handler : handlers) {
            calls.clear();
            Map<String, Object> result = handler.execute(CTX, null);
            assertEquals(Boolean.TRUE, result.get("delegated"), handler.code());
            assertEquals(1, calls.size(), handler.code());
            Object[] call = calls.get(0);
            assertEquals(handler.code(), call[2], handler.code());
            assertTrue(String.valueOf(call[5]).startsWith("kernel:" + handler.code() + ":"), handler.code());
            assertEquals(Map.of(), call[4], handler.code());
            assertEquals(Boolean.FALSE, call[8], handler.code());
        }
    }

    @Test
    void missingGatewayFailsFast() {
        WaCapabilityHandler save = capabilities.d30101Save(emptyProvider());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> save.execute(CTX, Map.of("modelJson", "{}")));
        assertTrue(ex.getMessage().contains("OaActionGateway"));
    }
}
