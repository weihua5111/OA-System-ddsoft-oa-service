package org.flowengine.workai.infrastructure.capability.handlers;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AI 内核能力注册契约：14 个能力码必须真实存在、参数 Schema 非空，
 * 且一律经 OaActionGateway.invokeAction 走 Action 网关（不直写业务表）。
 *
 * <p>本模块测试 classpath 无 Mockito，用 JDK 动态代理记录网关调用。
 */
@Tag("dev")
@Tag("local")
class AiKernelCapabilitiesTest {

    private static final List<String> CODES = List.of(
        "agent.task.create", "assistant.chat.delegate", "automation.run", "capability.roster",
        "knowledge.search", "model.route", "open.api.call", "ops.diagnose",
        "personal.memory.context", "prompt.resolve", "skill.resolve", "workflow.ai.step",
        "eval.case.run", "workai.entry");

    private static final List<String> WRITE_CODES = List.of(
        "agent.task.create", "assistant.chat.delegate", "automation.run", "open.api.call",
        "workflow.ai.step", "eval.case.run");

    private final AiKernelCapabilities config = new AiKernelCapabilities();

    /** 记录 invokeAction 调用的网关代理。 */
    private static final class GatewayRecorder implements InvocationHandler {
        final List<Object[]> calls = new ArrayList<>();

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if ("invokeAction".equals(method.getName())) {
                calls.add(args);
                return Map.of("status", "SUCCESS");
            }
            return null;
        }
    }

    private static ObjectProvider<OaActionGateway> provider(OaActionGateway gateway) {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
            AiKernelCapabilitiesTest.class.getClassLoader(),
            new Class<?>[] {ObjectProvider.class},
            (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    private static OaActionGateway proxyGateway(GatewayRecorder recorder) {
        return (OaActionGateway) Proxy.newProxyInstance(
            AiKernelCapabilitiesTest.class.getClassLoader(),
            new Class<?>[] {OaActionGateway.class}, recorder);
    }

    private CapabilityContext ctx() {
        return new CapabilityContext("000000", 1L, 2L, false, "127.0.0.1", 9L, 8L, 7L);
    }

    private Map<String, WaCapabilityHandler> handlers(ObjectProvider<OaActionGateway> p) {
        Map<String, WaCapabilityHandler> out = new LinkedHashMap<>();
        out.put("agent.task.create", config.kernelAgentTaskCreate(p));
        out.put("assistant.chat.delegate", config.kernelAssistantChatDelegate(p));
        out.put("automation.run", config.kernelAutomationRun(p));
        out.put("capability.roster", config.kernelCapabilityRoster(p));
        out.put("knowledge.search", config.kernelKnowledgeSearch(p));
        out.put("model.route", config.kernelModelRoute(p));
        out.put("open.api.call", config.kernelOpenApiCall(p));
        out.put("ops.diagnose", config.kernelOpsDiagnose(p));
        out.put("personal.memory.context", config.kernelPersonalMemoryContext(p));
        out.put("prompt.resolve", config.kernelPromptResolve(p));
        out.put("skill.resolve", config.kernelSkillResolve(p));
        out.put("workflow.ai.step", config.kernelWorkflowAiStep(p));
        out.put("eval.case.run", config.kernelEvalCaseRun(p));
        out.put("workai.entry", config.kernelWorkaiEntry(p));
        return out;
    }

    @Test
    void allFourteenKernelCapabilitiesAreRegisteredWithSchemaAndSideEffect() {
        Map<String, WaCapabilityHandler> all = handlers(provider(proxyGateway(new GatewayRecorder())));
        assertEquals(14, all.size());
        for (String code : CODES) {
            WaCapabilityHandler h = all.get(code);
            assertNotNull(h, "缺少能力: " + code);
            assertEquals(code, h.code());
            assertTrue(h.name() != null && !h.name().isBlank(), "能力名称不能为空: " + code);
            assertTrue(h.description() != null && !h.description().isBlank(), "能力描述不能为空: " + code);
            assertTrue(h.parametersSchema() != null && h.parametersSchema().contains("\"type\":\"object\""),
                "参数 Schema 不能为空: " + code);
            assertEquals(WRITE_CODES.contains(code) ? "WRITE" : "READ", h.sideEffect(), "副作用声明错误: " + code);
        }
    }

    @Test
    void everyCapabilityDelegatesToActionGatewayWithOwnActionCodeAndUniqueRequestKey() {
        GatewayRecorder recorder = new GatewayRecorder();
        Map<String, WaCapabilityHandler> all = handlers(provider(proxyGateway(recorder)));

        for (String code : CODES) {
            Map<String, Object> res = all.get(code).execute(ctx(), Map.of("k", "v"));
            assertEquals("SUCCESS", res.get("status"), "必须返回网关真实结果: " + code);
        }

        assertEquals(14, recorder.calls.size(), "每个能力必须恰好委派网关一次");
        List<String> actions = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        for (Object[] args : recorder.calls) {
            // invokeAction(tenantId, userId, actionCode, version, args, requestKey, agent, confirmCode, dryRun)
            assertEquals("000000", args[0]);
            assertEquals(1L, args[1]);
            actions.add(String.valueOf(args[2]));
            assertEquals(null, args[3], "版本由网关按激活版本解析");
            assertEquals("v", ((Map<?, ?>) args[4]).get("k"), "入参必须原样透传给网关");
            keys.add(String.valueOf(args[5]));
            assertEquals(Boolean.TRUE, args[6], "AI 侧调用必须标记 agent=true");
            assertEquals(null, args[7], "确认码由 HITL 流程签发，能力层不得自带");
            assertEquals(Boolean.FALSE, args[8], "必须真实执行，不得 dry-run");
        }
        assertEquals(CODES, actions, "每个能力必须委派自己的动作码");
        assertEquals(14, keys.stream().distinct().count(), "每次调用必须使用独立幂等键");
        for (String key : keys) {
            assertTrue(key.startsWith("kernel:"), "幂等键必须落在 kernel 命名空间: " + key);
        }
    }

    @Test
    void capabilityMustFailLoudlyWhenGatewayMissing() {
        WaCapabilityHandler h = config.kernelKnowledgeSearch(provider(null));
        assertThrows(IllegalStateException.class, () -> h.execute(ctx(), Map.of("query", "x")));
    }
}
