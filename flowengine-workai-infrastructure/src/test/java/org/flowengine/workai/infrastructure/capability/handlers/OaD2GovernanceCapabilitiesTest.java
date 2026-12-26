package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import org.springframework.context.annotation.Bean;

/** D2 协同办公域 22 条能力：能力码对齐契约、读写标记、Schema required、经网关委派。 */
@Tag("local")
class OaD2GovernanceCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> READ_CODES = Set.of(
            "d2202.query", "d2203.query", "d2204.query", "d2205.query", "d2206.query",
            "d2207.query", "d2208.query", "d2209.query", "d2210.query", "d2211.query", "d2212.query");

    private static final Set<String> ALL_CODES = Set.of(
            "d2202.query", "d2202.save", "d2203.query", "d2203.save",
            "d2204.query", "d2204.save", "d2205.query", "d2205.save",
            "d2206.query", "d2206.save", "d2207.query", "d2207.save",
            "d2208.query", "d2208.save", "d2209.query", "d2209.save",
            "d2210.query", "d2210.save", "d2211.query", "d2211.save",
            "d2212.query", "d2212.save");

    private static final Map<String, String> SAVE_REQUIRED = new LinkedHashMap<>();

    static {
        SAVE_REQUIRED.put("d2202.save", "[\"title\"]");
        SAVE_REQUIRED.put("d2203.save", "[]");
        SAVE_REQUIRED.put("d2204.save", "[\"title\",\"startAt\",\"endAt\"]");
        SAVE_REQUIRED.put("d2205.save", "[\"meetingId\"]");
        SAVE_REQUIRED.put("d2206.save", "[\"roomId\",\"date\",\"startAt\",\"endAt\"]");
        SAVE_REQUIRED.put("d2207.save", "[\"sessionId\"]");
        SAVE_REQUIRED.put("d2208.save", "[\"title\",\"version\"]");
        SAVE_REQUIRED.put("d2209.save", "[\"fileId\",\"newName\"]");
        SAVE_REQUIRED.put("d2210.save", "[\"title\",\"columnCode\"]");
        SAVE_REQUIRED.put("d2211.save", "[\"title\",\"content\",\"categoryId\"]");
        SAVE_REQUIRED.put("d2212.save", "[\"sessionId\"]");
    }

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaD2GovernanceCapabilities capabilities = new OaD2GovernanceCapabilities();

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

    private Map<String, WaCapabilityHandler> allHandlers(ObjectProvider<OaActionGateway> g) {
        Map<String, WaCapabilityHandler> handlers = new LinkedHashMap<>();
        WaCapabilityHandler[] list = {
                capabilities.d2202Query(g), capabilities.d2202Save(g),
                capabilities.d2203Query(g), capabilities.d2203Save(g),
                capabilities.d2204Query(g), capabilities.d2204Save(g),
                capabilities.d2205Query(g), capabilities.d2205Save(g),
                capabilities.d2206Query(g), capabilities.d2206Save(g),
                capabilities.d2207Query(g), capabilities.d2208Query(g),
                capabilities.d2207Save(g), capabilities.d2208Save(g),
                capabilities.d2209Query(g), capabilities.d2209Save(g),
                capabilities.d2210Query(g), capabilities.d2210Save(g),
                capabilities.d2211Query(g), capabilities.d2211Save(g),
                capabilities.d2212Query(g), capabilities.d2212Save(g)};
        for (WaCapabilityHandler h : list) {
            handlers.put(h.code(), h);
        }
        return handlers;
    }

    private Map<String, Map<String, Object>> sampleArgs() {
        Map<String, Map<String, Object>> args = new LinkedHashMap<>();
        for (String code : READ_CODES) {
            args.put(code, Map.of("status", "APPLIED"));
        }
        args.put("d2202.save", Map.of("title", "周报整理", "description", "整理本周进展"));
        args.put("d2203.save", Map.of("requestKey", "rk-2"));
        args.put("d2204.save", Map.of("title", "日程", "startAt", "2026-12-25T09:00:00",
                "endAt", "2026-12-25T10:00:00"));
        args.put("d2205.save", Map.of("meetingId", "11"));
        args.put("d2206.save", Map.of("roomId", "5", "date", "2026-12-25",
                "startAt", "09:00", "endAt", "10:00"));
        args.put("d2207.save", Map.of("sessionId", "S-1"));
        args.put("d2208.save", Map.of("title", "考勤制度", "version", "V1.0"));
        args.put("d2209.save", Map.of("fileId", "88", "newName", "新名字.docx"));
        args.put("d2210.save", Map.of("title", "资讯标题", "columnCode", "COL1"));
        args.put("d2211.save", Map.of("title", "问答标题", "content", "回答正文", "categoryId", 1));
        args.put("d2212.save", Map.of("sessionId", "66"));
        return args;
    }

    @Test
    void allTwentyTwoBeansRegisterWithExpectedReadWriteSideEffects() throws Exception {
        Map<String, WaCapabilityHandler> handlers = allHandlers(gatewayProvider());

        assertEquals(ALL_CODES, new TreeSet<>(handlers.keySet()));
        for (WaCapabilityHandler handler : handlers.values()) {
            assertFalse(handler.name().isBlank(), handler.code());
            assertFalse(handler.description().isBlank(), handler.code());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
            assertEquals("D2 协同办公", handler.category(), handler.code());
            assertEquals(READ_CODES.contains(handler.code()) ? "READ" : "WRITE",
                    handler.sideEffect(), handler.code());
            assertTrue(handler.parametersSchema().contains("\"additionalProperties\":false"),
                    handler.code());
            if (READ_CODES.contains(handler.code())) {
                assertTrue(handler.parametersSchema().contains("\"required\":[]"), handler.code());
                assertTrue(handler.parametersSchema().contains("\"status\""), handler.code());
            } else {
                assertTrue(handler.parametersSchema().contains(
                        "\"required\":" + SAVE_REQUIRED.get(handler.code())), handler.code());
            }
        }

        long beanCount = 0;
        for (Method method : OaD2GovernanceCapabilities.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(Bean.class)) {
                assertEquals(WaCapabilityHandler.class, method.getReturnType(), method.getName());
                beanCount++;
            }
        }
        assertEquals(22L, beanCount);
    }

    @Test
    void executeEveryCapabilityDelegatesThroughGatewayWithItsOwnActionCode() {
        Map<String, WaCapabilityHandler> handlers = allHandlers(gatewayProvider());
        Map<String, Map<String, Object>> samples = sampleArgs();

        int index = 0;
        for (Map.Entry<String, WaCapabilityHandler> entry : handlers.entrySet()) {
            String code = entry.getKey();
            Map<String, Object> args = samples.get(code);
            assertFalse(args == null, "sample args missing for " + code);

            Map<String, Object> result = entry.getValue().execute(CTX, args);

            assertEquals(Boolean.TRUE, result.get("delegated"), code);
            Object[] call = calls.get(index++);
            assertEquals(TENANT, call[0], code);
            assertEquals(USER, call[1], code);
            assertEquals(code, call[2], code);
            assertNull(call[3], code);
            assertEquals(args, call[4], code);
            assertTrue(String.valueOf(call[5]).startsWith("kernel:" + code + ":"), "requestKey=" + call[5]);
            assertEquals(Boolean.TRUE, call[6], code);
            assertNull(call[7], code);
            assertEquals(Boolean.FALSE, call[8], code);
        }
        assertEquals(22, calls.size());
    }

    @Test
    void representativeReadAndWriteSchemasExposeKeyFields() {
        Map<String, WaCapabilityHandler> handlers = allHandlers(gatewayProvider());

        WaCapabilityHandler query = handlers.get("d2202.query");
        assertEquals("READ", query.sideEffect());
        assertTrue(query.parametersSchema().contains("\"maxLength\":40"));
        assertFalse(query.parametersSchema().contains("\"bizKey\""));

        WaCapabilityHandler save = handlers.get("d2202.save");
        assertEquals("WRITE", save.sideEffect());
        assertTrue(save.parametersSchema().contains("\"title\""));
        assertTrue(save.parametersSchema().contains("\"description\""));
        assertFalse(save.parametersSchema().contains("\"bizKey\""));

        assertTrue(handlers.get("d2206.save").parametersSchema().contains("\"roomId\""));
        assertTrue(handlers.get("d2209.save").parametersSchema().contains("\"fileId\""));
        assertTrue(handlers.get("d2210.save").parametersSchema().contains("\"columnCode\""));
        assertTrue(handlers.get("d2212.save").parametersSchema().contains("\"sessionId\""));
    }

    @Test
    void missingGatewayFailsFastInsteadOfPretendingSuccess() {
        WaCapabilityHandler handler = capabilities.d2202Save(emptyProvider());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> handler.execute(CTX, Map.of("title", "周报整理")));
        assertTrue(ex.getMessage().contains("OaActionGateway"));
    }
}
