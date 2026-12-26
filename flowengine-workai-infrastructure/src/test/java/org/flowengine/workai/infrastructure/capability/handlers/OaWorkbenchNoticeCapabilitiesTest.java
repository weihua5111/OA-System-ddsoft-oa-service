package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** 工作台布局与公告发布能力：能力码、读写标记、网关委派参数与缺装配保护。 */
@Tag("local")
class OaWorkbenchNoticeCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaWorkbenchNoticeCapabilities capabilities = new OaWorkbenchNoticeCapabilities();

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

    private void assertInvoke(Object[] call, String code, Map<String, Object> expectedArgs) {
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals(code, call[2]);
        assertNull(call[3]);
        assertEquals(expectedArgs, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:" + code + ":"), "requestKey=" + call[5]);
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }

    @Test
    void cardsCapabilityIsReadAndDelegatesThroughGateway() {
        WaCapabilityHandler handler = capabilities.workbenchLayoutCards(gatewayProvider());
        Map<String, Object> result = handler.execute(CTX, Map.of("scope", "all"));

        assertEquals("workbench.layout.cards", handler.code());
        assertEquals("READ", handler.sideEffect());
        assertFalse(handler.parametersSchema().isBlank());
        assertEquals(Boolean.TRUE, result.get("delegated"));
        assertInvoke(calls.get(0), "workbench.layout.cards", Map.of("scope", "all"));
    }

    @Test
    void saveAndPinCapabilitiesAreWriteAndDelegateThroughGateway() {
        WaCapabilityHandler save = capabilities.workbenchLayoutSave(gatewayProvider());
        save.execute(CTX, Map.of("viewMode", "CLASSIC", "cards", List.of(), "requestKey", "rk-1"));
        assertEquals("workbench.layout.save", save.code());
        assertEquals("WRITE", save.sideEffect());
        assertInvoke(calls.get(0), "workbench.layout.save",
                Map.of("viewMode", "CLASSIC", "cards", List.of(), "requestKey", "rk-1"));

        WaCapabilityHandler pin = capabilities.workbenchLayoutPin(gatewayProvider());
        pin.execute(CTX, Map.of("cards", List.of()));
        assertEquals("workbench.layout.pin", pin.code());
        assertEquals("WRITE", pin.sideEffect());
        assertInvoke(calls.get(1), "workbench.layout.pin", Map.of("cards", List.of()));
    }

    @Test
    void noticePublishIsWriteAndDelegatesThroughGateway() {
        WaCapabilityHandler handler = capabilities.noticePublish(gatewayProvider());
        Map<String, Object> result = handler.execute(CTX, Map.of("noticeTitle", "系统升级通知"));

        assertEquals("notice.publish", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertTrue(handler.parametersSchema().contains("\"noticeTitle\""));
        assertEquals(Boolean.TRUE, result.get("delegated"));
        assertInvoke(calls.get(0), "notice.publish", Map.of("noticeTitle", "系统升级通知"));
    }

    @Test
    void missingGatewayFailsFastInsteadOfPretendingSuccess() {
        WaCapabilityHandler handler = capabilities.noticePublish(emptyProvider());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> handler.execute(CTX, new HashMap<>(Map.of("noticeTitle", "标题"))));
        assertTrue(ex.getMessage().contains("OaActionGateway"));
    }
}
