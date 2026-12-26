package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.workai.application.service.AiContractPrecheck;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 契约预检的行为契约（W0-01 接线）。
 *
 * <p>重点验证三件事：预检确实以 dryRun 走契约层、预检不改变也不阻断能力执行、
 * 任何失败都被如实记录而不是静默吞掉。
 *
 * <p>{@code @Tag("local")} 不可省：根 pom 的 surefire 用 {@code <groups>${test.groups}</groups>}
 * （默认 {@code local,dev}）过滤，无标签测试会被整类过滤，表现为 “Tests run: 0 + BUILD SUCCESS”。
 */
@Tag("local")
class AiContractPrecheckTest {

    private static CapabilityContext ctx() {
        return new CapabilityContext("000000", 1L, 2L, false, "127.0.0.1", 99L, null, null);
    }

    @SuppressWarnings("unchecked")
    private static AiContractPrecheck precheck(OaActionGateway gateway, Map<String, String> mapping) {
        ObjectProvider<OaActionGateway> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(gateway);
        AiContractPrecheck precheck = new AiContractPrecheck(provider);
        ReflectionTestUtils.setField(precheck, "capabilityToAction", mapping);
        ReflectionTestUtils.setField(precheck, "loadedAt", System.currentTimeMillis());
        return precheck;
    }

    @Test
    void unmappedCapabilityIsReportedAndGatewayNotCalled() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));

        AiContractPrecheck.Verdict verdict = precheck.precheck(ctx(), "meeting.list", Map.of());

        assertEquals(AiContractPrecheck.STATUS_UNMAPPED, verdict.status());
        assertNull(verdict.action());
        assertNotNull(verdict.message());
        verify(gateway, never()).invokeAction(any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any());
    }

    @Test
    void mappedCapabilityIsPrecheckedWithDryRunAndShadowRequestKey() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        Map<String, Object> dryRun = new LinkedHashMap<>();
        dryRun.put("status", "DRY_RUN");
        dryRun.put("risk", "L2");
        when(gateway.invokeAction(any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                .thenReturn(dryRun);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));

        AiContractPrecheck.Verdict verdict = precheck.precheck(ctx(), "task.create", Map.of("title", "周报"));

        assertEquals(AiContractPrecheck.STATUS_OK, verdict.status());
        assertEquals("collab.task.create", verdict.action());
        assertTrue(verdict.message().contains("L2"), "结论里必须带出契约风险等级");
        // 关键：必须是 dryRun（零副作用），且请求键走 shadow 命名空间，避免与真实调用幂等键冲突
        verify(gateway).invokeAction(eq("000000"), eq(1L), eq("collab.task.create"), isNull(),
                any(), org.mockito.ArgumentMatchers.startsWith("shadow:"), eq(true), isNull(), eq(Boolean.TRUE));
    }

    @Test
    void contractDenialIsReportedWithCode() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        Map<String, Object> denied = new LinkedHashMap<>();
        denied.put("status", "FAILED");
        denied.put("code", "ACTION_AGENT_FORBIDDEN");
        denied.put("message", "L4 或 agent_allowed=false 的能力禁止 Agent 自动执行");
        when(gateway.invokeAction(any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                .thenReturn(denied);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.delete", "collab.task.delete"));

        AiContractPrecheck.Verdict verdict = precheck.precheck(ctx(), "task.delete", Map.of());

        assertEquals(AiContractPrecheck.STATUS_DENIED, verdict.status());
        assertEquals("ACTION_AGENT_FORBIDDEN", verdict.code());
    }

    @Test
    void gatewayFailureNeverPropagates() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        when(gateway.invokeAction(any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any()))
                .thenThrow(new IllegalStateException("未登录"));
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));

        AiContractPrecheck.Verdict verdict = precheck.precheck(ctx(), "task.create", Map.of());

        assertEquals(AiContractPrecheck.STATUS_UNAVAILABLE, verdict.status());
        assertEquals("PRECHECK_ERROR", verdict.code());
        assertTrue(verdict.message().contains("未登录"));
    }

    @Test
    void offModeSkipsPrecheck() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));
        ReflectionTestUtils.setField(precheck, "mode", "OFF");

        AiContractPrecheck.Verdict verdict = precheck.precheck(ctx(), "task.create", Map.of());

        assertEquals(AiContractPrecheck.STATUS_OFF, verdict.status());
        verify(gateway, never()).invokeAction(any(), any(), any(), any(), any(), any(), anyBoolean(), any(), any());
    }

    @Test
    void statsCountEveryVerdict() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));

        precheck.precheck(ctx(), "meeting.list", Map.of());
        precheck.precheck(ctx(), "meeting.list", Map.of());

        Map<String, Long> stats = precheck.stats();
        assertEquals(2L, stats.get(AiContractPrecheck.STATUS_UNMAPPED));
    }

    /**
     * 映射表加载：surefire 的工作目录是模块 basedir，{@code ../spec/mapping/action-capability.json}
     * 指向仓库根的受版本控制文件。映射表为空会让所有能力都被记为 UNMAPPED（可见），
     * 但加载本身必须是通的，否则预检等于永远不生效。
     */
    @Test
    void mappingIsLoadedFromRepositorySpec() {
        ObjectProvider<OaActionGateway> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        AiContractPrecheck precheck = new AiContractPrecheck(provider);
        ReflectionTestUtils.setField(precheck, "capabilityToAction", Map.of());
        ReflectionTestUtils.setField(precheck, "loadedAt", 0L);

        assertTrue(precheck.mappedCount() > 0,
                "应能从 spec/mapping/action-capability.json 读到至少一条映射；读不到说明预检永远只会记 UNMAPPED");
    }

    @Test
    void noIdentityIsReportedNotThrown() {
        OaActionGateway gateway = mock(OaActionGateway.class);
        AiContractPrecheck precheck = precheck(gateway, Map.of("task.create", "collab.task.create"));

        AiContractPrecheck.Verdict verdict = precheck.precheck(
                new CapabilityContext("000000", null, null, false, "127.0.0.1", 1L, null, null),
                "task.create", Map.of());

        assertEquals(AiContractPrecheck.STATUS_UNAVAILABLE, verdict.status());
        assertEquals("NO_IDENTITY", verdict.code());
    }
}
