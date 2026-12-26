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
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 平台治理域 10 条能力：2 只读（跨租户治理读）+ 8 写（Action 网关）。 */
@Tag("local")
class OaPlatformCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> READ_CODES = Set.of("platform.tenant.query", "platform.quota.get");

    private static final Set<String> WRITE_CODES = Set.of(
            "platform.tenant.create", "platform.tenant.update", "platform.tenant.status",
            "platform.tenant.switch", "platform.package.save", "platform.package.status",
            "platform.package.sync", "platform.quota.update");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaPlatformCapabilities capabilities = new OaPlatformCapabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @Test
    void allTenBeansRegisterWithExpectedReadWriteSideEffects() {
        NamedParameterJdbcTemplate jdbc = null;
        ObjectProvider<OaActionGateway> g = gatewayProvider();
        List<WaCapabilityHandler> readHandlers = List.of(
                capabilities.oaPlatformTenantQuery(jdbc), capabilities.oaPlatformQuotaGet(jdbc));
        List<WaCapabilityHandler> writeHandlers = List.of(
                capabilities.oaPlatformTenantCreate(g), capabilities.oaPlatformTenantUpdate(g),
                capabilities.oaPlatformTenantStatus(g), capabilities.oaPlatformTenantSwitch(g),
                capabilities.oaPlatformPackageSave(g), capabilities.oaPlatformPackageStatus(g),
                capabilities.oaPlatformPackageSync(g), capabilities.oaPlatformQuotaUpdate(g));

        Set<String> readCodes = new TreeSet<>();
        for (WaCapabilityHandler handler : readHandlers) {
            readCodes.add(handler.code());
            assertEquals("READ", handler.sideEffect(), handler.code());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
        }
        Set<String> writeCodes = new TreeSet<>();
        for (WaCapabilityHandler handler : writeHandlers) {
            writeCodes.add(handler.code());
            assertEquals("WRITE", handler.sideEffect(), handler.code());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
            assertFalse(handler.description().isBlank(), handler.code());
        }
        assertEquals(READ_CODES, readCodes);
        assertEquals(WRITE_CODES, writeCodes);
    }

    @Test
    void writeCapabilityDelegatesRawArgsThroughActionGateway() {
        WaCapabilityHandler update = capabilities.oaPlatformQuotaUpdate(gatewayProvider());
        Map<String, Object> args = Map.of("tenantId", "000000", "maxUsers", 200, "monthlyAiTokens", 5000000);
        Map<String, Object> result = update.execute(CTX, args);

        assertEquals(Boolean.TRUE, result.get("delegated"));
        Object[] call = calls.get(0);
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals("platform.quota.update", call[2]);
        assertNull(call[3]);
        assertEquals(args, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:platform.quota.update:"));
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }
}
