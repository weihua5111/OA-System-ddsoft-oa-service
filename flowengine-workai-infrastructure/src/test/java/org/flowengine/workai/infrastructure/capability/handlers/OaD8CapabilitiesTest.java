package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/** D8 治理域 18 条能力：能力码对齐契约、读写标记、经网关委派。 */
@Tag("local")
class OaD8CapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private static final Set<String> READ_CODES = Set.of(
            "d8.community.query", "d8.content.query", "d8.exam.query",
            "d8.knowledge.query", "d8.qa.duplicate.check");

    private static final Set<String> ALL_CODES = Set.of(
            "d8.community.query", "d8.community.moderate", "d8.community.appeal", "d8.community.points.adjust",
            "d8.content.query", "d8.content.draft", "d8.content.review",
            "d8.exam.query", "d8.exam.grade.ai", "d8.exam.score.review", "d8.exam.cheat.flag",
            "d8.knowledge.query", "d8.knowledge.draft", "d8.knowledge.register", "d8.knowledge.expire",
            "d8.qa.duplicate.check", "d8.qa.draft", "d8.qa.adopt");

    private final List<Object[]> calls = new ArrayList<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.add(args);
                return Map.of("delegated", true);
            });
    private final OaD8Capabilities capabilities = new OaD8Capabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @Test
    void allEighteenBeansRegisterWithExpectedReadWriteSideEffects() {
        ObjectProvider<OaActionGateway> g = gatewayProvider();
        List<WaCapabilityHandler> handlers = List.of(
                capabilities.d8CommunityQuery(g), capabilities.d8CommunityModerate(g),
                capabilities.d8CommunityAppeal(g), capabilities.d8CommunityPointsAdjust(g),
                capabilities.d8ContentQuery(g), capabilities.d8ContentDraft(g), capabilities.d8ContentReview(g),
                capabilities.d8ExamQuery(g), capabilities.d8ExamGradeAi(g), capabilities.d8ExamScoreReview(g),
                capabilities.d8ExamCheatFlag(g),
                capabilities.d8KnowledgeQuery(g), capabilities.d8KnowledgeDraft(g),
                capabilities.d8KnowledgeRegister(g), capabilities.d8KnowledgeExpire(g),
                capabilities.d8QaDuplicateCheck(g), capabilities.d8QaDraft(g), capabilities.d8QaAdopt(g));

        Map<String, String> sideEffects = new LinkedHashMap<>();
        for (WaCapabilityHandler handler : handlers) {
            sideEffects.put(handler.code(), handler.sideEffect());
            assertFalse(handler.parametersSchema().isBlank(), handler.code());
            assertFalse(handler.description().isBlank(), handler.code());
        }
        assertEquals(ALL_CODES, new TreeSet<>(sideEffects.keySet()));
        for (String code : ALL_CODES) {
            assertEquals(READ_CODES.contains(code) ? "READ" : "WRITE", sideEffects.get(code), code);
        }
    }

    @Test
    void executeDelegatesWithActionCodeAndKernelRequestKey() {
        WaCapabilityHandler review = capabilities.d8ContentReview(gatewayProvider());
        Map<String, Object> args = Map.of("contentType", "ARTICLE", "decision", "approve");
        Map<String, Object> result = review.execute(CTX, args);

        assertEquals(Boolean.TRUE, result.get("delegated"));
        Object[] call = calls.get(0);
        assertEquals(TENANT, call[0]);
        assertEquals(USER, call[1]);
        assertEquals("d8.content.review", call[2]);
        assertNull(call[3]);
        assertEquals(args, call[4]);
        assertTrue(String.valueOf(call[5]).startsWith("kernel:d8.content.review:"));
        assertEquals(Boolean.TRUE, call[6]);
        assertNull(call[7]);
        assertEquals(Boolean.FALSE, call[8]);
    }
}
