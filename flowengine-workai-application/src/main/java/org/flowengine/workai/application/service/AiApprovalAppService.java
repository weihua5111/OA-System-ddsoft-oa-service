package org.flowengine.workai.application.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Approval;
import org.flowengine.workai.domain.model.ai.AiModels.Message;
import org.flowengine.workai.domain.model.ai.AiModels.Run;
import org.flowengine.workai.domain.model.ai.AiModels.RunStep;
import org.flowengine.workai.domain.port.AiChatRepository;
import org.flowengine.workai.domain.service.AiIds;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/**
 * 写操作审批：待办分页、通过后原子抢占执行（对话工具或工作流续跑）、驳回、取消。
 * 通过/驳回结果会写回原会话消息并更新运行状态，申请人无需刷新即可看到结果。
 */
@Service
public class AiApprovalAppService {

    private final AiChatRepository chatRepo;
    private final AiCapabilityExecutor executor;
    private final AiWorkflowEngine workflowEngine;

    /** Agent Run 审批桥接（可选注入：未装配时只处理既有对话/工作流审批）。 */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AiRunAppService runService;

    public AiApprovalAppService(AiChatRepository chatRepo, AiCapabilityExecutor executor,
                                AiWorkflowEngine workflowEngine) {
        this.chatRepo = chatRepo;
        this.executor = executor;
        this.workflowEngine = workflowEngine;
    }

    public Map<String, Object> page(AiContext ctx, Long userId, String status, String toolCode, int pageNum,
                                    int pageSize) {
        String tenant = ctx.tenantId();
        chatRepo.expireApprovals(tenant);
        int num = Math.max(1, pageNum);
        int size = Math.max(1, Math.min(100, pageSize));
        List<Map<String, Object>> list = chatRepo.listApprovals(tenant, userId, blankToNull(status),
                blankToNull(toolCode), (num - 1) * size, size).stream().map(AiApprovalAppService::view).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", list);
        out.put("total", chatRepo.countApprovals(tenant, userId, blankToNull(status), blankToNull(toolCode)));
        out.put("pageNum", num);
        out.put("pageSize", size);
        return out;
    }

    public Map<String, Object> mine(AiContext ctx, String status) {
        chatRepo.expireApprovals(ctx.tenantId());
        List<Map<String, Object>> list = chatRepo.listApprovalsForHandler(ctx.tenantId(), ctx.userId(),
                blankToNull(status), 0, 200).stream().map(AiApprovalAppService::view).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", list);
        out.put("pendingCount", chatRepo.countPendingForHandler(ctx.tenantId(), ctx.userId()));
        return out;
    }

    public Map<String, Object> approvePersonal(AiContext ctx, Long id) {
        Approval a = chatRepo.findApproval(ctx.tenantId(), id);
        if (a == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在");
        }
        if (runService != null && runService.findRunApproval(ctx.tenantId(), id) != null) {
            // Agent Run 审批：由运行桥接统一校验 L3/L4 禁自审批、L4 双人复核与执行一次
            return runService.approveRun(ctx, id);
        }
        assertPersonalHandler(ctx, a);
        return approve(ctx, id);
    }

    public Map<String, Object> rejectPersonal(AiContext ctx, Long id, String reason) {
        Approval a = chatRepo.findApproval(ctx.tenantId(), id);
        if (a == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在");
        }
        if (runService != null && runService.findRunApproval(ctx.tenantId(), id) != null) {
            return runService.rejectRun(ctx, id, reason);
        }
        assertPersonalHandler(ctx, a);
        return reject(ctx, id, reason);
    }

    /** 个人审批入口只处理被指派的工作流人工确认；工具审批仍需管理端审批权限点。 */
    private static void assertPersonalHandler(AiContext ctx, Approval a) {
        if (!ctx.admin() && !"workflow.confirm".equals(a.toolCode())) {
            throw new ServiceException("[AI_APPROVAL_004] 当前用户无权审批该审批单");
        }
    }

    public Map<String, Object> approve(AiContext ctx, Long id) {
        String tenant = ctx.tenantId();
        chatRepo.expireApprovals(tenant);
        Approval a = chatRepo.findApproval(tenant, id);
        if (a == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在");
        }
        if (runService != null && runService.findRunApproval(tenant, id) != null) {
            return runService.approveRun(ctx, id);
        }
        assertCanHandle(ctx, a);
        if (!"PENDING".equals(a.status()) || chatRepo.markApprovalExecuting(tenant, id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表");
        }
        Map<String, Object> args = AiJson.map(a.paramsJson());
        AiCapabilityExecutor.Outcome outcome;
        String finalStatus;
        String resultText = "";
        String error = null;
        String runStatus = null;
        try {
            if ("workflow.confirm".equals(a.toolCode())) {
                // 工作流人工确认节点：不走工具执行器，直接以确认结果续跑后续节点
                AiWorkflowEngine.WorkflowRun wr = workflowEngine.resume(tenant, a.userId(), a.deptId(),
                        ctx.ip() == null ? "approval" : ctx.ip(), a.runId(), a.conversationId(), a.messageId(),
                        a.agentId(), a.resumeJson(), "已确认");
                if ("SUCCESS".equals(wr.status())) {
                    finalStatus = "SUCCESS";
                    resultText = wr.content();
                } else if ("WAITING_APPROVAL".equals(wr.status())) {
                    finalStatus = "SUCCESS";
                    resultText = wr.content() + (wr.approvalId() == null ? "" : "（后续步骤审批单 " + wr.approvalId() + "）");
                    runStatus = "WAITING_APPROVAL";
                } else {
                    finalStatus = "FAILED";
                    error = wr.error();
                }
            } else {
                outcome = executor.executeApproved(tenant, a.userId(), a.deptId(), a.runId(), a.agentId(),
                        a.toolCode(), args);
                if (!outcome.success()) {
                    finalStatus = "FAILED";
                    error = outcome.text();
                } else if (a.resumeJson() != null && !a.resumeJson().isBlank()) {
                    AiWorkflowEngine.WorkflowRun wr = workflowEngine.resume(tenant, a.userId(), a.deptId(),
                            ctx.ip() == null ? "approval" : ctx.ip(), a.runId(), a.conversationId(), a.messageId(),
                            a.agentId(), a.resumeJson(), outcome.resultJson());
                    if ("SUCCESS".equals(wr.status())) {
                        finalStatus = "SUCCESS";
                        resultText = wr.content();
                    } else if ("WAITING_APPROVAL".equals(wr.status())) {
                        finalStatus = "SUCCESS";
                        resultText = wr.content() + (wr.approvalId() == null ? "" : "（后续步骤审批单 " + wr.approvalId() + "）");
                        runStatus = "WAITING_APPROVAL";
                    } else {
                        finalStatus = "FAILED";
                        error = wr.error();
                    }
                } else {
                    finalStatus = "SUCCESS";
                    resultText = outcome.resultJson();
                }
            }
        } catch (Exception e) {
            finalStatus = "FAILED";
            error = "审批执行异常：" + AiRules.truncate(AiRules.maskSensitive(String.valueOf(e.getMessage())), 300);
        }
        String safeResult = AiRules.truncate(AiRules.maskSensitive(resultText == null ? "" : resultText), 4000);
        String safeError = error == null ? null : AiRules.truncate(error, 500);
        chatRepo.finishApproval(tenant, id, finalStatus, safeResult, safeError);
        String msg = "SUCCESS".equals(finalStatus)
                ? "✅ 审批通过并已执行「" + a.toolName() + "」：\n" + AiRules.truncate(safeResult, 2000)
                : "❌ 审批通过但执行失败「" + a.toolName() + "」：" + safeError;
        appendResultMessage(tenant, a, msg);
        if (runStatus == null) {
            runStatus = "SUCCESS".equals(finalStatus) ? "SUCCESS" : "FAILED";
        }
        step(tenant, a.runId(), "APPROVAL", a.toolName(), finalStatus, safeResult, safeError);
        updateRun(tenant, a, runStatus, msg, safeError);
        return view(chatRepo.findApproval(tenant, id));
    }

    public Map<String, Object> reject(AiContext ctx, Long id, String reason) {
        String tenant = ctx.tenantId();
        Approval a = chatRepo.findApproval(tenant, id);
        if (a == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在");
        }
        if (runService != null && runService.findRunApproval(tenant, id) != null) {
            return runService.rejectRun(ctx, id, reason);
        }
        assertCanHandle(ctx, a);
        String safeReason = AiRules.truncate(reason == null ? "" : reason.trim(), 300);
        if (chatRepo.rejectApproval(tenant, id, ctx.userId(), safeReason) == 0) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表");
        }
        String msg = "❌ 审批已驳回「" + a.toolName() + "」" + (safeReason.isBlank() ? "" : "：理由 " + safeReason);
        appendResultMessage(tenant, a, msg);
        step(tenant, a.runId(), "APPROVAL", a.toolName(), "REJECTED", null, safeReason);
        updateRun(tenant, a, "FAILED", msg, safeReason.isBlank() ? "审批被驳回" : "审批被驳回：" + safeReason);
        return view(chatRepo.findApproval(tenant, id));
    }

    public Map<String, Object> cancel(AiContext ctx, Long id) {
        String tenant = ctx.tenantId();
        Approval a = chatRepo.findApproval(tenant, id);
        if (a == null) {
            throw new ServiceException("[AI_APPROVAL_001] 审批单不存在");
        }
        if (runService != null && runService.findRunApproval(tenant, id) != null) {
            return runService.cancelRunApproval(ctx, id);
        }
        if (!ctx.admin() && !ctx.userId().equals(a.userId())) {
            throw new ServiceException("[AI_APPROVAL_003] 只能取消自己提交的审批");
        }
        int n = ctx.admin() ? chatRepo.cancelApprovalByAdmin(tenant, id, ctx.userId())
                : chatRepo.cancelApproval(tenant, id, ctx.userId());
        if (n == 0) {
            throw new ServiceException("[AI_APPROVAL_002] 审批单已处理或已过期，请刷新列表");
        }
        String msg = "已取消审批「" + a.toolName() + "」";
        appendResultMessage(tenant, a, msg);
        step(tenant, a.runId(), "APPROVAL", a.toolName(), "CANCELLED", null, null);
        updateRun(tenant, a, "FAILED", msg, "用户取消审批");
        return view(chatRepo.findApproval(tenant, id));
    }

    public long pendingCount(AiContext ctx) {
        return chatRepo.countPending(ctx.tenantId());
    }

    private void appendResultMessage(String tenant, Approval a, String content) {
        if (a.conversationId() == null) {
            return;
        }
        try {
            chatRepo.insertMessage(tenant, new Message(AiIds.next(), a.conversationId(), a.userId(), "assistant",
                    AiRules.truncate(content, 4000), null, null, null, a.id(), a.runId(), 0, 0, null, null, null,
                    LocalDateTime.now()));
            chatRepo.touchConversation(tenant, a.conversationId(), a.userId(), null);
        } catch (Exception ignore) {
            // 会话已删除时忽略回写
        }
    }

    private void step(String tenant, Long runId, String type, String name, String status, String out, String err) {
        if (runId == null) {
            return;
        }
        try {
            chatRepo.insertRunStep(tenant, new RunStep(null, runId, 90, type, name, status, null,
                    AiRules.truncate(AiRules.maskSensitive(out), 2000), 0, err, LocalDateTime.now()));
        } catch (Exception ignore) {
            // 步骤记录失败不影响审批结果
        }
    }

    private void updateRun(String tenant, Approval a, String status, String appendText, String error) {
        if (a.runId() == null) {
            return;
        }
        try {
            Run prev = chatRepo.findRun(tenant, a.runId());
            if (prev == null) {
                return;
            }
            String out = prev.outputText() == null ? "" : prev.outputText();
            if (appendText != null && !appendText.isBlank()) {
                out = out.isBlank() ? appendText : out + "\n\n" + appendText;
            }
            LocalDateTime finish = "SUCCESS".equals(status) || "FAILED".equals(status) ? LocalDateTime.now()
                    : prev.finishedTime();
            chatRepo.updateRun(tenant, new Run(prev.id(), prev.conversationId(), prev.messageId(), prev.agentId(),
                    prev.agentVersionId(), prev.workflowId(), prev.automationId(), prev.userId(), prev.triggerType(),
                    prev.modelName(), status, error, prev.promptTokens(), prev.completionTokens(), prev.totalTokens(),
                    prev.cost(), prev.durationMs(), prev.inputText(), AiRules.truncate(out, 8000), prev.stateJson(),
                    prev.createTime(), finish));
        } catch (Exception ignore) {
            // 运行记录回写失败不影响审批结果
        }
    }

    /** 工作流人工确认按解析后的审批人校验；管理员与工具审批沿用权限点控制 */
    private static void assertCanHandle(AiContext ctx, Approval a) {
        if (ctx.admin() || !"workflow.confirm".equals(a.toolCode())) {
            return;
        }
        Long uid = ctx.userId();
        if (uid == null) {
            throw new ServiceException("[AI_APPROVAL_004] 当前用户无权审批该审批单");
        }
        Map<String, Object> args = AiJson.map(a.paramsJson());
        boolean runnerAllowed = Boolean.TRUE.equals(args.get("allowRunnerApprove")) && uid.equals(a.userId());
        boolean assigned = uid.equals(a.approverId());
        if (!assigned && args.get("approverUserIds") instanceof List<?> ids) {
            assigned = ids.stream().anyMatch(v -> v != null && String.valueOf(uid).equals(String.valueOf(v)));
        }
        if (!assigned && args.get("approverUsers") instanceof List<?> users) {
            assigned = users.stream().anyMatch(v -> v != null && String.valueOf(uid).equals(String.valueOf(v)));
        }
        if (!runnerAllowed && !assigned) {
            throw new ServiceException("[AI_APPROVAL_004] 当前用户无权审批该审批单");
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public static Map<String, Object> view(Approval a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(a.id()));
        m.put("runId", a.runId() == null ? null : String.valueOf(a.runId()));
        m.put("conversationId", a.conversationId() == null ? null : String.valueOf(a.conversationId()));
        m.put("messageId", a.messageId() == null ? null : String.valueOf(a.messageId()));
        m.put("userId", a.userId() == null ? null : String.valueOf(a.userId()));
        m.put("deptId", a.deptId() == null ? null : String.valueOf(a.deptId()));
        m.put("agentId", a.agentId() == null ? null : String.valueOf(a.agentId()));
        m.put("toolCode", a.toolCode());
        m.put("toolName", a.toolName());
        m.put("paramsJson", a.paramsJson());
        m.put("params", AiJson.map(a.paramsJson()));
        m.put("paramsDigest", a.paramsDigest());
        m.put("summary", a.summary());
        m.put("status", a.status());
        m.put("approverId", a.approverId() == null ? null : String.valueOf(a.approverId()));
        m.put("approveTime", a.approveTime());
        m.put("rejectReason", a.rejectReason());
        m.put("resultText", a.resultText());
        m.put("errorMessage", a.errorMessage());
        m.put("expireTime", a.expireTime());
        m.put("hasWorkflowResume", a.resumeJson() != null && !a.resumeJson().isBlank());
        m.put("createTime", a.createTime());
        return m;
    }
}
