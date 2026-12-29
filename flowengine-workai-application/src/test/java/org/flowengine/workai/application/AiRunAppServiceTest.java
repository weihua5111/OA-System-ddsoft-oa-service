package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.service.AiRunAppService;
import org.flowengine.workai.application.service.AiRunBlockComposer;
import org.flowengine.workai.application.service.AiRunPlanner;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.application.support.AiRunSpecCatalog;
import org.flowengine.workai.application.support.AiRunSpecCatalog.ActionSpec;
import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunApproval;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.port.AiRunRepository;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * P2-2b Agent Runtime 应用服务单测（内存仓储 + Mock 网关）：
 * 写步骤停步确认 → 审批（L2 自审批 / L3、L4 禁自审 / L4 双人 / 非授权 / 过期 / 并发仅执行一次）→
 * 以申请人身份执行一次；直接执行路径（L1）幂等；拒绝零写入；SSE 事件重放与归属校验；
 * create 校验与空计划兜底。
 */
@Tag("local")
class AiRunAppServiceTest {

    private static final String TENANT = "t1";

    private InMemoryRunRepo repo;
    private AiChatRepository chatRepo;
    private OaActionGateway gateway;
    private AiRunSpecCatalog catalog;
    private AiRunPlanner planner;
    private AiRunAppService service;
    private final AtomicLong ids = new AtomicLong(1000);

    @BeforeEach
    void setUp() {
        repo = new InMemoryRunRepo();
        chatRepo = mock(AiChatRepository.class);
        gateway = mock(OaActionGateway.class);
        catalog = new AiRunSpecCatalog("");
        planner = mock(AiRunPlanner.class);
        service = new AiRunAppService(repo, chatRepo, gateway, planner, new AiRunBlockComposer(), catalog,
                "workflow-copilot", 2, 8, 15000L);
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    // ==================== 写步骤确认与审批 ====================

    @Test
    void l2WriteStopsForConfirmationThenSelfApprovalExecutesOnceAsApplicant() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "请假申请");
        args.put("procKey", "leave");
        AgentRun seeded = seedAwaitingConfirm("workflow.instance.start", 100L, args);
        stubGatewaySuccess("trace-w-1", Map.of("instId", "9001", "sn", "WF-9001"));
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");

        // 1) CONFIRM：需人工审批（manifest requires_human_for 含 L2）→ awaiting_approval，尚未调用网关
        Map<String, Object> confirmBody = new LinkedHashMap<>();
        confirmBody.put("stepId", "s1");
        confirmBody.put("proposalId", "prop-s1");
        confirmBody.put("idempotencyKey", "idem-1");
        confirmBody.put("decision", "CONFIRM");
        Map<String, Object> v1 = service.confirm(applicant, seeded.getRunCode(), confirmBody);
        assertEquals("awaiting_approval", v1.get("status"));
        @SuppressWarnings("unchecked")
        Map<String, Object> pending = (Map<String, Object>) v1.get("pendingProposal");
        assertEquals("pending_approval", pending.get("state"));
        assertNotNull(pending.get("approvalId"));
        List<RunApproval> approvals = repo.listRunApprovalsByRun(TENANT, seeded.getRunCode());
        assertEquals(1, approvals.size());
        RunApproval ra = approvals.get(0);
        assertEquals("PENDING", ra.getStatus());
        assertEquals("L2", ra.getRisk());
        assertEquals(1, ra.getRequiredApprovals());
        assertTrue(ra.getResumeJson().contains("idem-1"), ra.getResumeJson());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 2) 同 idempotencyKey 重放：返回视图，不重复建审批
        Map<String, Object> replay = service.confirm(applicant, seeded.getRunCode(), confirmBody);
        assertEquals("awaiting_approval", replay.get("status"));
        assertEquals(1, repo.listRunApprovalsByRun(TENANT, seeded.getRunCode()).size());

        // 3) 不同 idempotencyKey 对同一提案：冲突 409
        Map<String, Object> conflict = new LinkedHashMap<>(confirmBody);
        conflict.put("idempotencyKey", "idem-1b");
        ServiceException ce = assertThrows(ServiceException.class,
                () -> service.confirm(applicant, seeded.getRunCode(), conflict));
        assertTrue(ce.getMessage().contains("AI_RUN_CONFLICT"), ce.getMessage());
        assertEquals(409, ce.getCode());

        // 4) L2 允许申请人自审批：通过后以申请人身份执行一次，审批单 EXECUTED
        service.approveRun(applicant, ra.getId());
        ArgumentCaptor<Map<String, Object>> argsCaptor = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<String> idemCaptor = ArgumentCaptor.forClass(String.class);
        verify(gateway, times(1)).invokeActionRunConfirmed(eq(TENANT), eq(100L),
                eq("workflow.instance.start"), any(), argsCaptor.capture(), idemCaptor.capture(), eq(true),
                eq(seeded.getRunCode()), eq("s1"), eq("prop-s1"), anyString(), eq(false));
        assertEquals("请假申请", argsCaptor.getValue().get("title"));
        assertEquals("workflow.instance.start:" + seeded.getRunCode() + ":s1", idemCaptor.getValue());

        RunApproval done = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("EXECUTED", done.getStatus());
        assertEquals(100L, done.getApproverId());
        assertEquals("trace-w-1", done.getResultActionTraceId());
        AgentRun run = repo.findRunByCode(TENANT, seeded.getRunCode());
        assertEquals("completed", run.getStatus());
        assertNull(run.getPendingProposalJson());
        assertTrue(run.getSummary().contains("已执行"), run.getSummary());
        assertTrue(run.getStateJson().contains("D3WorkflowInstance"), run.getStateJson());

        // 5) 已完成后再次审批：幂等返回，不再执行
        service.approveRun(applicant, ra.getId());
        verify(gateway, times(1)).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 6) 事件序列：待审批 → 执行结果 → 完成，且携带 approvalId / traceId
        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 100);
        List<String> types = events.stream().map(RunEvent::eventType).toList();
        assertEquals(List.of("approval.required", "tool.completed", "run.completed"), types);
        assertTrue(events.get(0).payloadJson().contains("pending_approval"));
        assertTrue(events.get(0).payloadJson().contains(String.valueOf(ra.getId())));
        assertTrue(events.get(1).payloadJson().contains("trace-w-1"));
        assertTrue(events.get(1).payloadJson().contains("\"dataReady\":true"));
    }

    @Test
    void l3ApprovalRejectsApplicantEvenWhenAdminAndExecutesOnlyAfterOtherApprover() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "L3 写动作");
        RunApproval ra = seedPendingApproval("run-l3-1", 100L, "L3", 1, "workflow.instance.start", args, null);
        stubGatewaySuccess("trace-l3", Map.of("instId", "9100"));
        AiContext applicantAdmin = new AiContext(TENANT, 100L, 1L, true, "127.0.0.1");
        AiContext nonAdminOther = new AiContext(TENANT, 300L, 1L, false, "127.0.0.1");
        AiContext adminApprover = new AiContext(TENANT, 201L, 1L, true, "127.0.0.1");

        ServiceException self = assertThrows(ServiceException.class, () -> service.approveRun(applicantAdmin, ra.getId()));
        assertEquals(403, self.getCode());
        assertTrue(self.getMessage().contains("AI_APPROVAL_FORBIDDEN"), self.getMessage());

        ServiceException unauth = assertThrows(ServiceException.class, () -> service.approveRun(nonAdminOther, ra.getId()));
        assertEquals(403, unauth.getCode());
        assertTrue(unauth.getMessage().contains("AI_APPROVAL_FORBIDDEN"), unauth.getMessage());

        ServiceException selfReject = assertThrows(ServiceException.class,
                () -> service.rejectRun(applicantAdmin, ra.getId(), "自己驳回"));
        assertEquals(403, selfReject.getCode());

        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        service.approveRun(adminApprover, ra.getId());
        RunApproval done = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("EXECUTED", done.getStatus());
        assertEquals(201L, done.getApproverId());
        AgentRun run = repo.findRunByCode(TENANT, "run-l3-1");
        assertEquals("completed", run.getStatus());
        verify(gateway, times(1)).invokeActionRunConfirmed(eq(TENANT), eq(100L), anyString(), any(), anyMap(),
                anyString(), eq(true), eq("run-l3-1"), eq("s1"), eq("prop-s1"), anyString(), eq(false));
    }

    @Test
    void l4ApprovalRequiresTwoDifferentApproversAndCountsSameApproverOnce() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "L4 高风险");
        RunApproval ra = seedPendingApproval("run-l4-1", 100L, "L4", 2, "workflow.instance.start", args, null);
        stubGatewaySuccess("trace-l4", Map.of("instId", "9200"));
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        AiContext adminA = new AiContext(TENANT, 201L, 1L, true, "127.0.0.1");
        AiContext adminB = new AiContext(TENANT, 202L, 1L, true, "127.0.0.1");

        ServiceException self = assertThrows(ServiceException.class, () -> service.approveRun(applicant, ra.getId()));
        assertEquals(403, self.getCode());
        assertTrue(self.getMessage().contains("AI_APPROVAL_FORBIDDEN"));

        // 第一位审批人通过：保持 PENDING，review_round=1，未执行
        service.approveRun(adminA, ra.getId());
        RunApproval afterA = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("PENDING", afterA.getStatus());
        assertEquals(1, afterA.getReviewRound());
        assertEquals("201", afterA.getApproverIds());
        assertEquals("awaiting_approval", repo.findRunByCode(TENANT, "run-l4-1").getStatus());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 同一审批人重复审批：不推进轮次、不执行
        service.approveRun(adminA, ra.getId());
        RunApproval afterAa = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("PENDING", afterAa.getStatus());
        assertEquals(1, afterAa.getReviewRound());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 第二位不同审批人通过：APPROVED → 执行一次 → EXECUTED
        service.approveRun(adminB, ra.getId());
        RunApproval done = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("EXECUTED", done.getStatus());
        assertEquals(2, done.getReviewRound());
        assertEquals("201,202", done.getApproverIds());
        assertEquals(202L, done.getApproverId());
        assertEquals("completed", repo.findRunByCode(TENANT, "run-l4-1").getStatus());
        verify(gateway, times(1)).invokeActionRunConfirmed(eq(TENANT), eq(100L), anyString(), any(), anyMap(),
                anyString(), eq(true), eq("run-l4-1"), eq("s1"), eq("prop-s1"), anyString(), eq(false));
    }

    @Test
    void l2ApprovalForbidsUnrelatedNonAdminApprover() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "L2");
        RunApproval ra = seedPendingApproval("run-l2-unauth", 100L, "L2", 1, "workflow.instance.start", args, null);
        AiContext other = new AiContext(TENANT, 300L, 1L, false, "127.0.0.1");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.approveRun(other, ra.getId()));
        assertEquals(403, ex.getCode());
        assertTrue(ex.getMessage().contains("AI_APPROVAL_FORBIDDEN"));
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void expiredApprovalReturns409FailsRunAndNeverExecutes() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "过期");
        RunApproval ra = seedPendingApproval("run-exp-1", 100L, "L2", 1, "workflow.instance.start", args,
                LocalDateTime.now().minusMinutes(5));
        doAnswer(inv -> {
            repo.expireApprovals(TENANT);
            return null;
        }).when(chatRepo).expireApprovals(TENANT);
        AiContext admin = new AiContext(TENANT, 201L, 1L, true, "127.0.0.1");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.approveRun(admin, ra.getId()));
        assertEquals(409, ex.getCode());
        assertTrue(ex.getMessage().contains("ACTION_APPROVAL_EXPIRED"), ex.getMessage());
        AgentRun run = repo.findRunByCode(TENANT, "run-exp-1");
        assertEquals("failed", run.getStatus());
        assertEquals("ACTION_APPROVAL_EXPIRED", run.getErrorCode());
        assertFalse(run.isErrorRetryable());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 过期审批单驳回同样 409 且不执行
        RunApproval ra2 = seedPendingApproval("run-exp-2", 100L, "L2", 1, "workflow.instance.start", args,
                LocalDateTime.now().minusMinutes(5));
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> service.rejectRun(admin, ra2.getId(), "过期驳回"));
        assertEquals(409, ex2.getCode());
        assertTrue(ex2.getMessage().contains("ACTION_APPROVAL_EXPIRED"), ex2.getMessage());
        assertEquals("failed", repo.findRunByCode(TENANT, "run-exp-2").getStatus());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void concurrentApproveExecutesExactlyOnce() throws Exception {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "并发");
        RunApproval ra = seedPendingApproval("run-race-1", 100L, "L2", 1, "workflow.instance.start", args, null);
        stubGatewaySuccess("trace-race", Map.of("instId", "9300"));
        AiContext adminA = new AiContext(TENANT, 201L, 1L, true, "127.0.0.1");
        AiContext adminB = new AiContext(TENANT, 202L, 1L, true, "127.0.0.1");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (AiContext ctx : List.of(adminA, adminB)) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(3, TimeUnit.SECONDS);
                    try {
                        service.approveRun(ctx, ra.getId());
                        return "OK";
                    } catch (ServiceException e) {
                        return "ERR:" + e.getCode() + ":" + e.getMessage();
                    }
                }));
            }
            assertTrue(ready.await(3, TimeUnit.SECONDS));
            go.countDown();
            int ok = 0;
            int conflict = 0;
            for (Future<String> f : futures) {
                String r = f.get(5, TimeUnit.SECONDS);
                if ("OK".equals(r)) {
                    ok++;
                } else if (r.contains("409")) {
                    conflict++;
                } else {
                    throw new AssertionError("意外结果: " + r);
                }
            }
            assertEquals(1, ok, "只允许一个审批人推进并执行");
            assertEquals(1, conflict, "另一并发审批应收到已处理 409");
        } finally {
            pool.shutdownNow();
        }
        verify(gateway, times(1)).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());
        assertEquals("EXECUTED", repo.findRunApproval(TENANT, ra.getId()).getStatus());
        assertEquals("completed", repo.findRunByCode(TENANT, "run-race-1").getStatus());
    }

    @Test
    void rejectedApprovalCompletesRunAsRejectedWithoutExecuting() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "驳回");
        RunApproval ra = seedPendingApproval("run-rej-1", 100L, "L2", 1, "workflow.instance.start", args, null);
        AiContext admin = new AiContext(TENANT, 201L, 1L, true, "127.0.0.1");
        service.rejectRun(admin, ra.getId(), "金额不对");
        RunApproval rejected = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("REJECTED", rejected.getStatus());
        assertEquals("金额不对", rejected.getRejectReason());
        AgentRun run = repo.findRunByCode(TENANT, "run-rej-1");
        assertEquals("completed", run.getStatus());
        assertTrue(run.getSummary().contains("审批被驳回"), run.getSummary());
        assertTrue(run.getSummary().contains("金额不对"), run.getSummary());
        assertTrue(run.getOutputText().contains("审批被驳回"));
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void confirmRejectDecisionCreatesNoApprovalAndWritesNothing() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "不确认");
        AgentRun seeded = seedAwaitingConfirm("workflow.instance.start", 100L, args);
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("stepId", "s1");
        body.put("proposalId", "prop-s1");
        body.put("idempotencyKey", "idem-rej");
        body.put("decision", "REJECT");
        Map<String, Object> view = service.confirm(applicant, seeded.getRunCode(), body);
        assertEquals("completed", view.get("status"));
        assertTrue(String.valueOf(view.get("summary")).startsWith("用户拒绝，未执行："), String.valueOf(view.get("summary")));
        assertNull(view.get("pendingProposal"));
        assertTrue(repo.listRunApprovalsByRun(TENANT, seeded.getRunCode()).isEmpty());
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        // 重复提交同一确认（同 key）幂等返回
        Map<String, Object> replay = service.confirm(applicant, seeded.getRunCode(), body);
        assertEquals("completed", replay.get("status"));
    }

    @Test
    void directExecutionForL1WriteClaimsOnceAndIsIdempotentOnConfirm() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("modelJson", "{\"name\":\"demo\"}");
        AgentRun seeded = seedAwaitingConfirm("d30101.save", 100L, args);
        stubGatewaySuccess("trace-save", Map.of("id", "m-1"));
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("stepId", "s1");
        body.put("proposalId", "prop-s1");
        body.put("idempotencyKey", "idem-save");
        body.put("decision", "CONFIRM");

        Map<String, Object> view = service.confirm(applicant, seeded.getRunCode(), body);
        assertEquals("completed", view.get("status"));
        assertNull(view.get("pendingProposal"));
        List<RunApproval> approvals = repo.listRunApprovalsByRun(TENANT, seeded.getRunCode());
        assertEquals(1, approvals.size());
        assertEquals("EXECUTED", approvals.get(0).getStatus());
        assertEquals("trace-save", approvals.get(0).getResultActionTraceId());
        assertTrue(repo.findRunByCode(TENANT, seeded.getRunCode()).getStateJson().contains("workflowObject"));

        // 同 key 重放：幂等，不重复执行
        service.confirm(applicant, seeded.getRunCode(), body);
        verify(gateway, times(1)).invokeActionRunConfirmed(eq(TENANT), eq(100L), eq("d30101.save"), any(),
                anyMap(), eq("d30101.save:" + seeded.getRunCode() + ":s1"), eq(true), eq(seeded.getRunCode()),
                eq("s1"), eq("prop-s1"), eq("d30101.save:" + seeded.getRunCode() + ":s1"), eq(false));

        // 不同 key：冲突 409
        Map<String, Object> conflict = new LinkedHashMap<>(body);
        conflict.put("idempotencyKey", "idem-save-2");
        ServiceException ce = assertThrows(ServiceException.class,
                () -> service.confirm(applicant, seeded.getRunCode(), conflict));
        assertEquals(409, ce.getCode());
        assertTrue(ce.getMessage().contains("AI_RUN_CONFLICT"), ce.getMessage());
    }

    @Test
    void writeExecutionFailureMarksApprovalExecutionFailedAndRunFailed() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "执行失败");
        AgentRun seeded = seedAwaitingConfirm("workflow.instance.start", 100L, args);
        when(gateway.invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(), anyString(),
                anyBoolean(), anyString(), anyString(), anyString(), anyString(), any())).thenReturn(Map.of(
                "status", "FAILED", "code", "ACTION_POLICY_DENIED", "message", "策略拒绝"));
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("stepId", "s1");
        body.put("proposalId", "prop-s1");
        body.put("idempotencyKey", "idem-fail");
        body.put("decision", "CONFIRM");
        service.confirm(applicant, seeded.getRunCode(), body);
        RunApproval ra = repo.listRunApprovalsByRun(TENANT, seeded.getRunCode()).get(0);
        service.approveRun(applicant, ra.getId());

        RunApproval failed = repo.findRunApproval(TENANT, ra.getId());
        assertEquals("EXECUTION_FAILED", failed.getStatus());
        assertEquals("策略拒绝", failed.getErrorMessage());
        AgentRun run = repo.findRunByCode(TENANT, seeded.getRunCode());
        assertEquals("failed", run.getStatus());
        assertEquals("ACTION_POLICY_DENIED", run.getErrorCode());
        assertFalse(run.isErrorRetryable());
        assertTrue(repo.listEvents(TENANT, run.getId(), 0, 100).stream()
                .anyMatch(e -> "run.failed".equals(e.eventType()) && e.payloadJson().contains("ACTION_POLICY_DENIED")));

        // 失败后再次审批：终态幂等返回，不再重复执行
        service.approveRun(applicant, ra.getId());
        verify(gateway, times(1)).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void cancelRunCancelsPendingApprovalsAndIsIdempotent() {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "取消");
        RunApproval ra = seedPendingApproval("run-cancel-1", 100L, "L2", 1, "workflow.instance.start", args, null);
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        AiContext other = new AiContext(TENANT, 300L, 1L, false, "127.0.0.1");
        ServiceException forbidden = assertThrows(ServiceException.class,
                () -> service.cancel(other, "run-cancel-1", Map.of("reason", "x")));
        assertEquals(403, forbidden.getCode());
        assertTrue(forbidden.getMessage().contains("AI_RUN_FORBIDDEN"));

        Map<String, Object> view = service.cancel(applicant, "run-cancel-1", Map.of("reason", "不需要了"));
        assertEquals("cancelled", view.get("status"));
        assertEquals("CANCELLED", repo.findRunApproval(TENANT, ra.getId()).getStatus());
        assertTrue(repo.listEvents(TENANT, repo.findRunByCode(TENANT, "run-cancel-1").getId(), 0, 100).stream()
                .anyMatch(e -> "run.cancelled".equals(e.eventType()) && e.payloadJson().contains("不需要了")));
        // 终态再取消幂等
        Map<String, Object> again = service.cancel(applicant, "run-cancel-1", Map.of());
        assertEquals("cancelled", again.get("status"));
    }

    // ==================== SSE 重放 / 归属 ====================

    @Test
    void eventsReplayAfterSeqAndOwnershipEnforced() {
        AgentRun run = baseRun(7001L, "run-events-1", 100L, "completed");
        repo.insertRun(TENANT, run);
        repo.appendEvent(TENANT, run.getId(), "run.started", "{\"type\":\"run.started\"}");
        repo.appendEvent(TENANT, run.getId(), "plan.created", "{\"type\":\"plan.created\"}");
        repo.appendEvent(TENANT, run.getId(), "run.completed", "{\"type\":\"run.completed\"}");
        AiContext applicant = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        AiContext other = new AiContext(TENANT, 300L, 1L, false, "127.0.0.1");

        List<RunEvent> replay = service.eventsAfter(applicant, "run-events-1", 1);
        assertEquals(2, replay.size());
        assertEquals(2, replay.get(0).seq());
        assertEquals("plan.created", replay.get(0).eventType());
        assertEquals(3, replay.get(1).seq());
        assertEquals("run.completed", replay.get(1).eventType());
        assertEquals(3, repo.findRunByCode(TENANT, "run-events-1").getNextSeq());
        assertEquals("run-events-1", service.streamRun(applicant, "run-events-1").getRunCode());

        ServiceException forbidden = assertThrows(ServiceException.class,
                () -> service.eventsAfter(other, "run-events-1", 0));
        assertEquals(403, forbidden.getCode());
        assertTrue(forbidden.getMessage().contains("AI_RUN_FORBIDDEN"));
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.streamRun(applicant, "run-not-exists"));
        assertEquals(404, missing.getCode());
        assertTrue(missing.getMessage().contains("AI_RUN_NOT_FOUND"));
    }

    // ==================== create 校验与异步引擎 ====================

    @Test
    void createValidatesInputAndUnknownAgentAndConversationOwnership() {
        AiContext ctx = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        ServiceException blank = assertThrows(ServiceException.class, () -> service.create(ctx, Map.of("prompt", " ")));
        assertEquals(422, blank.getCode());
        assertTrue(blank.getMessage().contains("AI_RUN_INPUT_INVALID"));
        ServiceException mode = assertThrows(ServiceException.class,
                () -> service.create(ctx, Map.of("prompt", "hi", "mode", "turbo")));
        assertEquals(422, mode.getCode());
        ServiceException agent = assertThrows(ServiceException.class,
                () -> service.create(ctx, Map.of("prompt", "hi", "agent", "no-such-agent")));
        assertEquals(422, agent.getCode());
        assertTrue(agent.getMessage().contains("AI_RUN_INPUT_INVALID"));
        when(chatRepo.findConversation(TENANT, 555L)).thenReturn(null);
        ServiceException conv = assertThrows(ServiceException.class,
                () -> service.create(ctx, Map.of("prompt", "hi", "conversationId", "555")));
        assertEquals(403, conv.getCode());
        assertTrue(conv.getMessage().contains("AI_RUN_FORBIDDEN"));
    }

    @Test
    void engineWritePlanStopsAtAwaitingConfirmWithZeroWrites() throws Exception {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", "请假申请");
        args.put("procKey", "leave");
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("stepId", "s1");
        step.put("capabilityId", "workflow.instance.start");
        step.put("args", args);
        step.put("reason", "用户申请发起流程");
        when(planner.plan(eq(TENANT), eq("auto"), anyString(), anyMap(), any())).thenReturn(
                new AiRunPlanner.PlanResult(List.of(step), AiRunPlanner.DETERMINISTIC_PLANNER_ID, null, null,
                        AiRunPlanner.PROMPT_VERSION, false, 0, 0));
        AiContext ctx = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prompt", "发起流程 标题：请假申请 procKey：leave");
        body.put("mode", "auto");
        body.put("client", "web");
        String runCode = String.valueOf(service.create(ctx, body).get("runId"));

        AgentRun run = null;
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            run = repo.findRunByCode(TENANT, runCode);
            if (run != null && "awaiting_confirm".equals(run.getStatus())) {
                break;
            }
            Thread.sleep(30);
        }
        assertNotNull(run);
        assertEquals("awaiting_confirm", run.getStatus());
        assertNotNull(run.getPendingProposalJson());
        assertTrue(run.getPendingProposalJson().contains("\"state\":\"pending_confirmation\""));
        assertTrue(run.getPendingProposalJson().contains("\"proposalId\"") || run.getPendingProposalJson().contains("\"id\":\"prop-s1\""));
        assertTrue(repo.listRunApprovalsByRun(TENANT, runCode).isEmpty(), "停步确认阶段不得创建审批单");
        verify(gateway, never()).invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), any());

        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 100);
        List<String> types = events.stream().map(RunEvent::eventType).toList();
        assertEquals(List.of("run.started", "plan.created", "tool.started", "tool.completed", "approval.required",
                "block.upsert"), types);
        String completed = events.get(3).payloadJson();
        assertTrue(completed.contains("\"dataReady\":false"), completed);
        assertTrue(completed.contains("\"data\":null"), completed);
        assertTrue(completed.contains("\"actionProposal\":{"), completed);
        assertTrue(completed.contains("\"traceId\":null"), completed);
        assertTrue(completed.contains("该操作为写操作"), completed);
        String required = events.get(4).payloadJson();
        assertTrue(required.contains("pending_confirmation"), required);
        assertTrue(required.contains("prop-s1"), required);
    }

    @Test
    void createRunsEmptyPlanAsyncCompletesAndClientRequestIdIsIdempotent() throws Exception {
        when(planner.plan(eq(TENANT), eq("auto"), anyString(), anyMap(), any())).thenReturn(
                new AiRunPlanner.PlanResult(List.of(), AiRunPlanner.DETERMINISTIC_PLANNER_ID, null, null,
                        AiRunPlanner.PROMPT_VERSION, false, 0, 0));
        AiContext ctx = new AiContext(TENANT, 100L, 1L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prompt", "你好");
        body.put("mode", "auto");
        body.put("client", "web");
        body.put("clientRequestId", "req-1");
        Map<String, Object> created = service.create(ctx, body);
        String runCode = String.valueOf(created.get("runId"));
        assertTrue(runCode.startsWith("run-"), runCode);
        assertEquals("planning", created.get("status"));

        // 幂等：同 clientRequestId 返回同一 runCode，不新建 run
        Map<String, Object> replay = service.create(ctx, body);
        assertEquals(runCode, replay.get("runId"));

        AgentRun run = null;
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            run = repo.findRunByCode(TENANT, runCode);
            if (run != null && "completed".equals(run.getStatus())) {
                break;
            }
            Thread.sleep(30);
        }
        assertNotNull(run);
        assertEquals("completed", run.getStatus(), "空计划应正常完成（不假装有数据）");
        assertTrue(run.getSummary().contains("未获取到数据"), run.getSummary());
        List<RunEvent> events = repo.listEvents(TENANT, run.getId(), 0, 100);
        assertEquals(List.of("run.started", "plan.created", "run.completed"),
                events.stream().map(RunEvent::eventType).toList());
        assertTrue(events.get(2).payloadJson().contains("未获取到数据"));
    }

    // ==================== R3：异步 run 线程身份透传 + 列表口径文案 ====================

    @Test
    void asyncReadStepRunsAsRunOwnerNotCallerThreadAndReportsBusinessTotal() throws Exception {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("stepId", "s1");
        step.put("capabilityId", "workflow.todo.list");
        step.put("args", new LinkedHashMap<String, Object>());
        step.put("reason", "查看我的待办");
        when(planner.plan(eq("000000"), eq("auto"), anyString(), anyMap(), any())).thenReturn(
                new AiRunPlanner.PlanResult(List.of(step), AiRunPlanner.DETERMINISTIC_PLANNER_ID, null, null,
                        AiRunPlanner.PROMPT_VERSION, false, 0, 0));
        List<List<Object>> runAsCalls = new ArrayList<>();
        when(gateway.runAsApplicant(anyString(), anyLong(), any())).thenAnswer(inv -> {
            runAsCalls.add(List.of(inv.getArgument(0), inv.getArgument(1)));
            java.util.function.Supplier<?> work = inv.getArgument(2);
            return work.get();
        });
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dataReady", true);
        data.put("count", 41);
        data.put("returned", 10);
        data.put("todos", List.of(Map.of("taskId", "88001", "taskName", "请假审批", "instId", "HEX-1")));
        data.put("sourceRefs", List.of(Map.of("kind", "query", "id", "workflow.todo.list")));
        when(gateway.invokeAction(anyString(), anyLong(), anyString(), any(), anyMap(), anyString(), anyBoolean(),
                any(), anyBoolean()))
                .thenReturn(new LinkedHashMap<>(Map.of("status", "SUCCESS", "traceId", "tr-1", "invocationId", "inv-1",
                        "result", data)));

        AiContext ctx = new AiContext("000000", 2126550245974179842L, 3L, false, "127.0.0.1");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prompt", "查看我的待办");
        body.put("mode", "auto");
        body.put("client", "web");
        String runCode = String.valueOf(service.create(ctx, body).get("runId"));

        AgentRun run = null;
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            run = repo.findRunByCode("000000", runCode);
            if (run != null && "completed".equals(run.getStatus())) {
                break;
            }
            Thread.sleep(30);
        }
        assertNotNull(run);
        assertEquals("completed", run.getStatus());
        assertEquals(1, runAsCalls.size(), "读步骤必须在 runAsApplicant(run 租户, run.userId) 内执行");
        assertEquals("000000", runAsCalls.get(0).get(0));
        assertEquals(2126550245974179842L, runAsCalls.get(0).get(1));

        ArgumentCaptor<String> tenantCap = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> uidCap = ArgumentCaptor.forClass(Long.class);
        verify(gateway, times(1)).invokeAction(tenantCap.capture(), uidCap.capture(), eq("workflow.todo.list"),
                any(), anyMap(), eq(runCode + ":s1:read"), eq(true), any(), eq(false));
        assertEquals("000000", tenantCap.getValue());
        assertEquals(2126550245974179842L, uidCap.getValue(),
                "异步线程内必须从 fe_ai_run.user_id 还原真实用户（非 admin、19 位长整型 id），不得丢成 null/0");
        assertNotNull(run.getSummary());
        assertTrue(run.getSummary().contains("我的待办"), "summary=" + run.getSummary());
        assertTrue(run.getSummary().contains("共 41 条，本次返回 10 条"),
                "count=业务总数 41 且 > 本页 10 时，文案必须是「共 N 条，本次返回 M 条」: " + run.getSummary());
    }

    // ==================== helpers ====================

    private void stubGatewaySuccess(String traceId, Map<String, Object> result) {
        when(gateway.invokeActionRunConfirmed(anyString(), anyLong(), anyString(), any(), anyMap(), anyString(),
                anyBoolean(), anyString(), anyString(), anyString(), anyString(), any()))
                .thenReturn(new LinkedHashMap<>(Map.of("status", "SUCCESS", "traceId", traceId,
                        "invocationId", "inv-" + traceId, "result", result)));
    }

    private AgentRun seedAwaitingConfirm(String cap, long applicant, Map<String, Object> args) {
        ActionSpec spec = catalog.action(cap);
        assertNotNull(spec, "动作契约必须存在: " + cap);
        long id = ids.incrementAndGet();
        String runCode = "run-test-" + id;
        String stepJson = "[{\"stepId\":\"s1\",\"capabilityId\":\"" + cap + "\",\"args\":" + AiJson.toJson(args)
                + ",\"reason\":\"test\"}]";
        Map<String, Object> pending = new LinkedHashMap<>();
        pending.put("id", "prop-s1");
        pending.put("stepId", "s1");
        pending.put("capabilityId", cap);
        pending.put("actionLabel", spec.displayName());
        pending.put("params", args);
        pending.put("paramsPreview", args);
        pending.put("riskLevel", "L1".equals(spec.risk()) ? "LOW" : ("L2".equals(spec.risk()) ? "MID" : "HIGH"));
        pending.put("approvalRoute", "/workai/my/approvals");
        pending.put("idempotencyKey", cap + ":" + runCode + ":s1");
        pending.put("sourceRefs", List.of());
        pending.put("reason", "test");
        pending.put("state", "pending_confirmation");
        AgentRun run = baseRun(id, runCode, applicant, "awaiting_confirm");
        run.setPlanJson(stepJson);
        run.setPendingProposalJson(AiJson.toJson(pending));
        run.setStateJson("{\"sourceRefs\":[],\"notes\":[],\"planIndex\":0,\"nextIndex\":1}");
        repo.insertRun(TENANT, run);
        return run;
    }

    private RunApproval seedPendingApproval(String runCode, long applicant, String risk, int required,
                                            String toolCode, Map<String, Object> args, LocalDateTime expireTime) {
        long runId = ids.incrementAndGet();
        long approvalId = ids.incrementAndGet();
        Map<String, Object> pending = new LinkedHashMap<>();
        pending.put("id", "prop-s1");
        pending.put("stepId", "s1");
        pending.put("capabilityId", toolCode);
        pending.put("actionLabel", toolCode);
        pending.put("params", args);
        pending.put("paramsPreview", args);
        pending.put("riskLevel", "L4".equals(risk) || "L3".equals(risk) ? "HIGH" : "MID");
        pending.put("approvalRoute", "/workai/my/approvals");
        pending.put("idempotencyKey", toolCode + ":" + runCode + ":s1");
        pending.put("sourceRefs", List.of());
        pending.put("reason", "test");
        pending.put("state", "pending_approval");
        pending.put("approvalId", String.valueOf(approvalId));

        AgentRun run = baseRun(runId, runCode, applicant, "awaiting_approval");
        run.setPlanJson("[{\"stepId\":\"s1\",\"capabilityId\":\"" + toolCode + "\",\"args\":"
                + AiJson.toJson(args) + ",\"reason\":\"test\"}]");
        run.setPendingProposalJson(AiJson.toJson(pending));
        run.setStateJson("{\"sourceRefs\":[],\"notes\":[],\"planIndex\":0,\"nextIndex\":1}");
        repo.insertRun(TENANT, run);

        RunApproval ra = new RunApproval();
        ra.setId(approvalId);
        ra.setRunId(runId);
        ra.setRunCode(runCode);
        ra.setUserId(applicant);
        ra.setDeptId(1L);
        ra.setToolCode(toolCode);
        ra.setToolName(toolCode);
        ra.setParamsJson(AiJson.toJson(args));
        ra.setParamsDigest("digest");
        ra.setSummary("summary");
        ra.setStatus("PENDING");
        ra.setStepId("s1");
        ra.setProposalId("prop-s1");
        ra.setIdempotencyKey(toolCode + ":" + runCode + ":s1");
        ra.setRisk(risk);
        ra.setRequiredApprovals(required);
        ra.setReviewRound(0);
        ra.setExpireTime(expireTime == null ? LocalDateTime.now().plusHours(24) : expireTime);
        ra.setCreateTime(LocalDateTime.now());
        ra.setResumeJson("{\"confirmIdempotencyKey\":\"idem-seed\",\"confirmStepId\":\"s1\","
                + "\"confirmProposalId\":\"prop-s1\",\"confirmDecision\":\"CONFIRM\"}");
        repo.insertRunApproval(TENANT, ra);
        return ra;
    }

    private AgentRun baseRun(long id, String runCode, long applicant, String status) {
        AgentRun run = new AgentRun();
        run.setId(id);
        run.setRunCode(runCode);
        run.setUserId(applicant);
        run.setTriggerType("RUN");
        run.setStatus(status);
        run.setRunMode("auto");
        run.setAgentCode("workflow-copilot");
        run.setInputText("test prompt");
        run.setStateJson("{\"sourceRefs\":[],\"notes\":[]}");
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("mode", "auto");
        meta.put("planner", AiRunPlanner.DETERMINISTIC_PLANNER_ID);
        meta.put("provider", null);
        meta.put("model", null);
        meta.put("promptVersion", AiRunPlanner.PROMPT_VERSION);
        meta.put("startedAt", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        meta.put("completedAt", null);
        meta.put("elapsedMs", 0);
        meta.put("stepCount", 1);
        meta.put("repairedPlan", false);
        run.setMetaJson(AiJson.toJson(meta));
        run.setCreateTime(LocalDateTime.now());
        return run;
    }

    /** 内存版 AiRunRepository（CAS/条件更新语义与 JdbcAiRunRepository SQL 保持一致）。 */
    static final class InMemoryRunRepo implements AiRunRepository {
        private final Map<Long, AgentRun> runs = new LinkedHashMap<>();
        private final Map<Long, RunApproval> approvals = new LinkedHashMap<>();
        private final Map<Long, List<RunEvent>> events = new LinkedHashMap<>();
        private final Map<Long, Integer> seqs = new LinkedHashMap<>();
        private long eventId = 1;

        @Override
        public synchronized void insertRun(String tenantId, AgentRun run) {
            runs.put(run.getId(), copyRun(run));
        }

        @Override
        public synchronized AgentRun findRun(String tenantId, Long id) {
            AgentRun r = runs.get(id);
            return r == null ? null : copyRun(r);
        }

        @Override
        public synchronized AgentRun findRunByCode(String tenantId, String runCode) {
            for (AgentRun r : runs.values()) {
                if (runCode != null && runCode.equals(r.getRunCode())) {
                    return copyRun(r);
                }
            }
            return null;
        }

        @Override
        public synchronized AgentRun findRunByClientRequest(String tenantId, Long userId, String clientRequestId) {
            for (AgentRun r : runs.values()) {
                if (Objects.equals(r.getUserId(), userId) && clientRequestId != null
                        && clientRequestId.equals(r.getClientRequestId())) {
                    return copyRun(r);
                }
            }
            return null;
        }

        @Override
        public synchronized int updateRun(String tenantId, AgentRun run) {
            AgentRun old = runs.get(run.getId());
            if (old == null) {
                return 0;
            }
            AgentRun cur = copyRun(run);
            cur.setNextSeq(Math.max(cur.getNextSeq(), old.getNextSeq()));
            runs.put(run.getId(), cur);
            return 1;
        }

        @Override
        public BigDecimal costSince(String tenantId, String agentCode, LocalDateTime since) {
            return BigDecimal.ZERO;
        }

        @Override
        public synchronized int appendEvent(String tenantId, Long runId, String eventType, String payloadJson) {
            int seq = seqs.getOrDefault(runId, 0) + 1;
            seqs.put(runId, seq);
            events.computeIfAbsent(runId, k -> new ArrayList<>())
                    .add(new RunEvent(eventId++, runId, seq, eventType, payloadJson, LocalDateTime.now()));
            AgentRun stored = runs.get(runId);
            if (stored != null) {
                stored.setNextSeq(Math.max(stored.getNextSeq(), seq));
            }
            return seq;
        }

        @Override
        public synchronized List<RunEvent> listEvents(String tenantId, Long runId, int afterSeq, int limit) {
            List<RunEvent> out = new ArrayList<>();
            for (RunEvent e : events.getOrDefault(runId, List.of())) {
                if (e.seq() > afterSeq && out.size() < Math.max(1, limit)) {
                    out.add(e);
                }
            }
            return out;
        }

        @Override
        public synchronized void insertRunApproval(String tenantId, RunApproval approval) {
            approvals.put(approval.getId(), copyApproval(approval));
        }

        @Override
        public synchronized RunApproval findRunApproval(String tenantId, Long id) {
            RunApproval a = approvals.get(id);
            return a == null ? null : copyApproval(a);
        }

        @Override
        public synchronized List<RunApproval> listRunApprovalsByRun(String tenantId, String runCode) {
            List<RunApproval> out = new ArrayList<>();
            for (RunApproval a : approvals.values()) {
                if (runCode != null && runCode.equals(a.getRunCode())) {
                    out.add(copyApproval(a));
                }
            }
            return out;
        }

        @Override
        public synchronized int markRunApprovalPending(String tenantId, Long id, LocalDateTime expireTime,
                                                       int requiredApprovals, String approverIds) {
            RunApproval a = approvals.get(id);
            if (a == null || !"CONFIRMED".equals(a.getStatus())) {
                return 0;
            }
            a.setStatus("PENDING");
            a.setExpireTime(expireTime);
            a.setRequiredApprovals(requiredApprovals <= 0 ? 1 : requiredApprovals);
            a.setApproverIds(approverIds);
            return 1;
        }

        @Override
        public synchronized int claimRunApprovalExecution(String tenantId, Long id, Long executorId) {
            RunApproval a = approvals.get(id);
            if (a == null || !"CONFIRMED".equals(a.getStatus())
                    || (a.getExpireTime() != null && !a.getExpireTime().isAfter(LocalDateTime.now()))) {
                return 0;
            }
            a.setStatus("APPROVED");
            a.setApproverId(executorId);
            a.setApproveTime(LocalDateTime.now());
            return 1;
        }

        @Override
        public synchronized int recordRunApprovalVote(String tenantId, Long id, Long approverId, int expectedRound,
                                                      boolean finalApprove, String approverIdsCsv) {
            RunApproval a = approvals.get(id);
            if (a == null || !"PENDING".equals(a.getStatus()) || a.getReviewRound() != expectedRound
                    || (a.getExpireTime() != null && !a.getExpireTime().isAfter(LocalDateTime.now()))) {
                return 0;
            }
            if (finalApprove) {
                a.setStatus("APPROVED");
            }
            a.setReviewRound(expectedRound + 1);
            a.setApproverIds(approverIdsCsv);
            a.setApproverId(approverId);
            a.setApproveTime(LocalDateTime.now());
            return 1;
        }

        @Override
        public synchronized int finishRunApproval(String tenantId, Long id, String status, String resultText,
                                                  String errorMessage, String traceId) {
            RunApproval a = approvals.get(id);
            if (a == null || !"APPROVED".equals(a.getStatus())) {
                return 0;
            }
            a.setStatus(status);
            a.setResultText(resultText);
            a.setErrorMessage(errorMessage);
            a.setResultActionTraceId(traceId);
            return 1;
        }

        @Override
        public synchronized int rejectRunApproval(String tenantId, Long id, Long approverId, String reason) {
            RunApproval a = approvals.get(id);
            if (a == null || !"PENDING".equals(a.getStatus())) {
                return 0;
            }
            a.setStatus("REJECTED");
            a.setApproverId(approverId);
            a.setApproveTime(LocalDateTime.now());
            a.setRejectReason(reason);
            return 1;
        }

        @Override
        public synchronized int cancelRunApproval(String tenantId, Long id, Long operatorId) {
            RunApproval a = approvals.get(id);
            if (a == null || !("PENDING".equals(a.getStatus()) || "CONFIRMED".equals(a.getStatus()))) {
                return 0;
            }
            a.setStatus("CANCELLED");
            return 1;
        }

        @Override
        public synchronized int cancelRunApprovalsByRun(String tenantId, String runCode, Long operatorId) {
            int rows = 0;
            for (RunApproval a : approvals.values()) {
                if (runCode != null && runCode.equals(a.getRunCode())
                        && ("PENDING".equals(a.getStatus()) || "CONFIRMED".equals(a.getStatus()))) {
                    a.setStatus("CANCELLED");
                    rows++;
                }
            }
            return rows;
        }

        /** 模拟 chatRepo.expireApprovals：PENDING/CONFIRMED 且已过期 → EXPIRED。 */
        synchronized void expireApprovals(String tenantId) {
            LocalDateTime now = LocalDateTime.now();
            for (RunApproval a : approvals.values()) {
                if (("PENDING".equals(a.getStatus()) || "CONFIRMED".equals(a.getStatus()))
                        && a.getExpireTime() != null && !a.getExpireTime().isAfter(now)) {
                    a.setStatus("EXPIRED");
                }
            }
        }

        private static AgentRun copyRun(AgentRun r) {
            AgentRun c = new AgentRun();
            c.setId(r.getId());
            c.setRunCode(r.getRunCode());
            c.setConversationId(r.getConversationId());
            c.setMessageId(r.getMessageId());
            c.setAgentId(r.getAgentId());
            c.setAgentVersionId(r.getAgentVersionId());
            c.setWorkflowId(r.getWorkflowId());
            c.setAutomationId(r.getAutomationId());
            c.setUserId(r.getUserId());
            c.setTriggerType(r.getTriggerType());
            c.setModelName(r.getModelName());
            c.setStatus(r.getStatus());
            c.setErrorMessage(r.getErrorMessage());
            c.setErrorCode(r.getErrorCode());
            c.setErrorRetryable(r.isErrorRetryable());
            c.setPromptTokens(r.getPromptTokens());
            c.setCompletionTokens(r.getCompletionTokens());
            c.setTotalTokens(r.getTotalTokens());
            c.setCost(r.getCost());
            c.setDurationMs(r.getDurationMs());
            c.setInputText(r.getInputText());
            c.setOutputText(r.getOutputText());
            c.setStateJson(r.getStateJson());
            c.setRunMode(r.getRunMode());
            c.setAgentCode(r.getAgentCode());
            c.setClient(r.getClient());
            c.setClientRequestId(r.getClientRequestId());
            c.setContextJson(r.getContextJson());
            c.setPlanJson(r.getPlanJson());
            c.setPendingProposalJson(r.getPendingProposalJson());
            c.setMetaJson(r.getMetaJson());
            c.setSummary(r.getSummary());
            c.setNextSeq(r.getNextSeq());
            c.setCreateTime(r.getCreateTime());
            c.setFinishedTime(r.getFinishedTime());
            return c;
        }

        private static RunApproval copyApproval(RunApproval r) {
            RunApproval c = new RunApproval();
            c.setId(r.getId());
            c.setRunId(r.getRunId());
            c.setRunCode(r.getRunCode());
            c.setConversationId(r.getConversationId());
            c.setMessageId(r.getMessageId());
            c.setUserId(r.getUserId());
            c.setDeptId(r.getDeptId());
            c.setAgentId(r.getAgentId());
            c.setToolCode(r.getToolCode());
            c.setToolName(r.getToolName());
            c.setParamsJson(r.getParamsJson());
            c.setParamsDigest(r.getParamsDigest());
            c.setSummary(r.getSummary());
            c.setStatus(r.getStatus());
            c.setStepId(r.getStepId());
            c.setProposalId(r.getProposalId());
            c.setIdempotencyKey(r.getIdempotencyKey());
            c.setRisk(r.getRisk());
            c.setRequiredApprovals(r.getRequiredApprovals());
            c.setReviewRound(r.getReviewRound());
            c.setApproverIds(r.getApproverIds());
            c.setConfirmedBy(r.getConfirmedBy());
            c.setConfirmedAt(r.getConfirmedAt());
            c.setApproverId(r.getApproverId());
            c.setApproveTime(r.getApproveTime());
            c.setRejectReason(r.getRejectReason());
            c.setResultText(r.getResultText());
            c.setErrorMessage(r.getErrorMessage());
            c.setExpireTime(r.getExpireTime());
            c.setResumeJson(r.getResumeJson());
            c.setResultActionTraceId(r.getResultActionTraceId());
            c.setCreateTime(r.getCreateTime());
            return c;
        }
    }
}
