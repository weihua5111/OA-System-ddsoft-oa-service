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

/** 组织治理域 25 条能力：6 只读（JDBC）+ 19 写（Action 网关）。 */
@Tag("local")
class OaOrgCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> READ_CODES = Set.of(
            "org.dept.query", "org.tree.query", "org.position.query",
            "org.role.query", "org.user.query", "org.user.role.query");

    private static final Set<String> WRITE_CODES = Set.of(
            "org.dept.create", "org.dept.update", "org.dept.delete",
            "org.position.create", "org.position.update", "org.position.delete",
            "org.role.create", "org.role.update", "org.role.delete", "org.role.status",
            "org.role.data-scope", "org.role.auth-user.grant", "org.role.auth-user.revoke",
            "org.user.create", "org.user.update", "org.user.delete", "org.user.status",
            "org.user.reset-password", "org.user.role.grant");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaOrgCapabilities capabilities = new OaOrgCapabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @Test
    void allTwentyFiveBeansRegisterWithExpectedReadWriteSideEffects() {
        NamedParameterJdbcTemplate jdbc = null;
        ObjectProvider<OaActionGateway> g = gatewayProvider();
        List<WaCapabilityHandler> readHandlers = List.of(
                capabilities.oaOrgDeptQuery(jdbc), capabilities.oaOrgTreeQuery(jdbc),
                capabilities.oaOrgPositionQuery(jdbc), capabilities.oaOrgRoleQuery(jdbc),
                capabilities.oaOrgUserQuery(jdbc), capabilities.oaOrgUserRoleQuery(jdbc));
        List<WaCapabilityHandler> writeHandlers = List.of(
                capabilities.oaOrgDeptCreate(g), capabilities.oaOrgDeptUpdate(g), capabilities.oaOrgDeptDelete(g),
                capabilities.oaOrgPositionCreate(g), capabilities.oaOrgPositionUpdate(g),
                capabilities.oaOrgPositionDelete(g),
                capabilities.oaOrgRoleCreate(g), capabilities.oaOrgRoleUpdate(g), capabilities.oaOrgRoleDelete(g),
                capabilities.oaOrgRoleStatus(g), capabilities.oaOrgRoleDataScope(g),
                capabilities.oaOrgRoleAuthUserGrant(g), capabilities.oaOrgRoleAuthUserRevoke(g),
                capabilities.oaOrgUserCreate(g), capabilities.oaOrgUserUpdate(g), capabilities.oaOrgUserDelete(g),
                capabilities.oaOrgUserStatus(g), capabilities.oaOrgUserResetPassword(g),
                capabilities.oaOrgUserRoleGrant(g));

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
        WaCapabilityHandler create = capabilities.oaOrgUserResetPassword(gatewayProvider());
        Map<String, Object> args = Map.of("userId", "88", "password", "YourPassword!2026");
        Map<String, Object> result = create.execute(CTX, args);

        assertEquals(Boolean.TRUE, result.get("delegated"));
        Object[] call = calls.get(0);
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals("org.user.reset-password", call[2]);
        assertNull(call[3]);
        assertEquals(args, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:org.user.reset-password:"));
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }
}
