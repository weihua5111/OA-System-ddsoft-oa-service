package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** D3 治理片 B 12 条能力：能力码逐字对齐契约、全部 WRITE、经网关委派。 */
@Tag("local")
class OaD3SliceBCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> CODES = Set.of(
            "d30501.save", "d30501.act",
            "d30502.save", "d30502.act",
            "d30601.save", "d30601.act",
            "d30701.save", "d30701.act",
            "d30801.save", "d30801.act",
            "d30901.save", "d30901.act");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaD3SliceBCapabilities capabilities = new OaD3SliceBCapabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @Test
    void allTwelveBeansRegisterUniqueWriteCapabilitiesMatchingContractCodes() {
        ObjectProvider<OaActionGateway> gateways = gatewayProvider();
        List<WaCapabilityHandler> handlers = List.of(
                capabilities.d30501Save(gateways), capabilities.d30501Act(gateways),
                capabilities.d30502Save(gateways), capabilities.d30502Act(gateways),
                capabilities.d30601Save(gateways), capabilities.d30601Act(gateways),
                capabilities.d30701Save(gateways), capabilities.d30701Act(gateways),
                capabilities.d30801Save(gateways), capabilities.d30801Act(gateways),
                capabilities.d30901Save(gateways), capabilities.d30901Act(gateways));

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
        WaCapabilityHandler act = capabilities.d30701Act(gatewayProvider());
        Map<String, Object> args = Map.of("id", 5, "action", "execute");
        Map<String, Object> result = act.execute(CTX, args);

        assertEquals(Boolean.TRUE, result.get("delegated"));
        Object[] call = calls.get(0);
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals("d30701.act", call[2]);
        assertNull(call[3]);
        assertEquals(args, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:d30701.act:"));
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }
}
