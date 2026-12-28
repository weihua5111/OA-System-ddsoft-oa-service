package org.flowengine.studio.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.action.StudioWriteActionGatewayAdapter;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import org.flowengine.studio.domain.repository.StudioVersionRepository;
import org.flowengine.system.domain.SysActionHitl;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionDefinitionMapper;
import org.flowengine.system.mapper.SysActionHitlMapper;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.PolicyKernelActionPort;
import org.flowengine.system.service.impl.ActionGatewayActionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-S6 双轨回归：传统 UI 保存入口与 AI Action 入口对同一页面、同一补丁执行结果、
 * 落库内容、操作者与版本递增保持一致；并覆盖 REST 兼容入口经 Action Gateway 委派后的
 * 同轨行为（成功 / 拒绝 / 乐观锁冲突 / 幂等重放）。
 */
@Tag("local")
class StudioS6DualTrackTest {

    private static final String TENANT = "000001";

    private StudioPageRepository pageRepository;
    private StudioPageApplicationService service;
    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;

    // ---- Action Gateway 依赖（mock 三张表 + 策略内核 + 事件骨干 + 执行器） ----
    private SysActionDefinitionMapper definitionMapper;
    private SysActionInvocationMapper invocationMapper;
    private SysActionHitlMapper hitlMapper;
    private PolicyKernelActionPort policyKernel;
    private EventBackboneActionPort eventBackbone;
    @SuppressWarnings("unchecked")
    private ObjectProvider<ActionExecutorPort> executorProvider;
    private final Map<String, SysActionInvocation> invocationStore = new ConcurrentHashMap<>();
    private final Map<String, SysActionHitl> hitlStore = new ConcurrentHashMap<>();
    private final AtomicLong invocationIds = new AtomicLong(900);
    private final AtomicLong hitlIds = new AtomicLong(500);
    /** mock 下 LambdaQueryWrapper 条件无法物化，由用例显式指定 selectOne 的命中行。 */
    private final AtomicReference<SysActionInvocation> invocationLookup = new AtomicReference<>();
    private final AtomicReference<SysActionHitl> hitlLookup = new AtomicReference<>();

    /**
     * 单测直接 new ActionGatewayActionService（无 Spring 容器），必须像
     * ActionGatewayActionServiceCoverageTest 一样手动初始化 MP 实体的 lambda 缓存，
     * 否则声称/确认链路的 LambdaUpdateWrapper / LambdaQueryWrapper 会抛
     * "can not find lambda cache for this entity"。
     */
    @BeforeAll
    static void initTableInfo() {
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), "");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysActionInvocation.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, SysActionHitl.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            assistant, org.flowengine.system.domain.SysActionDefinition.class);
    }

    @BeforeEach
    void setUp() {
        pageRepository = mock(StudioPageRepository.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioPreviewCacheInvalidator invalidator = mock(StudioPreviewCacheInvalidator.class);
        service = new StudioPageApplicationService(pageRepository, mock(StudioEventRepository.class),
                mock(StudioVariableRepository.class), guard, invalidator, mock(StudioProjectRepository.class),
                mock(StudioCanvasRepository.class), mock(StudioCollabRepository.class));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        LoginUser gateUser = new LoginUser();
        gateUser.setUserId(1001L);
        gateUser.setTenantId(TENANT);
        gateUser.setMenuPermission(Set.of("studio:template:save", "system:config:edit"));
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::isAdmin).thenReturn(false);
        login.when(LoginHelper::getLoginUser).thenReturn(gateUser);
        login.when(LoginHelper::getUserId).thenReturn(1001L);
        login.when(() -> LoginHelper.isSuperAdmin(1001L)).thenReturn(false);

        StudioPage existing = new StudioPage().setId(11L).setProjectId(7L).setRevision(3)
                .setContent("{\"nodes\":[{\"id\":\"n1\",\"type\":\"TEXT\",\"name\":\"原节点\","
                        + "\"left\":0,\"top\":0,\"width\":100,\"height\":32,\"rotate\":0,\"props\":{\"text\":\"旧\"}}]}");
        when(pageRepository.selectById(11L)).thenReturn(existing);
        when(pageRepository.updateWithRevision(any(StudioPage.class))).thenReturn(1);

        definitionMapper = mock(SysActionDefinitionMapper.class);
        // 定义表无行 → 网关回退读取 spec/actions 契约（与线上 studio.* 现状一致）
        when(definitionMapper.selectOne(any())).thenReturn(null);
        invocationMapper = mock(SysActionInvocationMapper.class);
        hitlMapper = mock(SysActionHitlMapper.class);
        policyKernel = mock(PolicyKernelActionPort.class);
        eventBackbone = mock(EventBackboneActionPort.class);
        executorProvider = mock(ObjectProvider.class);

        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("ALLOW"));
        when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", true));
        when(eventBackbone.publishRuntime(any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> Map.of("eventId", "evt-" + inv.getArgument(5), "status", "NEW"));

        // 内存版 sys_action_invocation / sys_action_hitl：用于覆盖待确认 → 确认 → 执行 → 重放全链路
        when(invocationMapper.insert(any(SysActionInvocation.class))).thenAnswer(inv -> {
            SysActionInvocation row = inv.getArgument(0);
            if (row.getInvocationId() == null) {
                row.setInvocationId(invocationIds.incrementAndGet());
            }
            invocationStore.put(row.getRequestKey(), row);
            invocationLookup.set(row);
            return 1;
        });
        when(invocationMapper.updateById(any(SysActionInvocation.class))).thenAnswer(inv -> {
            SysActionInvocation row = inv.getArgument(0);
            invocationStore.put(row.getRequestKey(), row);
            invocationLookup.set(row);
            return 1;
        });
        // 网关待确认单执行前以条件更新 PENDING_CONFIRMATION -> EXECUTING 原子抢占（claimPendingInvocation）；
        // mock 下视为命中 1 行，否则会被当作并发未抢到而返回 ACTION_IN_PROGRESS。
        when(invocationMapper.update(any(), any())).thenReturn(1);
        when(invocationMapper.selectOne(any())).thenAnswer(inv -> invocationLookup.get());
        when(hitlMapper.insert(any(SysActionHitl.class))).thenAnswer(inv -> {
            SysActionHitl row = inv.getArgument(0);
            if (row.getHitlId() == null) {
                row.setHitlId(hitlIds.incrementAndGet());
            }
            hitlStore.put(row.getConfirmCode(), row);
            hitlLookup.set(row);
            return 1;
        });
        when(hitlMapper.updateById(any(SysActionHitl.class))).thenAnswer(inv -> {
            SysActionHitl row = inv.getArgument(0);
            hitlStore.put(row.getConfirmCode(), row);
            hitlLookup.set(row);
            return 1;
        });
        when(hitlMapper.selectOne(any())).thenAnswer(inv -> hitlLookup.get());
        when(hitlMapper.selectById(any())).thenAnswer(inv -> {
            Object raw = inv.getArgument(0);
            if (!(raw instanceof Number number)) {
                return null;
            }
            long id = number.longValue();
            for (SysActionHitl row : hitlStore.values()) {
                if (row.getHitlId() != null && row.getHitlId() == id) {
                    return row;
                }
            }
            return null;
        });
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
    }

    @Test
    void legacyPagePatchAndAiActionPatchProduceIdenticalWrite() {
        String upsert = "{\"id\":\"n1\",\"type\":\"TEXT\",\"name\":\"新节点\",\"left\":10,\"top\":20,"
                + "\"width\":120,\"height\":40,\"rotate\":0,\"props\":{\"text\":\"新\"}}";
        Map<String, Object> upsertMap = Map.of("id", "n1", "type", "TEXT", "name", "新节点", "left", 10,
                "top", 20, "width", 120, "height", 40, "rotate", 0, "props", Map.of("text", "新"));
        Map<String, Object> view = Map.of("x", 1, "y", 2, "zoom", 1);

        int legacyRevision = service.updateByPatch(11L, 3, List.of(upsert), Set.of(), "{\"x\":1,\"y\":2,\"zoom\":1}");
        int aiRevision = service.patchOwned(TENANT, 1001L, false, 11L, 3, List.of(upsertMap), List.of(), view);

        assertEquals(4, legacyRevision);
        assertEquals(legacyRevision, aiRevision);
        ArgumentCaptor<StudioPage> captor = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository, times(2)).updateWithRevision(captor.capture());
        StudioPage legacyWrite = captor.getAllValues().get(0);
        StudioPage aiWrite = captor.getAllValues().get(1);
        assertEquals(legacyWrite.getId(), aiWrite.getId());
        assertEquals(legacyWrite.getRevision(), aiWrite.getRevision());
        try {
            com.fasterxml.jackson.databind.ObjectMapper json = new com.fasterxml.jackson.databind.ObjectMapper();
            assertEquals(json.readTree(legacyWrite.getContent()), json.readTree(aiWrite.getContent()));
        } catch (Exception e) {
            throw new AssertionError("双轨保存内容不是合法 JSON", e);
        }
        assertEquals("1001", legacyWrite.getUpdateBy());
        assertEquals(legacyWrite.getUpdateBy(), aiWrite.getUpdateBy());
        assertEquals(true, aiWrite.getContent().contains("新节点"));
    }

    /**
     * REST 兼容入口（StudioWriteActionGatewayAdapter，caller=studio-rest）与 AI Action 入口
     * （/action/invoke，caller=ai-assistant）经同一 ActionGatewayActionService：
     * REST 由登录用户直接操作界面发起，适配器完成同用户 HITL 确认后执行（传统编辑器单次请求即保存成功）；
     * AI 路径保持「待确认 → 人工确认 → 凭 confirmCode 重放」；两条路径执行同一领域服务，
     * 落库内容/版本/操作者一致，Outbox 事件一致。
     */
    @Test
    void restDelegateAndAiActionShareGatewayAndProduceIdenticalWriteAndEvents() throws Exception {
        ActionGatewayActionService gateway = gateway(pageExecutor(new AtomicInteger()));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        // 传统编辑器不传 confirmCode：适配器以当前登录用户完成 HITL 确认并重放，单次请求成功。
        Map<String, Object> restOut = rest.invoke("studio.page.patch", args, "req-rest-1", null);
        assertEquals("SUCCESS", restOut.get("status"), String.valueOf(restOut));
        assertEquals("CONFIRMED", restOut.get("confirmation"));
        assertEquals(false, restOut.get("idempotentReplay"));
        assertEquals(4, resultMap(restOut).get("revision"));
        assertEquals(List.of("StudioPagePatched"), restOut.get("eventsPublished"));
        // 自动确认仍落确认单（APPROVED）与调用单，不绕过 HITL 审计链
        assertEquals(1, hitlStore.size());
        SysActionHitl restHitl = hitlStore.values().iterator().next();
        assertEquals("APPROVED", restHitl.getState());
        assertEquals("studio.page.patch", restHitl.getActionCode());
        assertEquals(1001L, restHitl.getFirstApproverId());
        verify(hitlMapper, times(1)).insert(any(SysActionHitl.class));
        verify(hitlMapper, times(1)).updateById(any(SysActionHitl.class));

        invocationLookup.set(null);
        hitlLookup.set(null);
        Map<String, Object> aiPending = gateway.invoke("studio.page.patch", "1.0.0", args, "req-ai-1",
                "ai-assistant", true, null, false);
        assertEquals("PENDING_CONFIRMATION", aiPending.get("status"));
        Map<String, Object> aiConfirm = gateway.confirm(longValue(aiPending.get("hitlId")),
                "APPROVE", 1001L, false);
        assertEquals("APPROVED", aiConfirm.get("state"));
        lookupInvocation("req-ai-1");
        lookupHitl(String.valueOf(aiPending.get("confirmCode")));
        Map<String, Object> aiOut = gateway.invoke("studio.page.patch", "1.0.0", args, "req-ai-1",
                "ai-assistant", true, String.valueOf(aiPending.get("confirmCode")), false);
        assertEquals("SUCCESS", aiOut.get("status"), String.valueOf(aiOut));
        assertEquals(false, aiOut.get("idempotentReplay"));
        assertEquals(4, resultMap(aiOut).get("revision"));
        assertEquals(List.of("StudioPagePatched"), aiOut.get("eventsPublished"));

        // 双轨落库写入一致：同页、同乐观锁版本、同操作者、同内容
        ArgumentCaptor<StudioPage> writes = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageRepository, times(2)).updateWithRevision(writes.capture());
        StudioPage restWrite = writes.getAllValues().get(0);
        StudioPage aiWrite = writes.getAllValues().get(1);
        assertEquals(11L, restWrite.getId());
        assertEquals(11L, aiWrite.getId());
        assertEquals(3, restWrite.getRevision());
        assertEquals(restWrite.getRevision(), aiWrite.getRevision());
        assertEquals("1001", restWrite.getUpdateBy());
        assertEquals(restWrite.getUpdateBy(), aiWrite.getUpdateBy());
        ObjectMapper json = new ObjectMapper();
        assertEquals(json.readTree(restWrite.getContent()), json.readTree(aiWrite.getContent()));
        assertTrue(restWrite.getContent().contains("新节点"));

        // Outbox 事件一致：同事件类型/聚合/参数摘要/结果摘要，仅 caller 与 agent 身份如实不同
        ArgumentCaptor<String> eventTypes = ArgumentCaptor.forClass(String.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payloads = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<String> correlationIds = ArgumentCaptor.forClass(String.class);
        verify(eventBackbone, times(2)).publishRuntime(eventTypes.capture(), eq("1.0.0"),
                eq("StudioPage"), eq("11"), payloads.capture(), correlationIds.capture());
        assertEquals(List.of("StudioPagePatched", "StudioPagePatched"), eventTypes.getAllValues());
        // 20261227-chenweihua：经典 REST 幂等键带当前用户归属（studio-rest:<userId>:<key>），AI 路径保持外部 key
        assertEquals(List.of("studio-rest:1001:req-rest-1", "req-ai-1"), correlationIds.getAllValues());
        Map<String, Object> restPayload = payloads.getAllValues().get(0);
        Map<String, Object> aiPayload = payloads.getAllValues().get(1);
        assertEquals("studio-rest", restPayload.get("caller"));
        assertEquals("ai-assistant", aiPayload.get("caller"));
        assertEquals(false, restPayload.get("agent"));
        assertEquals(true, aiPayload.get("agent"));
        assertEquals("studio-rest:1001:req-rest-1", restPayload.get("requestKey"));
        assertEquals("req-ai-1", aiPayload.get("requestKey"));
        assertNotNull(restPayload.get("paramsDigest"));
        assertEquals(restPayload.get("paramsDigest"), aiPayload.get("paramsDigest"));
        assertEquals(restPayload.get("resultDigest"), aiPayload.get("resultDigest"));

        // 调用审计单同轨：状态 SUCCESS，caller/agent 如实记录
        SysActionInvocation restInv = invocationStore.get("studio-rest:1001:req-rest-1");
        SysActionInvocation aiInv = invocationStore.get("req-ai-1");
        assertEquals("SUCCESS", restInv.getStatus());
        assertEquals("studio-rest", restInv.getCaller());
        assertEquals(false, restInv.getAgentAllowed());
        assertEquals("SUCCESS", aiInv.getStatus());
        assertEquals("ai-assistant", aiInv.getCaller());
        assertEquals(true, aiInv.getAgentAllowed());
    }

    /** 幂等重放：同一 request_key 再次调用不重复执行领域写、不重复发事件，返回 SUCCESS + idempotentReplay。 */
    @Test
    void idempotentReplayDoesNotReExecuteDelegatedWrite() {
        AtomicInteger executions = new AtomicInteger();
        ActionGatewayActionService gateway = gateway(pageExecutor(executions));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        // 首次：适配器自动完成同用户确认并执行，单次请求即 SUCCESS。
        Map<String, Object> first = rest.invoke("studio.page.patch", args, "req-replay-1", null);
        assertEquals("SUCCESS", first.get("status"), String.valueOf(first));
        assertEquals(false, first.get("idempotentReplay"));
        assertEquals(1, executions.get());

        // 再次以同一 requestKey 调用：命中幂等调用单直接重放，不重新执行、不重复发事件、不新建确认单。
        hitlLookup.set(null);
        Map<String, Object> replay = rest.invoke("studio.page.patch", args, "req-replay-1", null);
        assertEquals("SUCCESS", replay.get("status"));
        assertEquals(true, replay.get("idempotentReplay"));
        assertEquals(first.get("invocationId"), replay.get("invocationId"));
        assertEquals(invocationStore.get("studio-rest:1001:req-replay-1").getResultDigest(),
                replay.get("resultDigest"));
        assertEquals(1, executions.get());
        verify(pageRepository, times(1)).updateWithRevision(any(StudioPage.class));
        verify(eventBackbone, times(1)).publishRuntime(any(), any(), any(), any(), any(), any());
        verify(hitlMapper, times(1)).insert(any(SysActionHitl.class));
    }

    /** 拒绝：RBAC 与 Policy 均拒绝时 REST 委派与 Action 路径都 FAILED，零执行零事件零确认单。 */
    @Test
    void deniedPolicyRejectsBothRESTAndActionPathsWithoutSideEffects() {
        LoginUser noPerm = new LoginUser();
        noPerm.setUserId(1002L);
        noPerm.setTenantId(TENANT);
        noPerm.setMenuPermission(Set.of());
        login.when(LoginHelper::getLoginUser).thenReturn(noPerm);
        login.when(LoginHelper::getUserId).thenReturn(1002L);
        login.when(() -> LoginHelper.isSuperAdmin(1002L)).thenReturn(false);
        when(policyKernel.decideRuntime(any(), any())).thenReturn(policyDecision("DENY"));
        when(policyKernel.rbacCheckRuntime(any(), any(), any())).thenReturn(Map.of("allowed", false));

        AtomicInteger executions = new AtomicInteger();
        ActionGatewayActionService gateway = gateway(pageExecutor(executions));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        Map<String, Object> restDenied = rest.invoke("studio.page.patch", args, "req-rest-deny", null);
        assertEquals("FAILED", restDenied.get("status"));
        assertEquals("ACTION_FORBIDDEN", restDenied.get("code"));

        Map<String, Object> aiDenied = gateway.invoke("studio.page.patch", "1.0.0", args, "req-ai-deny",
                "ai-assistant", true, null, false);
        assertEquals("FAILED", aiDenied.get("status"));
        assertEquals("ACTION_FORBIDDEN", aiDenied.get("code"));

        assertEquals(0, executions.get());
        verify(pageRepository, never()).updateWithRevision(any(StudioPage.class));
        verify(hitlMapper, never()).insert(any(SysActionHitl.class));
        verify(invocationMapper, never()).insert(any(SysActionInvocation.class));
        verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
    }

    /**
     * 乐观锁冲突：领域层抛出「已被其他会话修改」，网关在独立审计中落 FAILED 调用单、事件不发布，
     * 适配器剥离内部 [ACTION_EXECUTION_FAILED] 前缀，使 REST 失败文案与既有编辑器冲突提示完全一致
     * （前端按「其他会话 / 刷新后重试」识别冲突）。
     */
    @Test
    void optimisticLockConflictFailsThroughGatewayAndRecordsFailedInvocationWithoutEvent() {
        when(pageRepository.updateWithRevision(any(StudioPage.class))).thenReturn(0);
        AtomicInteger executions = new AtomicInteger();
        ActionGatewayActionService gateway = gateway(pageExecutor(executions));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> rest.invoke("studio.page.patch", args, "req-conflict-1", null));
        assertEquals("该页面已被其他会话修改，请刷新后重试", ex.getMessage());

        assertEquals(1, executions.get());
        SysActionInvocation failed = invocationStore.get("studio-rest:1001:req-conflict-1");
        assertNotNull(failed);
        assertEquals("FAILED", failed.getStatus());
        assertEquals("studio-rest", failed.getCaller());
        assertTrue(String.valueOf(failed.getErrorMessage()).contains("已被其他会话修改"));
        // 确认单已由适配器自动确认（APPROVED），失败发生在确认之后的执行阶段
        assertEquals("APPROVED", hitlStore.values().iterator().next().getState());
        verify(eventBackbone, never()).publishRuntime(any(), any(), any(), any(), any(), any());
    }

    /**
     * 20261227-chenweihua（R1-A）：非超管且无 system:config:edit 的 Studio 编辑者走经典 REST：
     * 本人归属的待确认单（studio-rest:1001: 幂等键、非 L4、无需人工审批）由网关受限自确认放行，
     * 单次请求成功并落确认单/调用单/事件（不再返回 PENDING_CONFIRMATION）。
     */
    @Test
    void classicRestSelfConfirmSucceedsForNonSuperAdminEditorWithoutConfigPermission() {
        LoginUser editor = new LoginUser();
        editor.setUserId(1001L);
        editor.setTenantId(TENANT);
        editor.setMenuPermission(Set.of("studio:template:save"));
        login.when(LoginHelper::getLoginUser).thenReturn(editor);
        login.when(LoginHelper::getUserId).thenReturn(1001L);
        login.when(() -> LoginHelper.isSuperAdmin(1001L)).thenReturn(false);

        AtomicInteger executions = new AtomicInteger();
        ActionGatewayActionService gateway = gateway(pageExecutor(executions));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        Map<String, Object> out = rest.invoke("studio.page.patch", args, "req-self-confirm", null);
        assertEquals("SUCCESS", out.get("status"), String.valueOf(out));
        assertEquals("CONFIRMED", out.get("confirmation"));
        assertEquals(false, out.get("idempotentReplay"));
        assertEquals(4, resultMap(out).get("revision"));

        assertEquals(1, executions.get());
        assertEquals(1, hitlStore.size());
        SysActionHitl hitl = hitlStore.values().iterator().next();
        assertEquals("APPROVED", hitl.getState());
        assertEquals("studio.page.patch", hitl.getActionCode());
        assertEquals(1001L, hitl.getFirstApproverId());
        SysActionInvocation inv = invocationStore.get("studio-rest:1001:req-self-confirm");
        assertNotNull(inv);
        assertEquals("SUCCESS", inv.getStatus());
        assertEquals("studio-rest", inv.getCaller());
        assertEquals(false, inv.getAgentAllowed());
        verify(pageRepository, times(1)).updateWithRevision(any(StudioPage.class));
        verify(eventBackbone, times(1)).publishRuntime(eq("StudioPagePatched"), eq("1.0.0"),
                eq("StudioPage"), eq("11"), any(), eq("studio-rest:1001:req-self-confirm"));
    }

    /**
     * 20261227-chenweihua（R1-A）：幂等键按用户归属隔离——同用户同外部 key 幂等重放，
     * 另一用户传同名外部 key 得到独立幂等键与独立确认单/调用单，不互相重放或冲突。
     */
    @Test
    void requestKeyOwnershipIsScopedPerUser() {
        AtomicInteger executions = new AtomicInteger();
        ActionGatewayActionService gateway = gateway(pageExecutor(executions));
        StudioWriteActionGatewayAdapter rest = new StudioWriteActionGatewayAdapter(gateway);
        Map<String, Object> args = patchArgs();

        Map<String, Object> first = rest.invoke("studio.page.patch", args, "shared-key", null);
        assertEquals("SUCCESS", first.get("status"), String.valueOf(first));
        assertEquals(false, first.get("idempotentReplay"));
        assertNotNull(invocationStore.get("studio-rest:1001:shared-key"));

        Map<String, Object> replay = rest.invoke("studio.page.patch", args, "shared-key", null);
        assertEquals("SUCCESS", replay.get("status"));
        assertEquals(true, replay.get("idempotentReplay"));
        assertEquals(1, executions.get());

        LoginUser other = new LoginUser();
        other.setUserId(1002L);
        other.setTenantId(TENANT);
        other.setMenuPermission(Set.of("studio:template:save"));
        login.when(LoginHelper::getLoginUser).thenReturn(other);
        login.when(LoginHelper::getUserId).thenReturn(1002L);
        login.when(() -> LoginHelper.isSuperAdmin(1002L)).thenReturn(false);
        // 模拟新幂等键在库中无历史调用单（mock selectOne 不物化查询条件）
        invocationLookup.set(null);
        hitlLookup.set(null);

        Map<String, Object> second = rest.invoke("studio.page.patch", args, "shared-key", null);
        assertEquals("SUCCESS", second.get("status"), String.valueOf(second));
        assertEquals(false, second.get("idempotentReplay"));
        assertEquals(2, executions.get());
        assertNotNull(invocationStore.get("studio-rest:1001:shared-key"));
        assertNotNull(invocationStore.get("studio-rest:1002:shared-key"));
        assertEquals(2, hitlStore.size());
    }

    // ===================== 20261227-chenweihua（R1-B）：契约字段扩展与 legacy 语义对齐 =====================

    /** studio.page.create：补齐 canvasId/sortOrder/content/background 并与 legacy insert 默认值一致，返回 canvasId。 */
    @Test
    void pageCreateOwnedAlignsLegacyFieldsAndReturnsCanvasId() {
        StudioPageRepository repo = mock(StudioPageRepository.class);
        StudioCanvasRepository canvasRepo = mock(StudioCanvasRepository.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioPreviewCacheInvalidator invalidator = mock(StudioPreviewCacheInvalidator.class);
        StudioPageApplicationService pageService = new StudioPageApplicationService(repo,
                mock(StudioEventRepository.class), mock(StudioVariableRepository.class), guard, invalidator,
                mock(StudioProjectRepository.class), canvasRepo, mock(StudioCollabRepository.class));
        when(repo.selectMaxSortOrder(7L)).thenReturn(3);
        when(repo.insert(any(StudioPage.class))).thenAnswer(inv -> {
            StudioPage row = inv.getArgument(0);
            row.setId(33L);
            return 1;
        });
        when(canvasRepo.selectListByProject(7L)).thenReturn(List.of(new StudioCanvas().setId(21L)));

        String content = "{\"nodes\":[{\"id\":\"n1\",\"type\":\"TEXT\"}],\"events\":[{\"id\":\"e1\"}]}";
        StudioPage saved = pageService.createOwned(TENANT, 1001L, 7L, "新页面", 1280, 720,
                null, null, content, "{\"type\":\"solid\"}");

        assertEquals(33L, saved.getId());
        assertEquals(21L, saved.getCanvasId());
        assertEquals("新页面", saved.getPageName());
        assertEquals(4, saved.getSortOrder());
        assertEquals(1280, saved.getWidth());
        assertEquals(720, saved.getHeight());
        assertEquals(0, saved.getRevision());
        assertEquals("1001", saved.getCreateBy());
        assertEquals("{\"type\":\"solid\"}", saved.getBackground());
        assertTrue(saved.getContent().contains("\"nodes\""));
        assertTrue(!saved.getContent().contains("\"events\""));
        verify(invalidator).evictProject(7L);
        ArgumentCaptor<StudioPage> cap = ArgumentCaptor.forClass(StudioPage.class);
        verify(repo).insert(cap.capture());
        assertEquals(21L, cap.getValue().getCanvasId());
    }

    /** studio.version.create：客户端上传 snapshot 模式按 legacy 同构校验/留档，pageId 可空，不再从 DB 取快照。 */
    @Test
    void versionCreateOwnedClientSnapshotModeSupportsOptionalPageId() {
        StudioVersionRepository versionRepo = mock(StudioVersionRepository.class);
        StudioPageApplicationService pageSvc = mock(StudioPageApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioVersionApplicationService versionService =
                new StudioVersionApplicationService(versionRepo, pageSvc, guard);
        when(versionRepo.selectListByProject(7L)).thenReturn(List.of());
        when(versionRepo.insert(any(StudioVersion.class))).thenAnswer(inv -> {
            StudioVersion row = inv.getArgument(0);
            row.setId(88L);
            return 1;
        });

        String snapshot = "{\"nodes\":[{\"id\":\"n1\"}]}";
        Long id = versionService.createSnapshotOwned(TENANT, 1001L, false, 7L, null, "改版前", snapshot, 1);

        assertEquals(88L, id);
        ArgumentCaptor<StudioVersion> cap = ArgumentCaptor.forClass(StudioVersion.class);
        verify(versionRepo).insert(cap.capture());
        assertEquals(7L, cap.getValue().getProjectId());
        assertEquals(null, cap.getValue().getPageId());
        assertEquals("改版前", cap.getValue().getVersionLabel());
        assertEquals(snapshot, cap.getValue().getSnapshot());
        assertEquals(1, cap.getValue().getNodeCount());
        assertEquals("1001", cap.getValue().getCreateBy());
        org.mockito.Mockito.verifyNoInteractions(pageSvc);

        // legacy 同构校验：空白 snapshot 拒绝
        ServiceException blank = assertThrows(ServiceException.class, () -> versionService
                .createSnapshotOwned(TENANT, 1001L, false, 7L, null, null, " ", null));
        assertTrue(blank.getMessage().contains("版本快照内容不能为空"));
    }

    /** studio.project.create：补齐 legacy 字段并创建默认画布与首屏页面（与 legacy insert 同构）。 */
    @Test
    void projectCreateOwnedMatchesLegacyInsertWithDefaultCanvasAndFirstPage() {
        StudioProjectRepository projectRepo = mock(StudioProjectRepository.class);
        StudioCanvasApplicationService canvasSvc = mock(StudioCanvasApplicationService.class);
        StudioPageApplicationService pageSvc = mock(StudioPageApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        when(projectRepo.insert(any(StudioProject.class))).thenAnswer(inv -> {
            StudioProject row = inv.getArgument(0);
            row.setId(55L);
            return 1;
        });
        when(canvasSvc.insert(any(StudioCanvas.class))).thenAnswer(inv -> {
            StudioCanvas canvas = inv.getArgument(0);
            canvas.setId(21L);
            return 21L;
        });
        StudioProjectApplicationService projectService = new StudioProjectApplicationService(projectRepo,
                pageSvc, canvasSvc, null, guard, null, null, null, null, null, null, null, null, null, null, null);

        StudioProject saved = projectService.createOwned(TENANT, 1001L, "新项目", null, "描述",
                "{\"defs\":[]}", 1600, 1000, null, "cover.png", "1");

        assertEquals(55L, saved.getId());
        assertEquals("design", saved.getProjectType());
        assertEquals("0", saved.getStatus());
        assertEquals("1", saved.getStarred());
        assertEquals(1600, saved.getCanvasWidth());
        assertEquals(1000, saved.getCanvasHeight());
        assertEquals("{\"defs\":[]}", saved.getLibraryJson());
        assertEquals("cover.png", saved.getCoverUrl());
        assertEquals(0, saved.getRevision());
        assertEquals("1001", saved.getCreateBy());
        ArgumentCaptor<StudioCanvas> canvasCap = ArgumentCaptor.forClass(StudioCanvas.class);
        verify(canvasSvc).insert(canvasCap.capture());
        assertEquals(55L, canvasCap.getValue().getProjectId());
        assertEquals("画布", canvasCap.getValue().getCanvasName());
        assertEquals(1600, canvasCap.getValue().getWidth());
        assertEquals(1000, canvasCap.getValue().getHeight());
        ArgumentCaptor<StudioPage> pageCap = ArgumentCaptor.forClass(StudioPage.class);
        verify(pageSvc).insert(pageCap.capture());
        assertEquals(55L, pageCap.getValue().getProjectId());
        assertEquals(21L, pageCap.getValue().getCanvasId());
        assertEquals("页面 1", pageCap.getValue().getPageName());
        assertEquals(1, pageCap.getValue().getSortOrder());
    }

    // ===================== 测试装配工具 =====================

    private void lookupInvocation(String requestKey) {
        invocationLookup.set(invocationStore.get(requestKey));
    }

    private void lookupHitl(String confirmCode) {
        hitlLookup.set(hitlStore.get(confirmCode));
    }

    private ActionGatewayActionService gateway(ActionExecutorPort executor) {
        when(executorProvider.getIfAvailable()).thenReturn(executor);
        @SuppressWarnings("unchecked")
        ObjectProvider<PolicyKernelActionPort> policyProvider = mock(ObjectProvider.class);
        when(policyProvider.getIfAvailable()).thenReturn(policyKernel);
        @SuppressWarnings("unchecked")
        ObjectProvider<EventBackboneActionPort> eventProvider = mock(ObjectProvider.class);
        when(eventProvider.getIfAvailable()).thenReturn(eventBackbone);
        return new ActionGatewayActionService(definitionMapper, invocationMapper, hitlMapper,
                new ObjectMapper(), executorProvider, policyProvider, eventProvider);
    }

    private static Map<String, Object> policyDecision(String decision) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("decisionId", 77L);
        out.put("decision", decision);
        out.put("reason", "policy matched");
        out.put("policy", "collab.policy@1.0.0");
        out.put("obligations", Map.of());
        return out;
    }

    private static Map<String, Object> patchArgs() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("pageId", "11");
        args.put("revision", 3);
        args.put("upserts", List.of(Map.of("id", "n1", "type", "TEXT", "name", "新节点", "left", 10,
                "top", 20, "width", 120, "height", 40, "rotate", 0, "props", Map.of("text", "新"))));
        args.put("deletes", List.of());
        args.put("view", Map.of("x", 1, "y", 2, "zoom", 1));
        return args;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> resultMap(Map<String, Object> outcome) {
        return (Map<String, Object>) outcome.get("result");
    }

    private static Long longValue(Object raw) {
        if (raw instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(String.valueOf(raw));
    }

    /** 模拟 OaActionGatewayImpl 的执行器：把 studio.page.patch 委派到真实页面领域服务。 */
    private ActionExecutorPort pageExecutor(AtomicInteger executions) {
        return new ActionExecutorPort() {
            @Override
            @SuppressWarnings("unchecked")
            public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                               String tenantId, Long userId) {
                executions.incrementAndGet();
                if ("studio.page.patch".equals(actionCode)) {
                    Long pageId = Long.valueOf(String.valueOf(args.get("pageId")));
                    Integer revision = ((Number) args.get("revision")).intValue();
                    List<Map<String, Object>> upserts = (List<Map<String, Object>>) args.get("upserts");
                    List<String> deletes = (List<String>) args.getOrDefault("deletes", List.of());
                    Map<String, Object> view = (Map<String, Object>) args.get("view");
                    int newRevision = service.patchOwned(tenantId, userId, false, pageId, revision,
                            upserts, deletes, view);
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("pageId", String.valueOf(pageId));
                    out.put("revision", newRevision);
                    out.put("patched", true);
                    return out;
                }
                if ("studio.page.update".equals(actionCode)) {
                    Long pageId = Long.valueOf(String.valueOf(args.get("pageId")));
                    Integer revision = ((Number) args.get("revision")).intValue();
                    int newRevision = service.updateOwned(tenantId, userId, false, pageId, revision,
                            (String) args.get("pageName"),
                            args.get("width") == null ? null : ((Number) args.get("width")).intValue(),
                            args.get("height") == null ? null : ((Number) args.get("height")).intValue(),
                            (String) args.get("background"), (String) args.get("content"));
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("pageId", String.valueOf(pageId));
                    out.put("revision", newRevision);
                    out.put("updated", true);
                    return out;
                }
                throw new UnsupportedOperationException("测试执行器未接入: " + actionCode);
            }

            @Override
            public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                                  String tenantId, Long userId) {
                throw new UnsupportedOperationException("测试不执行补偿");
            }
        };
    }
}
