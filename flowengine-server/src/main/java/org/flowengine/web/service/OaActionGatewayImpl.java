package org.flowengine.web.service;

import cn.dev33.satoken.stp.StpUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.asset.application.service.AssetCommandAppService;
import org.flowengine.asset.application.service.PurchaseAppService;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.application.oa.service.OaCalendarEventApplicationService;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.crm.application.service.CustomerApplicationService;
import org.flowengine.crm.application.service.FollowupApplicationService;
import org.flowengine.crm.application.service.OpportunityApplicationService;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.form.application.formdata.FormDataSaveService;
import org.flowengine.application.form.service.FormTableDocApplicationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.service.AttRequestEffectService;
import org.flowengine.hr.application.attendance.service.HrAttRequestApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.meeting.application.service.MeetingAppService;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.entity.Participant;
import org.flowengine.notice.application.SysNoticeApplicationService;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.application.service.OaTaskCommentService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.okr.application.service.CheckinApplicationService;
import org.flowengine.okr.application.service.KeyResultApplicationService;
import org.flowengine.okr.application.service.ObjectiveApplicationService;
import org.flowengine.okr.application.service.PlanApplicationService;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.pm.application.PmIssueApplicationService;
import org.flowengine.pm.application.PmMemberApplicationService;
import org.flowengine.pm.application.PmProjectApplicationService;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.studio.application.StudioAssetApplicationService;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.flowengine.studio.application.StudioCommentApplicationService;
import org.flowengine.studio.application.StudioComponentApplicationService;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioPreferenceApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioQueryApplicationService;
import org.flowengine.studio.application.StudioReleaseApplicationService;
import org.flowengine.studio.application.StudioTemplateApplicationService;
import org.flowengine.studio.application.StudioTokenCollectionApplicationService;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.StudioViewSessionApplicationService;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ActionExecutorPort;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.flowengine.system.service.AgentOsActionPort;
import org.flowengine.system.service.DigitalEmployeeActionPort;
import org.flowengine.system.service.EvalOpsActionPort;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.KnowledgeActionPort;
import org.flowengine.system.service.MemoryFabricActionPort;
import org.flowengine.system.service.ModelGatewayActionPort;
import org.flowengine.system.service.OpsGovernanceActionPort;
import org.flowengine.system.service.PromptSkillActionPort;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveCapability;
import org.springframework.beans.factory.ObjectProvider;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskExecutionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;

/** OA 写操作网关实现（20261227-chenweihua）：复用流程/表单/IM/考勤领域应用服务，禁止直写业务表。
 *  D1-03-01：实现 ActionExecutorPort 将 Manifest 闸门的调用分派到确定性领域服务，
 *  并通过 invokeAction 提供统一入口（原有方法保持兼容）。 */
@Component
public class OaActionGatewayImpl implements OaActionGateway, ActionExecutorPort {

    private static final Logger log = LoggerFactory.getLogger(OaActionGatewayImpl.class);

    /** 流程写路径租户/参与人守卫（B-04）：直查租户归属与办理人，未装配时 fail-closed 拒绝写入。 */
    @Autowired(required = false)
    private NamedParameterJdbcTemplate workflowGuardJdbc;

    @Autowired(required = false)
    private ActionGatewayActionPort actionGatewayPort;

    /** 申请人身份构建组件（run-as 以申请人身份执行写动作）：单测/裁剪装配缺失时 runAsApplicant 显式失败。 */
    @Autowired(required = false)
    private SysLoginService sysLoginService;
    @Autowired(required = false)
    private SysUserMapper sysUserMapper;

    // D1-12-03：AI 内核委派动作所需的 system 内核端口（可选注入；未装配时执行器显式失败，不静默跳过）
    @Autowired(required = false)
    private AgentOsActionPort agentOsPort;
    @Autowired(required = false)
    private DigitalEmployeeActionPort digitalEmployeePort;
    @Autowired(required = false)
    private KnowledgeActionPort knowledgePort;
    @Autowired(required = false)
    private ModelGatewayActionPort modelGatewayPort;
    @Autowired(required = false)
    private EventBackboneActionPort eventBackbonePort;
    @Autowired(required = false)
    private OpsGovernanceActionPort opsGovernancePort;
    @Autowired(required = false)
    private MemoryFabricActionPort memoryFabricPort;
    @Autowired(required = false)
    private PromptSkillActionPort promptSkillPort;
    @Autowired(required = false)
    private EvalOpsActionPort evalOpsPort;

    /** 领域 Action 执行扩展：标准 switch 未命中时按 actionCode 委派（各域独立 Bean，互不修改本文件）。 */
    @Autowired(required = false)
    private List<ActionExecutorExtension> actionExtensions;

    private final ProcessInstanceApplicationService processInstanceService;
    private final TaskApplicationService taskService;
    private final FormDataSaveService formDataSaveService;
    private final ImMessageApplicationService imMessageService;
    private final HrAttRequestApplicationService attRequestService;
    private final AttRequestEffectService attRequestEffectService;
    private final ObjectProvider<CollabTaskActionService> collabTaskActionProvider;
    private final FeFileOperationService fileOperationService;
    private final FormDesignApplicationService formDesignService;
    private final FormTableDocApplicationService formTableDocService;
    private final PmProjectApplicationService pmProjectService;
    private final PmMemberApplicationService pmMemberService;
    private final PmIssueApplicationService pmIssueService;
    private final OaTaskService oaTaskService;
    private final OaTaskCommentService oaTaskCommentService;
    private final OaTaskCheckItemService oaTaskCheckItemService;
    private final ObjectiveApplicationService objectiveService;
    private final KeyResultApplicationService keyResultService;
    private final CheckinApplicationService checkinService;
    private final PlanApplicationService planService;
    private final CustomerApplicationService customerService;
    private final OpportunityApplicationService opportunityService;
    private final FollowupApplicationService followupService;
    private final MeetingAppService meetingService;
    private final OaCalendarEventApplicationService calendarEventService;
    private final AssetCommandAppService assetCommandService;
    private final PurchaseAppService purchaseService;
    private final StudioProjectApplicationService studioProjectService;
    private final StudioPageApplicationService studioPageService;
    private final StudioVersionApplicationService studioVersionService;
    private final StudioQueryApplicationService studioQueryService;
    private final StudioCanvasApplicationService studioCanvasService;
    private final StudioComponentApplicationService studioComponentService;
    private final StudioAssetApplicationService studioAssetService;
    private final StudioTemplateApplicationService studioTemplateService;
    private final StudioTokenCollectionApplicationService studioTokenCollectionService;
    private final StudioVariableApplicationService studioVariableService;
    private final StudioEventApplicationService studioEventService;
    private final StudioAiDraftApplicationService studioAiDraftService;
    private final CommunityService communityService;
    private final SysNoticeApplicationService sysNoticeService;
    private final StudioCommentApplicationService studioCommentService;
    private final StudioCollabApplicationService studioCollabService;
    private final StudioPreferenceApplicationService studioPreferenceService;
    private final StudioViewSessionApplicationService studioViewSessionService;
    private final StudioReleaseApplicationService studioReleaseService;

    public OaActionGatewayImpl(ProcessInstanceApplicationService processInstanceService,
                               TaskApplicationService taskService,
                               FormDataSaveService formDataSaveService,
                               ImMessageApplicationService imMessageService,
                               HrAttRequestApplicationService attRequestService,
                               AttRequestEffectService attRequestEffectService,
                               ObjectProvider<CollabTaskActionService> collabTaskActionProvider,
                               FeFileOperationService fileOperationService,
                               FormDesignApplicationService formDesignService,
                               FormTableDocApplicationService formTableDocService,
                               PmProjectApplicationService pmProjectService,
                               PmMemberApplicationService pmMemberService,
                               PmIssueApplicationService pmIssueService,
                               OaTaskService oaTaskService,
                               OaTaskCommentService oaTaskCommentService,
                               OaTaskCheckItemService oaTaskCheckItemService,
                               ObjectiveApplicationService objectiveService,
                               KeyResultApplicationService keyResultService,
                               CheckinApplicationService checkinService,
                               PlanApplicationService planService,
                               CustomerApplicationService customerService,
                               OpportunityApplicationService opportunityService,
                               FollowupApplicationService followupService,
                               MeetingAppService meetingService,
                               OaCalendarEventApplicationService calendarEventService,
                               AssetCommandAppService assetCommandService,
                               PurchaseAppService purchaseService,
                               StudioProjectApplicationService studioProjectService,
                               StudioPageApplicationService studioPageService,
                               StudioVersionApplicationService studioVersionService,
                               StudioQueryApplicationService studioQueryService,
                               StudioCanvasApplicationService studioCanvasService,
                               StudioComponentApplicationService studioComponentService,
                               StudioAssetApplicationService studioAssetService,
                               StudioTemplateApplicationService studioTemplateService,
                               StudioTokenCollectionApplicationService studioTokenCollectionService,
                               StudioVariableApplicationService studioVariableService,
                               StudioEventApplicationService studioEventService,
                               StudioAiDraftApplicationService studioAiDraftService,
                               CommunityService communityService,
                               SysNoticeApplicationService sysNoticeService,
                               StudioCommentApplicationService studioCommentService,
                               StudioCollabApplicationService studioCollabService,
                               StudioPreferenceApplicationService studioPreferenceService,
                               StudioViewSessionApplicationService studioViewSessionService,
                               StudioReleaseApplicationService studioReleaseService) {
        this.processInstanceService = processInstanceService;
        this.taskService = taskService;
        this.formDataSaveService = formDataSaveService;
        this.imMessageService = imMessageService;
        this.attRequestService = attRequestService;
        this.attRequestEffectService = attRequestEffectService;
        this.collabTaskActionProvider = collabTaskActionProvider;
        this.fileOperationService = fileOperationService;
        this.formDesignService = formDesignService;
        this.formTableDocService = formTableDocService;
        this.pmProjectService = pmProjectService;
        this.pmMemberService = pmMemberService;
        this.pmIssueService = pmIssueService;
        this.oaTaskService = oaTaskService;
        this.oaTaskCommentService = oaTaskCommentService;
        this.oaTaskCheckItemService = oaTaskCheckItemService;
        this.objectiveService = objectiveService;
        this.keyResultService = keyResultService;
        this.checkinService = checkinService;
        this.planService = planService;
        this.customerService = customerService;
        this.opportunityService = opportunityService;
        this.followupService = followupService;
        this.meetingService = meetingService;
        this.calendarEventService = calendarEventService;
        this.assetCommandService = assetCommandService;
        this.purchaseService = purchaseService;
        this.studioProjectService = studioProjectService;
        this.studioPageService = studioPageService;
        this.studioVersionService = studioVersionService;
        this.studioQueryService = studioQueryService;
        this.studioCanvasService = studioCanvasService;
        this.studioComponentService = studioComponentService;
        this.studioAssetService = studioAssetService;
        this.studioTemplateService = studioTemplateService;
        this.studioTokenCollectionService = studioTokenCollectionService;
        this.studioVariableService = studioVariableService;
        this.studioEventService = studioEventService;
        this.studioAiDraftService = studioAiDraftService;
        this.communityService = communityService;
        this.sysNoticeService = sysNoticeService;
        this.studioCommentService = studioCommentService;
        this.studioCollabService = studioCollabService;
        this.studioPreferenceService = studioPreferenceService;
        this.studioViewSessionService = studioViewSessionService;
        this.studioReleaseService = studioReleaseService;
    }

    @Override
    public Map<String, Object> startWorkflow(Long userId, String procId, String procKey, String title,
                                             String businessType, Map<String, Object> variables) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        guardWorkflowStart(uid);
        ProcessInstanceCreateDTO dto = new ProcessInstanceCreateDTO();
        dto.setProcId(blankToNull(procId));
        dto.setProcKey(blankToNull(procKey));
        dto.setTitle(title);
        dto.setBusinessType(blankToNull(businessType));
        dto.setVariables(variables);
        ProcessInstanceVO vo = processInstanceService.start(dto, uid);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("instId", vo.getInstId());
        out.put("sn", vo.getSn());
        out.put("status", vo.getStatus());
        return out;
    }

    @Override
    public Map<String, Object> approveTask(Long userId, String taskId, String opinion, Map<String, Object> variables) {
        String uid = uid(userId);
        // T-01 系统直通授权（受审计旁路）：仅 workflow.autoapprove.apply 调用链在 ThreadLocal
        // 携带令牌且 uid=0 时成立；外部入参无法开启。普通用户路径（含无令牌的 0L 调用）零变化。
        WorkflowAutoApproveCapability.SystemBypass.BypassToken bypassToken =
                WorkflowAutoApproveCapability.SystemBypass.current();
        boolean systemBypass = WorkflowAutoApproveCapability.SystemBypass.matches(
                WorkflowAutoApproveCapability.SystemBypass.WHITELIST_ACTION, userId, taskId);
        // 令牌存在但快速匹配失败（过期/绑定不符）时，仍进入网关 DB 复核并 fail-closed 抛出带审计的
        // [WORKFLOW_FORBIDDEN]；线程内无令牌的普通请求 bypassAttempt=false，原守卫路径完全不变。
        boolean bypassAttempt = systemBypass || bypassToken != null;
        if (!bypassAttempt) {
            ensureLoginMatches(uid);
        }
        String tenant = guardWorkflowTask("workflow.task.approve", taskId, uid, bypassAttempt);
        TaskActionDTO dto = actionDto(taskId, uid, opinion);
        dto.setActionType("next");
        dto.setVariables(variables);
        if (systemBypass) {
            // 网关侧 DB 复核已通过：把一次性令牌透传给领域第三道闸（同线程，finally 清理）。
            WorkflowAutoApproveCapability.SystemBypass.BypassToken token =
                    WorkflowAutoApproveCapability.SystemBypass.current();
            TaskExecutionService.SystemApprovalBypass.open(
                    new TaskExecutionService.SystemApprovalBypass.Token(
                            token.tenantId(), taskId, token.recordId(), token.nonce()));
        }
        try {
            String message = taskService.completeTask(taskId, dto);
            return result(message == null ? "" : message);
        } finally {
            if (systemBypass) {
                TaskExecutionService.SystemApprovalBypass.clear();
            }
        }
    }

    @Override
    public Map<String, Object> rejectTask(Long userId, String taskId, String opinion) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        guardWorkflowTask("workflow.task.reject", taskId, uid);
        TaskActionDTO dto = actionDto(taskId, uid, opinion);
        dto.setActionType("reject");
        dto.setRejectMode("source");
        String message = taskService.completeTask(taskId, dto);
        return result(message == null ? "" : message);
    }

    @Override
    public Map<String, Object> withdrawProcess(Long userId, String instId, String opinion) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        guardWorkflowInstance("workflow.instance.withdraw", instId, uid);
        taskService.withdrawProcess(instId, uid, opinion == null ? "" : opinion);
        return result("流程已撤回");
    }

    @Override
    public Map<String, Object> transferTask(Long userId, String taskId, String targetUserId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        String tenant = guardWorkflowTask("workflow.task.transfer", taskId, uid);
        guardWorkflowTransferTarget(tenant, targetUserId);
        taskService.transferTask(taskId, targetUserId, uid);
        return result("任务已转办");
    }

    /** 流程发起：当前上下文必须存在租户，缺失直接拒绝（不回落默认租户）。 */
    private static void guardWorkflowStart(String uid) {
        String tenant = TenantIsolationGuard.requireTenantId();
        if (workflowTenantNum(tenant) < 0) {
            log.warn("[WORKFLOW_WRITE_DENIED] action=workflow.instance.start tenant={} user={} reason=non-numeric-tenant",
                    tenant, uid);
            throw new ServiceException("[TENANT_CROSS_DENIED] 非法的租户上下文: " + tenant);
        }
    }

    /**
     * 流程任务写操作守卫（B-04）：任务必须属于当前租户，且当前员工是任务办理人（assignee 或步骤签署人）。
     *
     * @return 当前租户（供后续目标员工校验复用）
     */
    private String guardWorkflowTask(String action, String taskId, String uid) {
        return guardWorkflowTask(action, taskId, uid, false);
    }

    /**
     * @param systemBypass T-01 受审计系统直通尝试：仅 approveTask 在线程内存在旁路令牌时传入 true
     *                    （含快速匹配失败的过期/错绑令牌，统一交复核 fail-closed），此时跳过“办理人/签署人”
     *                    谓词，但改走 {@link #verifySystemAutoApproveBypass}
     *                    的策略 + PENDING 记录 + nonce + 租户任务归属严格复核；其余调用方恒为 false。
     */
    private String guardWorkflowTask(String action, String taskId, String uid, boolean systemBypass) {
        String tenant = TenantIsolationGuard.requireTenantId();
        if (workflowGuardJdbc == null) {
            throw new IllegalStateException("[WORKFLOW_WRITE_GUARD_UNAVAILABLE] 流程写守卫未装配，已拒绝执行: " + action);
        }
        if (systemBypass) {
            verifySystemAutoApproveBypass(tenant, taskId, uid);
            return tenant;
        }
        Long rows = workflowGuardJdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_task t WHERE t.task_id = :taskId AND t.tenant_id = :tenantNum "
                        + "AND (t.del_flag = 0 OR t.del_flag IS NULL) AND (t.assignee = :uid "
                        + "OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s WHERE s.task_id = :taskId "
                        + "AND s.user_id = :uid AND s.tenant_id = :tenantText "
                        + "AND (s.del_flag = 0 OR s.del_flag IS NULL)))",
                new MapSqlParameterSource("taskId", taskId).addValue("tenantNum", workflowTenantNum(tenant))
                        .addValue("tenantText", tenant).addValue("uid", uid), Long.class);
        if (rows == null || rows == 0) {
            log.warn("[WORKFLOW_WRITE_DENIED] action={} tenant={} user={} taskId={}", action, tenant, uid, taskId);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 无权操作该流程任务或任务不属于当前租户: " + taskId);
        }
        return tenant;
    }

    /**
     * T-01 系统直通旁路的网关侧强制复核（fail-closed，任一不满足即抛 {@code [WORKFLOW_FORBIDDEN]}）：
     * <ol>
     *   <li>线程内令牌存在、uid=0、租户/任务/有效期与令牌一致（快速匹配已做，这里再核租户数字口径）；</li>
     *   <li>本次 apply 落库的 PENDING 记录存在：tenant+task+recordId 命中，status=PENDING、
     *       created_by='0' 系统标记、bypass_nonce 与令牌一致、risk_level=LOW（L0/L1 白名单口径）；</li>
     *   <li>当前租户存在<b>启用</b>策略（严格查库，不走能力层“缺表默认策略”降级），且 form_key 命中；</li>
     *   <li>任务仍属于当前租户且未删除（仅去掉办理人/签署人谓词，租户与删除校验保留）。</li>
     * </ol>
     * 复核通过仅表示“允许本次系统委派审批”；审批后仍由能力层二次核验 fe_wf_task.status，
     * 失败不得标记 AUTO_APPROVED。
     */
    private void verifySystemAutoApproveBypass(String tenant, String taskId, String uid) {
        WorkflowAutoApproveCapability.SystemBypass.BypassToken token =
                WorkflowAutoApproveCapability.SystemBypass.current();
        if (token == null) {
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 系统直通令牌缺失，拒绝系统账号审批: " + taskId);
        }
        long tenantNum = workflowTenantNum(tenant);
        if (tenantNum < 0 || !"0".equals(uid) || token.tenantId() != tenantNum
                || !taskId.equals(token.taskId()) || System.currentTimeMillis() > token.expiresAtEpochMs()) {
            log.warn("[WORKFLOW_SYSTEM_BYPASS_DENIED] tenant={} uid={} taskId={} reason=token-binding-mismatch",
                    tenant, uid, taskId);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 系统直通令牌与当前租户/任务/身份不匹配: " + taskId);
        }

        // 1) 本次 apply 的 PENDING 系统记录 + nonce 绑定
        List<Map<String, Object>> records = workflowGuardJdbc.queryForList(
                "SELECT record_id, status, created_by, bypass_nonce, risk_level, policy_version, form_key "
                        + "FROM fe_wf_auto_approve_record "
                        + "WHERE tenant_id = :tenantNum AND task_id = :taskId AND record_id = :recordId",
                new MapSqlParameterSource("tenantNum", tenantNum)
                        .addValue("taskId", taskId)
                        .addValue("recordId", token.recordId()));
        if (records.isEmpty()) {
            log.warn("[WORKFLOW_SYSTEM_BYPASS_DENIED] tenant={} taskId={} recordId={} reason=record-missing",
                    tenant, taskId, token.recordId());
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 缺少本次直通申请落库记录，拒绝系统审批: " + taskId);
        }
        Map<String, Object> record = records.get(0);
        String recordStatus = record.get("status") == null ? null : String.valueOf(record.get("status"));
        String createdBy = record.get("created_by") == null ? null : String.valueOf(record.get("created_by"));
        String nonce = record.get("bypass_nonce") == null ? null : String.valueOf(record.get("bypass_nonce"));
        String riskLevel = record.get("risk_level") == null ? null : String.valueOf(record.get("risk_level"));
        if (!WorkflowAutoApproveCapability.STATUS_PENDING.equals(recordStatus)
                || !"0".equals(createdBy)
                || token.nonce() == null || !token.nonce().equals(nonce)
                || !"LOW".equalsIgnoreCase(riskLevel)) {
            log.warn("[WORKFLOW_SYSTEM_BYPASS_DENIED] tenant={} taskId={} recordId={} status={} createdBy={} risk={} reason=record-invalid",
                    tenant, taskId, token.recordId(), recordStatus, createdBy, riskLevel);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 直通记录状态/系统标记/nonce/风险等级校验失败，拒绝系统审批: "
                    + taskId);
        }

        // 2) 当前租户存在启用策略（严格：缺表/无行/停用均拒绝，不使用默认策略降级）
        String formKey = record.get("form_key") == null ? null : String.valueOf(record.get("form_key"));
        Integer policyCount = workflowGuardJdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_auto_approve_policy "
                        + "WHERE tenant_id = :tenantNum AND enabled = true "
                        + "AND (form_key = '*' OR form_key = :formKey)",
                new MapSqlParameterSource("tenantNum", tenantNum)
                        .addValue("formKey", formKey, Types.VARCHAR), Integer.class);
        if (policyCount == null || policyCount == 0) {
            log.warn("[WORKFLOW_SYSTEM_BYPASS_DENIED] tenant={} taskId={} recordId={} formKey={} reason=no-enabled-policy",
                    tenant, taskId, token.recordId(), formKey);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 当前租户无启用的低风险直通策略，拒绝系统审批: " + taskId);
        }

        // 3) 任务仍属于当前租户且未删除（不校验 assignee/签署人——系统旁路的唯一放宽点）
        Long taskCount = workflowGuardJdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_task t WHERE t.task_id = :taskId AND t.tenant_id = :tenantNum "
                        + "AND (t.del_flag = 0 OR t.del_flag IS NULL)",
                new MapSqlParameterSource("taskId", taskId).addValue("tenantNum", tenantNum), Long.class);
        if (taskCount == null || taskCount == 0) {
            log.warn("[WORKFLOW_SYSTEM_BYPASS_DENIED] tenant={} taskId={} reason=task-missing-or-cross-tenant",
                    tenant, taskId);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 任务不存在、已删除或不属于当前租户: " + taskId);
        }

        log.warn("[WORKFLOW_SYSTEM_BYPASS] action=workflow.autoapprove.apply tenant={} taskId={} recordId={} "
                        + "policyVersion={} risk=LOW operator=0 audit=system-bypass-approved",
                tenant, taskId, token.recordId(), record.get("policy_version"));
    }

    /** 流程实例写操作守卫（B-04）：实例必须属于当前租户，且当前员工是发起人或参与办理人。 */
    private void guardWorkflowInstance(String action, String instId, String uid) {
        String tenant = TenantIsolationGuard.requireTenantId();
        if (workflowGuardJdbc == null) {
            throw new IllegalStateException("[WORKFLOW_WRITE_GUARD_UNAVAILABLE] 流程写守卫未装配，已拒绝执行: " + action);
        }
        Long rows = workflowGuardJdbc.queryForObject(
                "SELECT count(*) FROM fe_wf_inst_info i WHERE i.inst_id = :instId AND i.tenant_id = :tenantNum "
                        + "AND COALESCE(i.del_flag, 0) = 0 AND COALESCE(i.delete_status, 0) = 0 AND (i.starter = :uid "
                        + "OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s WHERE s.inst_id = :instId "
                        + "AND s.user_id = :uid AND s.tenant_id = :tenantText "
                        + "AND (s.del_flag = 0 OR s.del_flag IS NULL)) "
                        + "OR EXISTS (SELECT 1 FROM fe_wf_task t WHERE t.proc_inst_id = :instId "
                        + "AND t.assignee = :uid AND t.tenant_id = :tenantNum "
                        + "AND (t.del_flag = 0 OR t.del_flag IS NULL)))",
                new MapSqlParameterSource("instId", instId).addValue("tenantNum", workflowTenantNum(tenant))
                        .addValue("tenantText", tenant).addValue("uid", uid), Long.class);
        if (rows == null || rows == 0) {
            log.warn("[WORKFLOW_WRITE_DENIED] action={} tenant={} user={} instId={}", action, tenant, uid, instId);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 无权操作该流程实例或实例不属于当前租户: " + instId);
        }
    }

    /** 转办目标员工必须属于当前租户且处于启用状态，避免把任务转出本租户。 */
    private void guardWorkflowTransferTarget(String tenant, String targetUserId) {
        if (workflowGuardJdbc == null) {
            throw new IllegalStateException("[WORKFLOW_WRITE_GUARD_UNAVAILABLE] 流程写守卫未装配，已拒绝执行: workflow.task.transfer");
        }
        long targetId;
        try {
            targetId = Long.parseLong(targetUserId == null ? "" : targetUserId.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[workflow.task.transfer] targetUserId 必须是数字员工ID");
        }
        Long rows = workflowGuardJdbc.queryForObject(
                "SELECT count(*) FROM sys_user WHERE user_id = :targetId AND tenant_id = :tenantText "
                        + "AND COALESCE(del_flag, '0') = '0' AND COALESCE(status, '0') = '0'",
                new MapSqlParameterSource("targetId", targetId).addValue("tenantText", tenant), Long.class);
        if (rows == null || rows == 0) {
            log.warn("[WORKFLOW_WRITE_DENIED] action=workflow.task.transfer tenant={} targetUserId={} reason=target-not-in-tenant",
                    tenant, targetUserId);
            throw new ServiceException("[WORKFLOW_FORBIDDEN] 转办目标员工不存在或不属于当前租户: " + targetUserId);
        }
    }

    /** 遗留流程表 fe_wf_* 的 tenant_id 为 bigint：非数字租户返回 -1，保证不命中任何行（fail-closed）。 */
    private static long workflowTenantNum(String tenantId) {
        if (tenantId == null || !tenantId.matches("\\d{1,18}")) {
            return -1L;
        }
        try {
            return Long.parseLong(tenantId);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    @Override
    public Map<String, Object> saveFormData(String tenantId, Long userId, String formKey, int version,
                                            Map<String, Object> formData, boolean draft, String bizKey) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FormDataSaveService.SaveResult saved = formDataSaveService.saveStandalone(
                    formKey, version, formData, draft, uid, blankToNull(bizKey));
            if (!saved.success) {
                throw new IllegalStateException(saved.error == null ? "表单数据保存失败" : saved.error);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("formKey", saved.formKey);
            out.put("formVersion", saved.formVersion);
            out.put("bizKey", saved.bizKey);
            out.put("tableName", saved.tableName);
            out.put("draft", draft);
            return out;
        });
    }

    @Override
    public Map<String, Object> sendImMessage(String tenantId, Long userId, String fromUsername, String toUserId,
                                             String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            MessageDTO msg = imMessageService.sendServerFriendMessage(uid, fromUsername, toUserId, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("msgId", msg.getMsgId());
            out.put("fromUserId", uid);
            out.put("toUserId", toUserId);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submitLeave(String tenantId, Long userId, Long leaveTypeId, String startTime,
                                           String endTime, String reason, Long agentId, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            HrAttRequestCmd cmd = new HrAttRequestCmd();
            cmd.setKind("leave");
            cmd.setUserId(userId);
            cmd.setLeaveTypeId(leaveTypeId);
            cmd.setStartTime(startTime);
            cmd.setEndTime(endTime);
            cmd.setReason(reason);
            cmd.setAgentId(agentId);
            cmd.setRemark(remark);
            Long requestId = attRequestService.create(cmd);
            attRequestEffectService.submit(requestId);
            HrAttRequest saved = attRequestService.detail(requestId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("requestId", String.valueOf(requestId));
            out.put("hours", saved == null ? null : saved.getHours());
            out.put("approvalStatus", saved == null ? "pending" : saved.getApprovalStatus());
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCollabTask(String tenantId, Long userId, String userName, String title,
                                                String description, Integer priority, Long ownerId,
                                                String dueDate, Long projectId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().create(tenantId, userId, blankToDefault(userName, uid),
                title, description, priority, ownerId, parseDateTime(dueDate), projectId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> assignCollabTask(String tenantId, Long userId, String userName, Long taskId,
                                                Long executorId, String executorName) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().assign(tenantId, userId, blankToDefault(userName, uid),
                taskId, executorId, executorName));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> completeCollabTask(String tenantId, Long userId, String userName, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().complete(tenantId, userId, blankToDefault(userName, uid), taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTaskStatus(String tenantId, Long userId, String userName, Long taskId,
                                                Integer status, String reason) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> collabTaskAction().updateStatus(tenantId, userId,
                blankToDefault(userName, uid), taskId, status, reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFileFolder(String tenantId, Long userId, String userName,
                                                String folderName, Long parentId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long id = fileOperationService.createFolder(folderName, parentId, uid, blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("fileId", String.valueOf(id));
            out.put("fileName", folderName);
            out.put("folder", true);
            out.put("sourceRefs", List.of(Map.of("type", "FileRecord", "id", String.valueOf(id), "title", folderName)));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> moveFile(String tenantId, Long userId, Long fileId, Long targetParentId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean moved = fileOperationService.moveFile(fileId, targetParentId, uid);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", moved);
            out.put("fileId", String.valueOf(fileId));
            out.put("parentId", targetParentId == null ? null : String.valueOf(targetParentId));
            out.put("moved", moved);
            out.put("sourceRefs", List.of(Map.of("type", "FileRecord", "id", String.valueOf(fileId))));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> renameFile(String tenantId, Long userId, Long fileId, String newName) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean renamed = fileOperationService.renameFile(fileId, newName, uid);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", renamed);
            out.put("fileId", String.valueOf(fileId));
            out.put("fileName", newName);
            out.put("updated", renamed);
            out.put("sourceRefs", List.of(Map.of("type", "FileRecord", "id", String.valueOf(fileId), "title", newName)));
            return out;
        });
    }

    // ==================== 批次 2：38 个写能力的领域网关入口（ADR-002 G3） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateAssetInfo(String tenantId, Long userId, Long id, String status,
                                               String useStatus, String locationPath, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            AssetInfo saved = assetCommandService.updateOwnedInfo(tenantId, userId, id,
                    status, useStatus, locationPath, remark);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("assetId", String.valueOf(saved.getId()));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createAssetPurchaseOrder(String tenantId, Long userId, Long supplierId,
                                                        String contractNo, BigDecimal totalAmount,
                                                        String orderDate, String expectedDate, String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            AssetPurchaseOrder saved = purchaseService.createDraft(tenantId, userId, supplierId, contractNo,
                    totalAmount, parseDate(orderDate, "orderDate"), parseDate(expectedDate, "expectedDate"), remark);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("orderId", String.valueOf(saved.getId()));
            out.put("orderNo", saved.getOrderNo());
            out.put("totalAmount", saved.getTotalAmount());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCalendarEvent(String tenantId, Long userId, String title,
                                                   String startTime, String endTime, String content,
                                                   String location, Boolean allDay) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            CalendarEvent saved = calendarEventService.createPersonalEvent(tenantId, userId, title,
                    parseDateTime(startTime, "startTime"), parseDateTime(endTime, "endTime"),
                    content, location, Boolean.TRUE.equals(allDay));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("eventId", String.valueOf(saved.getId()));
            out.put("title", saved.getTitle());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmCustomer(String tenantId, Long userId, String customerName,
                                                 String customerType, String industry, String contactPhone,
                                                 String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmCustomer saved = customerService.createByCapability(tenantId, customerName, customerType,
                    industry, remark, contactPhone);
            if (saved == null) {
                throw new IllegalStateException("客户创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("customerId", String.valueOf(saved.getId()));
            out.put("customerNo", saved.getCustomerNo());
            out.put("customerName", saved.getCustomerName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmFollowup(String tenantId, Long userId, String bizType, Long bizId,
                                                 String followType, String content, String nextContent,
                                                 String nextTime) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmFollowup saved = followupService.createByCapability(tenantId, bizType, bizId, followType,
                    content, nextContent, parseDateTime(nextTime, "nextTime"));
            if (saved == null) {
                throw new IllegalStateException("跟进记录创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("followupId", String.valueOf(saved.getId()));
            out.put("bizType", saved.getBizType());
            out.put("bizId", String.valueOf(saved.getBizId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createCrmOpportunity(String tenantId, Long userId, String oppName,
                                                    Long customerId, BigDecimal amount, String stage,
                                                    String remark) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FeCrmOpportunity saved = opportunityService.createByCapability(tenantId, oppName, customerId,
                    amount, stage, remark);
            if (saved == null) {
                throw new IllegalStateException("商机创建失败");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("opportunityId", String.valueOf(saved.getId()));
            out.put("oppNo", saved.getOppNo());
            out.put("oppName", saved.getOppName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteFile(String tenantId, Long userId, Long fileId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean deleted = fileOperationService.deleteOwnFile(tenantId, fileId, uid);
            if (!deleted) {
                throw new IllegalArgumentException("文件不存在或仅创建人可删除：" + fileId);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("fileId", String.valueOf(fileId));
            out.put("deleted", true);
            out.put("sourceRefs", List.of(Map.of("type", "FileRecord", "id", String.valueOf(fileId))));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormDesign(String tenantId, Long userId, String formName,
                                                String groupName, String description, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.createDesign(tenantId, uid, formName,
                groupName, description, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateFormDesign(String tenantId, Long userId, Long formId, String formName,
                                                String description, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.updateDesign(tenantId, uid, formId,
                formName, description, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishFormDesign(String tenantId, Long userId, Long formId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.publishDesign(tenantId, uid, formId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteFormDesign(String tenantId, Long userId, Long formId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.deleteDesign(tenantId, uid, formId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormFieldVersion(String tenantId, Long userId, String userName,
                                                      boolean admin, String formId, String fieldProp,
                                                      String versionName, String fieldContent) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formDesignService.createFieldVersion(tenantId, uid,
                blankToDefault(userName, uid), admin, formId, fieldProp, versionName, fieldContent));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFormTableDoc(String tenantId, Long userId, String docName,
                                                  String docType, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> formTableDocService.create(tenantId, uid, docName, docType, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createInfoArticle(String tenantId, Long userId, String userName,
                                                 String title, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long articleId = communityService.createOwnedArticle(tenantId, uid, userName, title, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("articleId", String.valueOf(articleId));
            out.put("title", title);
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateInfoArticle(String tenantId, Long userId, Long articleId,
                                                 String title, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            boolean updated = communityService.updateOwnedArticle(tenantId, uid, articleId, title, content);
            if (!updated) {
                throw new IllegalArgumentException("文章不存在或仅作者可编辑：" + articleId);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("articleId", String.valueOf(articleId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createMeeting(String tenantId, Long userId, String userName, String title,
                                             String useDate, String startTime, String endTime,
                                             String content, String type) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Meeting saved = meetingService.createByCapability(tenantId, title, parseDate(useDate, "useDate"),
                    parseTime(startTime, "startTime"), parseTime(endTime, "endTime"), content, type,
                    userId, blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(saved.getId()));
            out.put("code", saved.getCode());
            out.put("title", saved.getTitle());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cancelMeeting(String tenantId, Long userId, String userName, Long meetingId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Meeting saved = meetingService.cancelByHostOrCreator(tenantId, meetingId, userId,
                    blankToDefault(userName, uid));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(meetingId));
            out.put("status", saved.getStatus());
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> replyMeeting(String tenantId, Long userId, Long meetingId, String reply) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Participant saved = meetingService.replyByParticipant(tenantId, meetingId, userId, reply);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("meetingId", String.valueOf(meetingId));
            out.put("reply", saved.getReply());
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sendNotice(String tenantId, Long userId, String toUserId, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            FlowEngineSysNotice saved = sysNoticeService.sendDirectNotice(tenantId, userId, toUserId, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("noticeId", String.valueOf(saved.getId()));
            out.put("toUserId", saved.getToUserId());
            out.put("sent", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrCheckin(String tenantId, Long userId, Long krId, BigDecimal currentValue,
                                                String confidence, String progressDesc, Long planId, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        String confidenceCode = requireConfidenceCode(confidence);
        return inTenant(tenantId, () -> checkinService.createFromCapability(tenantId, userId, krId,
                currentValue, confidenceCode, progressDesc, planId, taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteOkrObjective(String tenantId, Long userId, Long objectiveId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.deleteFromCapability(tenantId, userId, objectiveId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrKeyResult(String tenantId, Long userId, Long objectiveId, String title,
                                                  String description, String unit, BigDecimal startValue,
                                                  BigDecimal targetValue, BigDecimal currentValue) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> keyResultService.createFromCapability(tenantId, userId, objectiveId,
                title, description, unit, startValue, targetValue, currentValue));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateOkrKeyResult(String tenantId, Long userId, Long krId, String title,
                                                  BigDecimal currentValue, String status, String confidence) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        String confidenceCode = requireConfidenceCode(confidence);
        return inTenant(tenantId, () -> keyResultService.updateFromCapability(tenantId, userId, krId,
                title, currentValue, status, confidenceCode));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrObjective(String tenantId, Long userId, Long deptId, Long cycleId,
                                                  String title, String description, BigDecimal weight) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.createFromCapability(tenantId, userId, deptId,
                cycleId, title, description, weight));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOkrPlan(String tenantId, Long userId, Long objectiveId, Long krId,
                                             String title, String description, String startDate, String endDate,
                                             List<Map<String, Object>> tasks) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        List<OkrTaskCreateCmd> taskCmds = toOkrTaskCmds(tasks);
        return inTenant(tenantId, () -> planService.createFromCapability(tenantId, userId, objectiveId, krId,
                title, description, parseDate(startDate, "startDate"), parseDate(endDate, "endDate"), taskCmds));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateOkrObjective(String tenantId, Long userId, Long objectiveId, String title,
                                                  String description, String status, Integer progress) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> objectiveService.updateFromCapability(tenantId, userId, objectiveId,
                title, description, status, progress));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createProject(String tenantId, Long userId, String name, String description,
                                             String plannedStart, String plannedEnd, String visibility,
                                             Long typeId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            PmProject entity = new PmProject()
                    .setName(name)
                    .setDescription(description)
                    .setPlannedStart(parseDate(plannedStart, "plannedStart"))
                    .setPlannedEnd(parseDate(plannedEnd, "plannedEnd"))
                    .setVisibility(blankToNull(visibility))
                    .setTypeId(typeId);
            Long projectId = pmProjectService.create(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("code", entity.getProjectCode());
            out.put("name", entity.getName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateProject(String tenantId, Long userId, Long projectId, String name,
                                             String description, Integer version) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        if (version == null) {
            throw new IllegalArgumentException("更新项目必须提供乐观锁版本 version");
        }
        // 刻意不提供 status / progress 形参：
        // 项目状态由领域状态机承载（submitReview / review / start / cancel / archive，
        // 各自带 requireSubmittable / requireReviewable / requireStartable / requireCancellable / requireArchivable 门禁），
        // 通用 update 写 status 等于绕过状态机；progress 在领域侧没有任何写入口（仅创建时置 0），
        // 写进去只会得到一个没人维护的列。原先「收参数但不落库、仍返回 updated=true」是假成功，已改为签名层面不给这个口子。
        return inTenant(tenantId, () -> {
            PmProject entity = new PmProject()
                    .setId(projectId)
                    .setName(blankToNull(name))
                    .setDescription(blankToNull(description))
                    .setVersion(version);
            pmProjectService.update(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createProjectIssue(String tenantId, Long userId, Long projectId, String title,
                                                  String description, String issueType, String priority,
                                                  String targetDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            PmIssue entity = new PmIssue()
                    .setProjectId(projectId)
                    .setTitle(title)
                    .setDescription(description)
                    .setIssueType(blankToNull(issueType))
                    .setPriority(blankToNull(priority))
                    .setTargetDate(parseDate(targetDate, "targetDate"));
            Long issueId = pmIssueService.insert(entity);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("issueId", String.valueOf(issueId));
            out.put("issueCode", entity.getIssueCode());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addProjectMember(String tenantId, Long userId, Long projectId,
                                                Long memberUserId, String roleCode) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        if (memberUserId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        return inTenant(tenantId, () -> {
            String summary = pmMemberService.add(projectId, List.of(memberUserId),
                    blankToDefault(roleCode, "member"), 100);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("userId", String.valueOf(memberUserId));
            out.put("added", addedFromSummary(summary));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioPage(String tenantId, Long userId, Long projectId, String pageName,
                                                Integer width, Integer height) {
        return createStudioPage(tenantId, userId, projectId, pageName, width, height, null, null, null, null);
    }

    /**
     * 20261227-chenweihua：studio.page.create 契约扩展执行入口（canvasId/sortOrder/content/background）。
     * 输出补齐前端依赖的 canvasId（字符串），既有 pageId/pageName/created 保持兼容。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioPage(String tenantId, Long userId, Long projectId, String pageName,
                                                Integer width, Integer height, Long canvasId, Integer sortOrder,
                                                String content, String background) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioPage saved = studioPageService.createOwned(tenantId, userId, projectId, pageName, width, height,
                    canvasId, sortOrder, content, background);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("pageId", String.valueOf(saved.getId()));
            out.put("pageName", saved.getPageName());
            out.put("canvasId", saved.getCanvasId() == null ? "" : String.valueOf(saved.getCanvasId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioProject(String tenantId, Long userId, String projectName,
                                                   String projectType, String description) {
        return createStudioProject(tenantId, userId, projectName, projectType, description,
                null, null, null, null, null, null);
    }

    /**
     * 20261227-chenweihua：studio.project.create 契约扩展执行入口，对齐 legacy 项目创建字段
     * （libraryJson/canvasWidth/canvasHeight/status/coverUrl/starred 与默认画布/首屏页创建）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioProject(String tenantId, Long userId, String projectName,
                                                   String projectType, String description, String libraryJson,
                                                   Integer canvasWidth, Integer canvasHeight, String status,
                                                   String coverUrl, String starred) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioProject saved = studioProjectService.createOwned(tenantId, userId, projectName,
                    projectType, description, libraryJson, canvasWidth, canvasHeight, status, coverUrl, starred);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(saved.getId()));
            out.put("projectName", saved.getProjectName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioProject(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Integer revision, String projectName, String projectType,
                                                   String description, String coverUrl) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioProjectService.updateOwned(tenantId, userId, admin, projectId, revision,
                    projectName, projectType, description, coverUrl);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("revision", newRevision);
            out.put("updated", true);
            return out;
        });
    }

    /**
     * 20261227-chenweihua：studio.project.update 契约扩展执行入口，补齐 legacy 项目更新会写的
     * libraryJson / canvasWidth / canvasHeight / status 字段；乐观锁语义与冲突文案由领域服务保持。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioProject(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Integer revision, String projectName, String projectType,
                                                   String description, String coverUrl, String libraryJson,
                                                   Integer canvasWidth, Integer canvasHeight, String status) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioProjectService.updateOwned(tenantId, userId, admin, projectId, revision,
                    projectName, projectType, description, coverUrl, libraryJson, canvasWidth, canvasHeight, status);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("revision", newRevision);
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioPage(String tenantId, Long userId, boolean admin, Long pageId,
                                                Integer revision, String pageName, Integer width, Integer height,
                                                String background, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioPageService.updateOwned(tenantId, userId, admin, pageId, revision,
                    pageName, width, height, background, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("pageId", String.valueOf(pageId));
            out.put("revision", newRevision);
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> patchStudioPage(String tenantId, Long userId, boolean admin, Long pageId,
                                               Integer revision, List<Map<String, Object>> upserts,
                                               List<String> deletes, Map<String, Object> view) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioPageService.patchOwned(tenantId, userId, admin, pageId, revision,
                    upserts, deletes, view);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("pageId", String.valueOf(pageId));
            out.put("revision", newRevision);
            out.put("patched", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioVersion(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Long pageId, String versionLabel) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long versionId = studioVersionService.createSnapshotOwned(tenantId, userId, admin,
                    projectId, pageId, versionLabel);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("versionId", String.valueOf(versionId));
            out.put("projectId", String.valueOf(projectId));
            out.put("pageId", String.valueOf(pageId));
            out.put("created", true);
            return out;
        });
    }

    /**
     * 20261227-chenweihua：studio.version.create 契约扩展执行入口，支持客户端上传 snapshot 与
     * nodeCount、pageId 可空（缺省回空串保持既有输出字段形状），页面归属/租户/事件仍由网关与领域服务承担。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioVersion(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Long pageId, String versionLabel, String snapshot,
                                                   Integer nodeCount) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            Long versionId = studioVersionService.createSnapshotOwned(tenantId, userId, admin,
                    projectId, pageId, versionLabel, snapshot, nodeCount);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("versionId", String.valueOf(versionId));
            out.put("projectId", String.valueOf(projectId));
            out.put("pageId", pageId == null ? "" : String.valueOf(pageId));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> restoreStudioVersion(String tenantId, Long userId, boolean admin, Long versionId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioVersionService.restoreOwned(tenantId, userId, admin, versionId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("versionId", String.valueOf(versionId));
            out.put("revision", newRevision);
            out.put("restored", true);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioProjects(String tenantId, Long userId, String keyword, Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioProject> rows = studioQueryService.listProjects(tenantId, userId, keyword,
                    limit == null ? 10 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioProject p : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("projectId", String.valueOf(p.getId()));
                row.put("projectName", p.getProjectName());
                row.put("projectType", p.getProjectType());
                row.put("width", p.getCanvasWidth());
                row.put("height", p.getCanvasHeight());
                row.put("status", p.getStatus());
                row.put("revision", p.getRevision());
                row.put("createTime", studioTime(p.getCreateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> getStudioProjectDetail(String tenantId, Long userId, boolean admin, Long projectId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioProject p = studioQueryService.getProjectDetail(tenantId, userId, admin, projectId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(p.getId()));
            out.put("projectName", p.getProjectName());
            out.put("projectType", p.getProjectType());
            out.put("description", p.getDescription());
            out.put("width", p.getCanvasWidth());
            out.put("height", p.getCanvasHeight());
            out.put("coverUrl", p.getCoverUrl());
            out.put("status", p.getStatus());
            out.put("revision", p.getRevision());
            out.put("createBy", p.getCreateBy());
            out.put("createTime", studioTime(p.getCreateTime()));
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioPages(String tenantId, Long userId, boolean admin, Long projectId,
                                               Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioPage> rows = studioQueryService.listPages(tenantId, userId, admin, projectId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioPage p : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("pageId", String.valueOf(p.getId()));
                row.put("pageName", p.getPageName());
                row.put("sortOrder", p.getSortOrder());
                row.put("width", p.getWidth());
                row.put("height", p.getHeight());
                row.put("revision", p.getRevision());
                row.put("updateTime", studioTime(p.getUpdateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> getStudioPageDetail(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Long pageId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioPage p = studioQueryService.getPageDetail(tenantId, userId, admin, projectId, pageId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("pageId", String.valueOf(p.getId()));
            out.put("pageName", p.getPageName());
            out.put("sortOrder", p.getSortOrder());
            out.put("width", p.getWidth());
            out.put("height", p.getHeight());
            out.put("background", p.getBackground());
            out.put("content", studioCut(p.getContent(), 6000));
            out.put("revision", p.getRevision());
            out.put("createBy", p.getCreateBy());
            out.put("updateTime", studioTime(p.getUpdateTime()));
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioComponents(String tenantId, Long userId, boolean admin, Long projectId,
                                                    Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioComponent> rows = studioQueryService.listComponents(tenantId, userId, admin, projectId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioComponent c : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("componentId", String.valueOf(c.getId()));
                row.put("componentName", c.getComponentName());
                row.put("description", c.getDescription());
                row.put("setId", c.getSetId() == null ? null : String.valueOf(c.getSetId()));
                row.put("updateTime", studioTime(c.getUpdateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioAssets(String tenantId, Long userId, boolean admin, Long projectId,
                                                Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioAsset> rows = studioQueryService.listAssets(tenantId, userId, admin, projectId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioAsset a : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("assetId", String.valueOf(a.getId()));
                row.put("assetName", a.getAssetName());
                row.put("assetType", a.getAssetType());
                row.put("mimeType", a.getMimeType());
                row.put("fileSize", a.getFileSize());
                row.put("createTime", studioTime(a.getCreateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioVersions(String tenantId, Long userId, boolean admin, Long projectId,
                                                  Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioVersion> rows = studioQueryService.listVersions(tenantId, userId, admin, projectId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioVersion v : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("versionId", String.valueOf(v.getId()));
                row.put("versionLabel", v.getVersionLabel());
                row.put("pageId", v.getPageId() == null ? null : String.valueOf(v.getPageId()));
                row.put("nodeCount", v.getNodeCount());
                row.put("createBy", v.getCreateBy());
                row.put("createTime", studioTime(v.getCreateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioCanvases(String tenantId, Long userId, boolean admin, Long projectId,
                                                  Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioCanvas> rows = studioQueryService.listCanvases(tenantId, userId, admin, projectId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioCanvas c : rows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("canvasId", String.valueOf(c.getId()));
                row.put("canvasName", c.getCanvasName());
                row.put("sortOrder", c.getSortOrder());
                row.put("width", c.getWidth());
                row.put("height", c.getHeight());
                row.put("background", c.getBackground());
                row.put("revision", c.getRevision());
                row.put("updateTime", studioTime(c.getUpdateTime()));
                items.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioCanvas(String tenantId, Long userId, boolean admin, Long projectId,
                                                  String canvasName, Integer width, Integer height, String background) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioCanvas saved = studioCanvasService.createOwned(tenantId, userId, admin, projectId,
                    canvasName, width, height, background);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("canvasId", String.valueOf(saved.getId()));
            out.put("projectId", String.valueOf(saved.getProjectId()));
            out.put("canvasName", saved.getCanvasName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioCanvas(String tenantId, Long userId, boolean admin, Long canvasId,
                                                  Integer revision, String canvasName, Integer width, Integer height,
                                                  String background) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int newRevision = studioCanvasService.updateOwned(tenantId, userId, admin, canvasId, revision,
                    canvasName, width, height, background);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("canvasId", String.valueOf(canvasId));
            out.put("revision", newRevision);
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sortStudioCanvas(String tenantId, Long userId, boolean admin,
                                                List<Map<String, Object>> orders) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioCanvasService.sortOwned(tenantId, userId, admin, orders);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("updated", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioCanvas(String tenantId, Long userId, boolean admin, List<String> ids) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioCanvasService.deleteOwned(tenantId, userId, admin, studioIds(ids));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("deleted", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    public Map<String, Object> getStudioComponentDetail(String tenantId, Long userId, boolean admin, Long componentId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioComponent c = studioQueryService.getComponentDetail(tenantId, userId, admin, componentId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("componentId", String.valueOf(c.getId()));
            out.put("projectId", String.valueOf(c.getProjectId()));
            out.put("componentName", c.getComponentName());
            out.put("description", c.getDescription());
            out.put("mainNodeId", c.getMainNodeId());
            out.put("setId", c.getSetId() == null ? null : String.valueOf(c.getSetId()));
            out.put("variantValues", c.getVariantValues());
            out.put("propDefs", c.getPropDefs());
            out.put("updateTime", studioTime(c.getUpdateTime()));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioComponent(String tenantId, Long userId, boolean admin, Long projectId,
                                                     String componentName, String mainNodeId, String description,
                                                     String variantValues, String propDefs) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioComponent saved = studioComponentService.createOwned(tenantId, userId, admin, projectId,
                    componentName, mainNodeId, description, variantValues, propDefs);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("componentId", String.valueOf(saved.getId()));
            out.put("projectId", String.valueOf(saved.getProjectId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioComponent(String tenantId, Long userId, boolean admin, Long componentId,
                                                     String componentName, String mainNodeId, String description,
                                                     String variantValues, String propDefs) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            studioComponentService.updateOwned(tenantId, userId, admin, componentId, componentName,
                    mainNodeId, description, variantValues, propDefs);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("componentId", String.valueOf(componentId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioComponent(String tenantId, Long userId, boolean admin, List<String> ids) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioComponentService.deleteOwned(tenantId, userId, admin, studioIds(ids));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("deleted", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> registerStudioAsset(String tenantId, Long userId, boolean admin, Long projectId,
                                                   String assetName, String assetType, String mimeType, String fileUrl,
                                                   Long fileSize, Integer width, Integer height) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioAsset saved = studioAssetService.registerOwned(tenantId, userId, admin, projectId,
                    assetName, assetType, mimeType, fileUrl, fileSize, width, height);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("assetId", String.valueOf(saved.getId()));
            out.put("projectId", String.valueOf(saved.getProjectId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioAsset(String tenantId, Long userId, boolean admin, List<String> ids) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioAssetService.deleteOwned(tenantId, userId, admin, studioIds(ids));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("deleted", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioTemplates(String tenantId, Long userId, String scope, String keyword,
                                                   Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioTemplate> rows = studioQueryService.listTemplates(tenantId, userId, scope, keyword,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioTemplate t : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("templateId", String.valueOf(t.getId()));
                item.put("name", t.getName());
                item.put("scope", t.getScope());
                item.put("description", t.getDescription());
                item.put("cover", t.getCover());
                item.put("source", t.getSource());
                item.put("status", t.getStatus());
                item.put("createTime", studioTime(t.getCreateTime()));
                items.add(item);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioTemplate(String tenantId, Long userId, boolean admin, String name,
                                                    String scope, String description, String cover, String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioTemplate saved = studioTemplateService.createOwned(tenantId, userId, admin, name, scope,
                    description, cover, content);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("templateId", String.valueOf(saved.getId()));
            out.put("name", saved.getName());
            out.put("scope", saved.getScope());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioTemplate(String tenantId, Long userId, boolean admin, List<String> ids) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioTemplateService.deleteOwned(tenantId, userId, admin, studioIds(ids));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("deleted", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioTokenCollections(String tenantId, Long userId, boolean admin, Long projectId,
                                                          Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioTokenCollection> rows = studioQueryService.listTokenCollections(tenantId, userId, admin,
                    projectId, limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioTokenCollection c : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("collectionId", String.valueOf(c.getId()));
                item.put("projectId", String.valueOf(c.getProjectId()));
                item.put("collectionName", c.getCollectionName());
                item.put("modes", c.getModes());
                item.put("tokens", c.getTokens());
                item.put("isReadonly", c.getIsReadonly());
                item.put("updateTime", studioTime(c.getUpdateTime()));
                items.add(item);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioTokenCollection(String tenantId, Long userId, boolean admin,
                                                           Long projectId, String collectionName, String modes,
                                                           String tokens) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioTokenCollection saved = studioTokenCollectionService.createOwned(tenantId, userId, admin,
                    projectId, collectionName, modes, tokens);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("collectionId", String.valueOf(saved.getId()));
            out.put("projectId", String.valueOf(saved.getProjectId()));
            out.put("collectionName", saved.getCollectionName());
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioTokenCollection(String tenantId, Long userId, boolean admin,
                                                           Long collectionId, String collectionName, String modes,
                                                           String tokens) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            studioTokenCollectionService.updateOwned(tenantId, userId, admin, collectionId, collectionName,
                    modes, tokens);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("collectionId", String.valueOf(collectionId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioTokenCollection(String tenantId, Long userId, boolean admin,
                                                           List<String> ids) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            int count = studioTokenCollectionService.deleteOwned(tenantId, userId, admin, studioIds(ids));
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("deleted", true);
            out.put("count", count);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioVariables(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Long pageId, Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioVariable> rows = studioQueryService.listVariables(tenantId, userId, admin, projectId,
                    pageId, limit == null ? 30 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioVariable v : rows) {
                items.add(variableItem(v));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveStudioVariables(String tenantId, Long userId, boolean admin, Long projectId,
                                                   Long pageId, List<Map<String, Object>> upserts,
                                                   List<String> deleteIds) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioVariableBatchRequest req = new StudioVariableBatchRequest();
            req.setProjectId(projectId == null ? null : String.valueOf(projectId));
            req.setPageId(pageId == null ? null : String.valueOf(pageId));
            List<StudioVariableBatchRequest.StudioVariableUpsertItem> items = new ArrayList<>();
            if (upserts != null) {
                for (Map<String, Object> raw : upserts) {
                    if (raw == null) {
                        continue;
                    }
                    StudioVariableBatchRequest.StudioVariableUpsertItem item =
                            new StudioVariableBatchRequest.StudioVariableUpsertItem();
                    item.setId(mapText(raw, "id"));
                    item.setTempId(mapText(raw, "tempId"));
                    item.setScope(mapText(raw, "scope"));
                    item.setName(mapText(raw, "name"));
                    item.setValue(mapText(raw, "value"));
                    item.setValueType(mapText(raw, "valueType"));
                    item.setSortNo(mapInt(raw, "sortNo", "studio.variable.save"));
                    item.setRevision(mapInt(raw, "revision", "studio.variable.save"));
                    items.add(item);
                }
            }
            req.setUpserts(items);
            req.setDeleteIds(deleteIds == null ? List.of() : deleteIds);
            List<StudioVariable> saved = studioVariableService.batchSaveOwned(tenantId, userId, admin, req);
            List<Map<String, Object>> outItems = new ArrayList<>(saved.size());
            for (StudioVariable v : saved) {
                outItems.add(variableItem(v));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", outItems);
            out.put("count", outItems.size());
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioEvents(String tenantId, Long userId, boolean admin, Long projectId,
                                                Long pageId, Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioEvent> rows = studioQueryService.listEvents(tenantId, userId, admin, projectId, pageId,
                    limit == null ? 30 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioEvent e : rows) {
                items.add(eventItem(e));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveStudioEvents(String tenantId, Long userId, boolean admin, Long projectId,
                                                Long pageId, List<Map<String, Object>> upserts,
                                                List<String> deleteIds) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            StudioEventBatchRequest req = new StudioEventBatchRequest();
            req.setProjectId(projectId == null ? null : String.valueOf(projectId));
            req.setPageId(pageId == null ? null : String.valueOf(pageId));
            List<StudioEventBatchRequest.StudioEventUpsertItem> items = new ArrayList<>();
            if (upserts != null) {
                for (Map<String, Object> raw : upserts) {
                    if (raw == null) {
                        continue;
                    }
                    StudioEventBatchRequest.StudioEventUpsertItem item =
                            new StudioEventBatchRequest.StudioEventUpsertItem();
                    item.setId(mapText(raw, "id"));
                    item.setTempId(mapText(raw, "tempId"));
                    item.setNodeId(mapText(raw, "nodeId"));
                    item.setScope(mapText(raw, "scope"));
                    item.setTrigger(mapText(raw, "trigger"));
                    item.setTriggerParam(mapText(raw, "triggerParam"));
                    item.setActions(mapText(raw, "actions"));
                    item.setSortNo(mapInt(raw, "sortNo", "studio.event.save"));
                    item.setEnabled(mapText(raw, "enabled"));
                    item.setRevision(mapInt(raw, "revision", "studio.event.save"));
                    items.add(item);
                }
            }
            req.setUpserts(items);
            req.setDeleteIds(deleteIds == null ? List.of() : deleteIds);
            List<StudioEvent> saved = studioEventService.batchSaveOwned(tenantId, userId, admin, req);
            List<Map<String, Object>> outItems = new ArrayList<>(saved.size());
            for (StudioEvent e : saved) {
                outItems.add(eventItem(e));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", outItems);
            out.put("count", outItems.size());
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioAiDrafts(String tenantId, Long userId, boolean admin, Long pageId,
                                                  Integer limit) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> {
            List<StudioAiDraft> rows = studioAiDraftService.listOwned(tenantId, userId, admin, pageId,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioAiDraft draft : rows) {
                items.add(draftItem(draft));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> getStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> draftItem(studioAiDraftService.getOwned(tenantId, userId, admin,
                draftId)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> applyStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId,
                                                  Integer expectedRevision, String versionLabel) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> studioAiDraftService.applyOwned(tenantId, userId, admin, draftId,
                expectedRevision, versionLabel));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollbackStudioAiDraft(String tenantId, Long userId, boolean admin, Long draftId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> studioAiDraftService.rollbackOwned(tenantId, userId, admin, draftId));
    }

    @Override
    public Map<String, Object> listStudioComments(String tenantId, Long userId, boolean admin, Long projectId,
                                                  Long pageId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            List<StudioComment> rows = studioCommentService.listOwned(tenantId, userId, admin, projectId, pageId);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioComment row : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("commentId", String.valueOf(row.getId()));
                item.put("projectId", String.valueOf(row.getProjectId()));
                item.put("pageId", row.getPageId() == null ? null : String.valueOf(row.getPageId()));
                item.put("parentId", row.getParentId() == null ? null : String.valueOf(row.getParentId()));
                item.put("nodeId", row.getNodeId());
                item.put("posX", row.getPosX());
                item.put("posY", row.getPosY());
                item.put("content", row.getContent());
                item.put("resolved", row.getResolved());
                item.put("createBy", row.getCreateBy());
                item.put("createTime", studioTime(row.getCreateTime()));
                item.put("updateTime", studioTime(row.getUpdateTime()));
                items.add(item);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addStudioComment(String tenantId, Long userId, boolean admin, Long projectId,
                                                Long pageId, Long parentId, String nodeId, String content,
                                                BigDecimal posX, BigDecimal posY, String resolved) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            StudioComment saved = studioCommentService.addOwned(tenantId, userId, admin, projectId, pageId,
                    parentId, nodeId, content, posX, posY, resolved);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("commentId", String.valueOf(saved.getId()));
            out.put("created", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStudioComment(String tenantId, Long userId, boolean admin, Long commentId,
                                                   String content, String resolved) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            studioCommentService.updateOwned(tenantId, userId, admin, commentId, content, resolved);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("commentId", String.valueOf(commentId));
            out.put("updated", true);
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteStudioComments(String tenantId, Long userId, boolean admin, List<Long> ids) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            int count = studioCommentService.deleteOwned(tenantId, userId, admin, ids);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("count", count);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioCollabMembers(String tenantId, Long userId, boolean admin, Long projectId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", studioCollabService.listMembersOwned(tenantId, userId, admin, projectId));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> setStudioCollabMemberRole(String tenantId, Long userId, boolean admin, Long projectId,
                                                         String targetUserId, String role) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> studioCollabService.setMemberRoleOwned(tenantId, userId, admin,
                projectId, targetUserId, role));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioShareLink(String tenantId, Long userId, boolean admin, Long projectId,
                                                     String permission) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> studioCollabService.ensureShareLinkOwned(tenantId, userId, admin,
                projectId, permission));
    }

    @Override
    public Map<String, Object> getStudioViewSession(String tenantId, Long userId, boolean admin, Long projectId,
                                                    Long pageId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            StudioViewSession session = studioViewSessionService.getOwned(tenantId, userId, admin, projectId, pageId);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("pageId", String.valueOf(pageId));
            out.put("x", session.getViewX());
            out.put("y", session.getViewY());
            out.put("zoom", session.getViewZoom());
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveStudioViewSession(String tenantId, Long userId, boolean admin, Long projectId,
                                                     Long pageId, BigDecimal x, BigDecimal y, BigDecimal zoom) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            StudioViewSession saved = studioViewSessionService.saveOwned(tenantId, userId, admin,
                    projectId, pageId, x, y, zoom);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("projectId", String.valueOf(projectId));
            out.put("pageId", String.valueOf(pageId));
            out.put("x", saved.getViewX());
            out.put("y", saved.getViewY());
            out.put("zoom", saved.getViewZoom());
            out.put("saved", true);
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioUserPreferences(String tenantId, Long userId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("preferences", studioPreferenceService.listUserPreferencesOwned(tenantId, userId));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveStudioUserPreferences(String tenantId, Long userId, Map<String, String> prefs) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            studioPreferenceService.batchSaveUserPreferencesOwned(tenantId, userId, prefs);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("saved", true);
            out.put("count", prefs == null ? 0 : prefs.size());
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioProjectPreferences(String tenantId, Long userId, boolean admin,
                                                            Long projectId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("preferences", studioPreferenceService.listProjectPreferencesOwned(tenantId, userId, admin,
                    projectId));
            return out;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveStudioProjectPreferences(String tenantId, Long userId, boolean admin, Long projectId,
                                                            Map<String, String> prefs) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            studioPreferenceService.batchSaveProjectPreferencesOwned(tenantId, userId, admin, projectId, prefs);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("saved", true);
            out.put("count", prefs == null ? 0 : prefs.size());
            return out;
        });
    }

    @Override
    public Map<String, Object> listStudioReleases(String tenantId, Long userId, boolean admin, Long projectId,
                                                  String kind, Integer limit) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> {
            List<StudioRelease> rows = studioReleaseService.listOwned(tenantId, userId, admin, projectId, kind,
                    limit == null ? 20 : limit);
            List<Map<String, Object>> items = new ArrayList<>(rows.size());
            for (StudioRelease row : rows) {
                items.add(releaseItem(row, false));
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("items", items);
            return out;
        });
    }

    @Override
    public Map<String, Object> getStudioRelease(String tenantId, Long userId, boolean admin, Long releaseId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> releaseItem(studioReleaseService.getOwned(tenantId, userId, admin,
                releaseId), true));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createStudioRelease(String tenantId, Long userId, boolean admin, Long projectId,
                                                   String kind, String releaseLabel, Long pageId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> studioReleaseService.createOwned(tenantId, userId, admin, projectId,
                kind, releaseLabel, pageId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollbackStudioRelease(String tenantId, Long userId, boolean admin, Long releaseId) {
        ensureLoginMatches(uid(userId));
        return inTenant(tenantId, () -> studioReleaseService.rollbackOwned(tenantId, userId, admin, releaseId));
    }

    private static Map<String, Object> releaseItem(StudioRelease release, boolean withSnapshot) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("releaseId", String.valueOf(release.getId()));
        item.put("projectId", String.valueOf(release.getProjectId()));
        item.put("kind", release.getKind());
        item.put("releaseLabel", release.getReleaseLabel());
        item.put("pageCount", release.getPageCount());
        item.put("status", release.getStatus());
        item.put("contentDigest", release.getContentDigest());
        item.put("version", release.getVersion());
        item.put("createdBy", release.getCreatedBy());
        item.put("createTime", studioTime(release.getCreateTime()));
        if (withSnapshot) {
            item.put("snapshot", parseStudioValue(release.getSnapshotJson()));
        }
        return item;
    }

    private static Object parseStudioValue(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return STUDIO_AI_JSON.readValue(json, Object.class);
        } catch (Exception e) {
            return json;
        }
    }

    private static Map<String, Object> draftItem(StudioAiDraft draft) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("draftId", String.valueOf(draft.getId()));
        item.put("projectId", String.valueOf(draft.getProjectId()));
        item.put("pageId", String.valueOf(draft.getPageId()));
        item.put("taskType", draft.getTaskType());
        item.put("uiMode", draft.getUiMode());
        item.put("providerId", draft.getProviderId());
        item.put("prompt", draft.getPrompt());
        item.put("baseRevision", draft.getBaseRevision());
        item.put("status", draft.getStatus());
        item.put("result", parseStudioJson(draft.getResultJson()));
        item.put("preview", parseStudioJson(draft.getPreviewJson()));
        item.put("appliedRevision", draft.getAppliedRevision());
        item.put("rollbackVersionId", draft.getRollbackVersionId() == null
                ? null : String.valueOf(draft.getRollbackVersionId()));
        item.put("appliedVersionId", draft.getAppliedVersionId() == null
                ? null : String.valueOf(draft.getAppliedVersionId()));
        item.put("version", draft.getVersion());
        item.put("createdBy", draft.getCreatedBy());
        item.put("createTime", studioTime(draft.getCreateTime()));
        item.put("updateTime", studioTime(draft.getUpdateTime()));
        return item;
    }

    private static Map<String, Object> parseStudioJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Object parsed = STUDIO_AI_JSON.readValue(json, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    out.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                return out;
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("value", parsed);
            return out;
        } catch (Exception e) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("raw", json);
            return out;
        }
    }

    private static Map<String, Object> variableItem(StudioVariable v) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("variableId", String.valueOf(v.getId()));
        item.put("projectId", v.getProjectId() == null ? null : String.valueOf(v.getProjectId()));
        item.put("pageId", v.getPageId() == null ? null : String.valueOf(v.getPageId()));
        item.put("scope", v.getScope());
        item.put("name", v.getName());
        item.put("value", v.getValue());
        item.put("valueType", v.getValueType());
        item.put("sortNo", v.getSortNo());
        item.put("revision", v.getRevision());
        item.put("updateTime", studioTime(v.getUpdateTime()));
        return item;
    }

    private static Map<String, Object> eventItem(StudioEvent e) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("eventId", String.valueOf(e.getId()));
        item.put("projectId", String.valueOf(e.getProjectId()));
        item.put("pageId", String.valueOf(e.getPageId()));
        item.put("nodeId", e.getNodeId());
        item.put("scope", e.getScope());
        item.put("trigger", e.getTrigger());
        item.put("triggerParam", e.getTriggerParam());
        item.put("actions", e.getActions());
        item.put("sortNo", e.getSortNo());
        item.put("enabled", e.getEnabled());
        item.put("revision", e.getRevision());
        item.put("updateTime", studioTime(e.getUpdateTime()));
        return item;
    }

    private static String mapText(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static Integer mapInt(Map<String, Object> map, String key, String actionCode) {
        Object raw = map.get(key);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            return null;
        }
        try {
            return num(raw instanceof String s ? s.trim() : raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是整数: " + raw);
        }
    }

    private static List<Long> studioIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("ids 不能为空");
        }
        List<Long> out = new ArrayList<>(ids.size());
        for (String id : ids) {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("ids 含空值");
            }
            try {
                out.add(Long.valueOf(id.trim()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("ids 格式不正确：" + id);
            }
        }
        return out;
    }

    private static final java.time.format.DateTimeFormatter STUDIO_TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final com.fasterxml.jackson.databind.ObjectMapper STUDIO_AI_JSON =
            new com.fasterxml.jackson.databind.ObjectMapper();

    private static String studioTime(LocalDateTime time) {
        return time == null ? null : STUDIO_TIME_FMT.format(time);
    }

    private static String studioCut(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max) + "…";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskCheckItem(String tenantId, Long userId, String userName, Long taskId,
                                                String title, Long subTaskId, String checkCycle, String dueDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCheckItemService.addCheckItemFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, title, subTaskId, checkCycle, dueDate));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleTaskCheckItem(String tenantId, Long userId, String userName, Long itemId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCheckItemService.toggleCheckItemFromCapability(tenantId, userId,
                blankToDefault(userName, uid), itemId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskComment(String tenantId, Long userId, String userName, Long taskId,
                                              String content) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskCommentService.addCommentFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, content));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteTask(String tenantId, Long userId, String userName, Long taskId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.deleteTaskFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskMember(String tenantId, Long userId, String userName, Long taskId,
                                             Long memberUserId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.addTaskMemberFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, memberUserId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTask(String tenantId, Long userId, String userName, Long taskId,
                                          String title, String description, Integer status, Integer priority,
                                          Integer progress, String dueDate) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return inTenant(tenantId, () -> oaTaskService.updateTaskFromCapability(tenantId, userId,
                blankToDefault(userName, uid), taskId, title, description, status, priority, progress,
                parseDateTime(dueDate, "dueDate")));
    }

    private CollabTaskActionService collabTaskAction() {
        CollabTaskActionService service = collabTaskActionProvider.getIfAvailable();
        if (service == null) {
            throw new IllegalStateException("协作任务 Action Mesh 服务未装配");
        }
        return service;
    }

    private static LocalDateTime parseDateTime(String value) {
        return parseDateTime(value, "dueDate");
    }

    private static LocalDateTime parseDateTime(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ignore) {
            // 继续尝试日期格式
        }
        try {
            return LocalDate.parse(text).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm");
        }
    }

    private static LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 yyyy-MM-dd");
        }
    }

    private static LocalTime parseTime(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(field + " 格式应为 HH:mm");
        }
    }

    /**
     * OKR confidence 必须是领域枚举码：fe_okr_key_result.confidence 是 varchar(16) 枚举码列，
     * 传入 0-1 数值会污染数据（读侧对未知值兜底 ON_TRACK，脏值会被当成「正常」）。不发明数值→枚举阈值。
     */
    private static String requireConfidenceCode(String confidence) {
        if (confidence == null || confidence.isBlank()) {
            return null;
        }
        String code = confidence.trim();
        if (code.matches("-?\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException("confidence 必须是枚举码（on_track/at_risk/off_track）："
                    + "列是 varchar(16) 枚举码，写数值会污染数据，收到：" + code);
        }
        if (!"on_track".equals(code) && !"at_risk".equals(code) && !"off_track".equals(code)) {
            throw new IllegalArgumentException("confidence 仅支持枚举码 on_track/at_risk/off_track，收到：" + code);
        }
        return code;
    }

    private static List<OkrTaskCreateCmd> toOkrTaskCmds(List<Map<String, Object>> tasks) {
        if (tasks == null) {
            return null;
        }
        List<OkrTaskCreateCmd> cmds = new ArrayList<>();
        for (Map<String, Object> task : tasks) {
            if (task == null) {
                continue;
            }
            OkrTaskCreateCmd cmd = new OkrTaskCreateCmd();
            cmd.setTitle(str(task.get("title")));
            cmd.setDescription(str(task.get("description")));
            cmd.setOwnerId(longNum(task.get("ownerId")));
            cmd.setDeptId(longNum(task.get("deptId")));
            cmd.setPlanStart(parseDateTime(str(task.get("planStart")), "tasks.planStart"));
            cmd.setPlanEnd(parseDateTime(str(task.get("planEnd")), "tasks.planEnd"));
            cmd.setProjectId(longNum(task.get("projectId")));
            cmds.add(cmd);
        }
        return cmds;
    }

    private static boolean addedFromSummary(String summary) {
        if (summary == null) {
            return false;
        }
        String prefix = "成功加入 ";
        int start = summary.indexOf(prefix);
        int end = summary.indexOf(" 人", start + prefix.length());
        if (start < 0 || end < 0) {
            return false;
        }
        try {
            return Integer.parseInt(summary.substring(start + prefix.length(), end).trim()) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    /** 显式绑定并校验能力上下文里的租户：缺失或与当前登录租户不一致一律拒绝并审计。 */
    private static <T> T inTenant(String tenantId, Supplier<T> action) {
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "OaActionGateway");
        return TenantHelper.dynamic(tenant, action);
    }

    /** 内核端口未装配时显式失败：绝不静默跳过或伪成功（与补偿链路口径一致）。 */
    private static <T> T kernel(T port, String name) {
        if (port == null) {
            throw new IllegalStateException("[ACTION_KERNEL_UNAVAILABLE] 内核端口未装配: " + name);
        }
        return port;
    }

    /** 内核返回列表时统一包成 Map，便于网关调用单与摘要口径一致。 */
    private static Map<String, Object> listResult(List<Map<String, Object>> rows) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows == null ? List.of() : rows);
        out.put("total", rows == null ? 0 : rows.size());
        return out;
    }

    private static TaskActionDTO actionDto(String taskId, String uid, String opinion) {
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(taskId);
        dto.setUserId(uid);
        dto.setOpinion(opinion == null ? "" : opinion);
        return dto;
    }

    private static Map<String, Object> result(String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        if (!message.isBlank()) {
            out.put("message", message);
        }
        return out;
    }

    private static String uid(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        return String.valueOf(userId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** D1-03-01 统一入口：委派 Action Gateway 完成 Manifest/Schema/风险/HITL/幂等/审计闸门。 */
    @Override
    public Map<String, Object> invokeAction(String tenantId, Long userId, String actionCode, String version,
                                            Map<String, Object> args, String requestKey, boolean agent,
                                            String confirmCode, Boolean dryRun) {
        if (actionGatewayPort == null) {
            throw new IllegalStateException("Action Gateway 未装配: " + actionCode);
        }
        String uid = uid(userId);
        ensureLoginMatches(uid);
        return actionGatewayPort.invoke(actionCode, version, args, requestKey,
            tenantId == null ? null : tenantId + ":" + uid, agent, confirmCode, dryRun);
    }

    @Override
    public <T> T runAsApplicant(String tenantId, Long applicantUserId, Supplier<T> work) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new ServiceException("[AI_RUN_FORBIDDEN] 缺少租户上下文，无法以申请人身份执行");
        }
        if (applicantUserId == null) {
            throw new ServiceException("[AI_RUN_FORBIDDEN] 缺少申请人身份");
        }
        if (work == null) {
            throw new IllegalArgumentException("runAsApplicant work 不能为空");
        }
        LoginUser applicant = buildApplicantLoginUser(tenantId, applicantUserId);
        return TenantHelper.dynamic(tenantId, () -> LoginHelper.runAs(applicant, work));
    }

    @Override
    public Map<String, Object> invokeActionRunConfirmed(String tenantId, Long applicantUserId, String actionCode,
                                                       String version, Map<String, Object> args, String requestKey,
                                                       boolean agent, String runCode, String stepId, String proposalId,
                                                       String idempotencyKey, Boolean dryRun) {
        if (actionGatewayPort == null) {
            throw new IllegalStateException("Action Gateway 未装配: " + actionCode);
        }
        String uid = uid(applicantUserId);
        return runAsApplicant(tenantId, applicantUserId, () -> {
            ensureLoginMatches(uid);
            return actionGatewayPort.invokeRunConfirmed(actionCode, version, args, requestKey,
                    tenantId == null ? null : tenantId + ":" + uid, agent,
                    runCode, stepId, proposalId, idempotencyKey, dryRun);
        });
    }

    /** 以租户内真实用户记录构建申请人 LoginUser（含菜单/角色权限），不写任何会话/Redis。 */
    private LoginUser buildApplicantLoginUser(String tenantId, Long applicantUserId) {
        if (sysLoginService == null || sysUserMapper == null) {
            throw new IllegalStateException("申请人身份构建组件未装配，无法以申请人身份执行");
        }
        SysUserVo vo = sysUserMapper.selectVoById(applicantUserId);
        if (vo == null) {
            throw new ServiceException("[AI_RUN_FORBIDDEN] 申请人不存在或不属于当前租户: " + applicantUserId);
        }
        LoginUser user = sysLoginService.buildLoginUser(vo);
        if (user.getTenantId() == null || user.getTenantId().isBlank()) {
            user.setTenantId(tenantId);
        }
        return user;
    }

    /** D1-03-01 执行器：仅分派到既有确定性领域服务方法，不直写业务表。 */
    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        String uid = uid(userId);
        ensureLoginMatches(uid);
        Map<String, Object> a = args == null ? Map.of() : args;
        return switch (actionCode) {
            // ==================== 协作任务 ====================
            case "collab.task.create" -> createCollabTask(tenantId, userId, str(a.get("userName")),
                str(a.get("title")), str(a.get("description")), num(a.get("priority")),
                longNum(a.get("ownerId")), str(a.get("dueDate")), longNum(a.get("projectId")));
            case "collab.task.assign" -> assignCollabTask(tenantId, userId, str(a.get("userName")),
                longNum(a.get("taskId")), longNum(a.get("executorId")), str(a.get("executorName")));
            case "collab.task.complete" -> completeCollabTask(tenantId, userId,
                str(a.get("userName")), longNum(a.get("taskId")));
            case "collab.task.checklist.add" -> addTaskCheckItem(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "taskId"), requireText(actionCode, a, "title"),
                requireLong(actionCode, a, "subTaskId"), optText(a, "checkCycle"), optText(a, "dueDate"));
            case "collab.task.checklist.toggle" -> toggleTaskCheckItem(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "itemId"));
            case "collab.task.comment.add" -> addTaskComment(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "taskId"), requireText(actionCode, a, "content"));
            case "collab.task.delete" -> deleteTask(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "id"));
            case "collab.task.member.add" -> addTaskMember(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "taskId"), requireLong(actionCode, a, "userId"));
            case "collab.task.status.update" -> updateTaskStatus(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "id"), requireInt(actionCode, a, "status"),
                optText(a, "reason"));
            case "collab.task.update" -> updateTask(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "id"), optText(a, "title"), optText(a, "description"),
                optInt(actionCode, a, "status"), optInt(actionCode, a, "priority"),
                optInt(actionCode, a, "progress"), optText(a, "dueDate"));

            // ==================== 流程 ====================
            // B-04：显式绑定请求租户并校验与当前登录租户一致（跨租户调用由 TenantIsolationGuard 拒绝）
            case "workflow.instance.start" -> inTenant(tenantId, () -> {
                String title = requireText(actionCode, a, "title");
                String procId = optText(a, "procId");
                String procKey = optText(a, "procKey");
                if (procId == null && procKey == null) {
                    throw new IllegalArgumentException("[" + actionCode + "] procId 与 procKey 至少填写一个");
                }
                return startWorkflow(userId, procId, procKey, title, optText(a, "businessType"),
                    mapOrEmpty(actionCode, a, "variables"));
            });
            case "workflow.instance.withdraw" -> inTenant(tenantId, () -> withdrawProcess(userId,
                requireText(actionCode, a, "instId"), str(a.get("opinion"))));
            case "workflow.task.approve" -> inTenant(tenantId, () -> approveTask(userId,
                requireText(actionCode, a, "taskId"), str(a.get("opinion")),
                mapOrEmpty(actionCode, a, "variables")));
            case "workflow.task.reject" -> inTenant(tenantId, () -> rejectTask(userId,
                requireText(actionCode, a, "taskId"), str(a.get("opinion"))));
            case "workflow.task.transfer" -> inTenant(tenantId, () -> transferTask(userId,
                requireText(actionCode, a, "taskId"), requireText(actionCode, a, "targetUserId")));

            // ==================== 表单 ====================
            case "form.data.save" -> {
                String formId = requireText(actionCode, a, "formId");
                if (!formId.matches("\\d{1,10}")) {
                    throw new IllegalArgumentException("[" + actionCode + "] formId 必须是数字: " + formId);
                }
                Map<String, Object> formData = requireObject(actionCode, a, "formData");
                boolean draft = boolValue(actionCode, a, "draft");
                String bizKey = optText(a, "bizKey");
                var design = inTenant(tenantId, () -> formDesignService.getById(Integer.valueOf(formId)));
                if (design == null) {
                    throw new IllegalArgumentException("[" + actionCode + "] 表单模板不存在或不属于当前租户: " + formId);
                }
                int version = design.getFormVersion() == null || design.getFormVersion() <= 0
                        ? 1 : design.getFormVersion();
                yield saveFormData(tenantId, userId, "fd_" + formId, version, formData, draft, bizKey);
            }
            case "form.design.create" -> createFormDesign(tenantId, userId,
                requireText(actionCode, a, "formName"), optText(a, "groupName"),
                optText(a, "description"), optText(a, "content"));
            case "form.design.update" -> updateFormDesign(tenantId, userId,
                requireLong(actionCode, a, "id"), optText(a, "formName"),
                optText(a, "description"), optText(a, "content"));
            case "form.design.publish" -> publishFormDesign(tenantId, userId,
                requireLong(actionCode, a, "id"));
            case "form.design.delete" -> deleteFormDesign(tenantId, userId,
                requireLong(actionCode, a, "id"));
            // admin 标志无契约入参，保守按非管理员处理（仅表单创建人可追加版本），不私自提权
            case "form.field.version.create" -> createFormFieldVersion(tenantId, userId,
                str(a.get("userName")), false, requireText(actionCode, a, "formId"),
                requireText(actionCode, a, "fieldProp"), optText(a, "versionName"),
                requireText(actionCode, a, "fieldContent"));

            // ==================== 文件 ====================
            case "file.delete" -> deleteFile(tenantId, userId, requireLong(actionCode, a, "id"));
            case "file.folder.create" -> createFileFolder(tenantId, userId, str(a.get("userName")),
                requireText(actionCode, a, "folderName"), optLong(actionCode, a, "parentId"));
            case "file.move" -> moveFile(tenantId, userId, requireLong(actionCode, a, "id"),
                requireLongOrRoot(actionCode, a, "parentId"));
            case "file.rename" -> renameFile(tenantId, userId, requireLong(actionCode, a, "id"),
                requireText(actionCode, a, "fileName"));

            // ==================== 日程 / 会议 / 信息 / IM / 设计 ====================
            case "calendar.event.create" -> createCalendarEvent(tenantId, userId,
                requireText(actionCode, a, "title"), requireText(actionCode, a, "startTime"),
                optText(a, "endTime"), optText(a, "content"), optText(a, "location"),
                boolValue(actionCode, a, "allDay"));
            case "meeting.create" -> createMeeting(tenantId, userId, str(a.get("userName")),
                requireText(actionCode, a, "title"), optText(a, "useDate"), optText(a, "startTime"),
                optText(a, "endTime"), optText(a, "content"),
                blankToDefault(optText(a, "type"), "regular"));
            case "meeting.cancel" -> cancelMeeting(tenantId, userId, str(a.get("userName")),
                requireLong(actionCode, a, "id"));
            case "meeting.participant.reply" -> {
                String reply = requireText(actionCode, a, "reply");
                if (reply.length() > 16) {
                    throw new IllegalArgumentException("[" + actionCode + "] reply 长度不能超过 16");
                }
                yield replyMeeting(tenantId, userId, requireLong(actionCode, a, "id"), reply);
            }
            case "im.message.send" -> sendImMessage(tenantId, userId,
                blankToDefault(str(a.get("userName")), uid),
                requireText(actionCode, a, "toUserId"), requireText(actionCode, a, "content"));
            case "info.article.create" -> createInfoArticle(tenantId, userId,
                blankToDefault(str(a.get("userName")), uid),
                requireText(actionCode, a, "title"), requireText(actionCode, a, "content"));
            case "info.article.update" -> updateInfoArticle(tenantId, userId,
                requireLong(actionCode, a, "id"), optText(a, "title"), optText(a, "content"));
            case "studio.page.create" -> hasAnyNonNull(a, "canvasId", "sortOrder", "content", "background")
                ? createStudioPage(tenantId, userId, optLong(actionCode, a, "projectId"),
                    optText(a, "pageName"), optInt(actionCode, a, "width"), optInt(actionCode, a, "height"),
                    optLong(actionCode, a, "canvasId"), optInt(actionCode, a, "sortOrder"),
                    str(a.get("content")), str(a.get("background")))
                : createStudioPage(tenantId, userId, optLong(actionCode, a, "projectId"),
                    optText(a, "pageName"), optInt(actionCode, a, "width"), optInt(actionCode, a, "height"));
            case "studio.project.create" -> hasAnyNonNull(a,
                "libraryJson", "canvasWidth", "canvasHeight", "status", "coverUrl", "starred")
                ? createStudioProject(tenantId, userId, str(a.get("projectName")), optText(a, "projectType"),
                    optText(a, "description"), str(a.get("libraryJson")),
                    optInt(actionCode, a, "canvasWidth"), optInt(actionCode, a, "canvasHeight"),
                    optText(a, "status"), optText(a, "coverUrl"), optText(a, "starred"))
                : createStudioProject(tenantId, userId, str(a.get("projectName")), optText(a, "projectType"),
                    optText(a, "description"));
            case "studio.project.update" -> hasAnyNonNull(a, "libraryJson", "canvasWidth", "canvasHeight", "status")
                ? updateStudioProject(tenantId, userId, isAdminQuietly(),
                    optLong(actionCode, a, "projectId"), optInt(actionCode, a, "revision"),
                    fieldText(a, "projectName"), fieldText(a, "projectType"),
                    fieldText(a, "description"), fieldText(a, "coverUrl"), str(a.get("libraryJson")),
                    optInt(actionCode, a, "canvasWidth"), optInt(actionCode, a, "canvasHeight"),
                    optText(a, "status"))
                : updateStudioProject(tenantId, userId, isAdminQuietly(),
                    optLong(actionCode, a, "projectId"), optInt(actionCode, a, "revision"),
                    fieldText(a, "projectName"), fieldText(a, "projectType"),
                    fieldText(a, "description"), fieldText(a, "coverUrl"));
            case "studio.page.update" -> updateStudioPage(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "pageId"), requireInt(actionCode, a, "revision"),
                fieldText(a, "pageName"), optInt(actionCode, a, "width"), optInt(actionCode, a, "height"),
                fieldText(a, "background"), fieldText(a, "content"));
            case "studio.page.patch" -> patchStudioPage(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "pageId"), requireInt(actionCode, a, "revision"),
                mapListArg(actionCode, a, "upserts"), stringListArg(actionCode, a, "deletes"),
                mapArg(actionCode, a, "view"));
            case "studio.version.create" -> hasAnyNonNull(a, "snapshot", "nodeCount")
                ? createStudioVersion(tenantId, userId, isAdminQuietly(),
                    optLong(actionCode, a, "projectId"), optLong(actionCode, a, "pageId"),
                    optText(a, "versionLabel"), str(a.get("snapshot")),
                    optInt(actionCode, a, "nodeCount"))
                : createStudioVersion(tenantId, userId, isAdminQuietly(),
                    optLong(actionCode, a, "projectId"), optLong(actionCode, a, "pageId"),
                    optText(a, "versionLabel"));
            case "studio.version.restore" -> restoreStudioVersion(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "versionId"));
            case "studio.canvas.create" -> createStudioCanvas(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), optText(a, "canvasName"),
                optInt(actionCode, a, "width"), optInt(actionCode, a, "height"), optText(a, "background"));
            case "studio.canvas.update" -> updateStudioCanvas(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "canvasId"), requireInt(actionCode, a, "revision"),
                optText(a, "canvasName"), optInt(actionCode, a, "width"), optInt(actionCode, a, "height"),
                // 20261227-chenweihua：背景空串表示清除背景，不能用 optText 折成 null（null 会被持久化层当作未改动）
                fieldText(a, "background"));
            case "studio.canvas.sort" -> sortStudioCanvas(tenantId, userId, isAdminQuietly(),
                mapListArg(actionCode, a, "orders"));
            case "studio.canvas.delete" -> deleteStudioCanvas(tenantId, userId, isAdminQuietly(),
                stringListArg(actionCode, a, "ids"));
            case "studio.component.create" -> createStudioComponent(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireText(actionCode, a, "componentName"),
                requireText(actionCode, a, "mainNodeId"), optText(a, "description"),
                optText(a, "variantValues"), optText(a, "propDefs"));
            case "studio.component.update" -> updateStudioComponent(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "componentId"), optText(a, "componentName"),
                optText(a, "mainNodeId"), optText(a, "description"), optText(a, "variantValues"),
                optText(a, "propDefs"));
            case "studio.component.delete" -> deleteStudioComponent(tenantId, userId, isAdminQuietly(),
                stringListArg(actionCode, a, "ids"));
            case "studio.asset.register" -> registerStudioAsset(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireText(actionCode, a, "assetName"),
                optText(a, "assetType"), optText(a, "mimeType"), requireText(actionCode, a, "fileUrl"),
                optLong(actionCode, a, "fileSize"), optInt(actionCode, a, "width"), optInt(actionCode, a, "height"));
            case "studio.asset.delete" -> deleteStudioAsset(tenantId, userId, isAdminQuietly(),
                stringListArg(actionCode, a, "ids"));
            case "studio.template.create" -> createStudioTemplate(tenantId, userId, isAdminQuietly(),
                requireText(actionCode, a, "name"), requireText(actionCode, a, "scope"),
                optText(a, "description"), optText(a, "cover"), requireText(actionCode, a, "content"));
            case "studio.template.delete" -> deleteStudioTemplate(tenantId, userId, isAdminQuietly(),
                stringListArg(actionCode, a, "ids"));
            case "studio.token.collection.create" -> createStudioTokenCollection(tenantId, userId,
                isAdminQuietly(), requireLong(actionCode, a, "projectId"),
                requireText(actionCode, a, "collectionName"), optText(a, "modes"), optText(a, "tokens"));
            case "studio.token.collection.update" -> updateStudioTokenCollection(tenantId, userId,
                isAdminQuietly(), requireLong(actionCode, a, "collectionId"), optText(a, "collectionName"),
                optText(a, "modes"), optText(a, "tokens"));
            case "studio.token.collection.delete" -> deleteStudioTokenCollection(tenantId, userId,
                isAdminQuietly(), stringListArg(actionCode, a, "ids"));
            case "studio.variable.save" -> saveStudioVariables(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), optLong(actionCode, a, "pageId"),
                mapListArg(actionCode, a, "upserts"), stringListArg(actionCode, a, "deleteIds"));
            case "studio.event.save" -> saveStudioEvents(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireLong(actionCode, a, "pageId"),
                mapListArg(actionCode, a, "upserts"), stringListArg(actionCode, a, "deleteIds"));
            case "studio.ai.draft.apply" -> applyStudioAiDraft(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "draftId"), optInt(actionCode, a, "revision"),
                optText(a, "versionLabel"));
            case "studio.ai.draft.rollback" -> rollbackStudioAiDraft(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "draftId"));
            case "studio.comment.add" -> addStudioComment(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireLong(actionCode, a, "pageId"),
                optLong(actionCode, a, "parentId"), optText(a, "nodeId"), requireText(actionCode, a, "content"),
                optDecimal(actionCode, a, "posX"), optDecimal(actionCode, a, "posY"), optText(a, "resolved"));
            case "studio.comment.update" -> updateStudioComment(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "commentId"), optText(a, "content"), optText(a, "resolved"));
            case "studio.comment.delete" -> deleteStudioComments(tenantId, userId, isAdminQuietly(),
                longListArg(actionCode, a, "ids"));
            case "studio.collab.member.role" -> setStudioCollabMemberRole(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireText(actionCode, a, "targetUserId"),
                requireText(actionCode, a, "role"));
            case "studio.collab.share" -> createStudioShareLink(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), optText(a, "permission"));
            case "studio.view.save" -> saveStudioViewSession(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireLong(actionCode, a, "pageId"),
                optDecimal(actionCode, a, "x"), optDecimal(actionCode, a, "y"),
                optDecimal(actionCode, a, "zoom"));
            case "studio.preference.user.save" -> saveStudioUserPreferences(tenantId, userId,
                mapStringArg(actionCode, a, "preferences"));
            case "studio.preference.project.save" -> saveStudioProjectPreferences(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), mapStringArg(actionCode, a, "preferences"));
            case "studio.release.create" -> createStudioRelease(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "projectId"), requireText(actionCode, a, "kind"),
                optText(a, "releaseLabel"), optLong(actionCode, a, "pageId"));
            case "studio.release.rollback" -> rollbackStudioRelease(tenantId, userId, isAdminQuietly(),
                requireLong(actionCode, a, "releaseId"));

            // ==================== D1-12-03 AI 内核委派动作 ====================
            // 契约见 spec/actions/<action>.json；权限由 Manifest + 内核端口双重校验。
            // 未装配对应内核端口时显式失败（ACTION_KERNEL_UNAVAILABLE），绝不静默跳过或伪成功。
            case "agent.task.create" -> inTenant(tenantId, () -> kernel(agentOsPort, "AgentOsActionPort")
                .createTask(optText(a, "taskType"), optText(a, "intent"),
                    requireText(actionCode, a, "goal"), mapOrEmpty(actionCode, a, "inputs"),
                    optInt(actionCode, a, "maxSteps"), mapOrEmpty(actionCode, a, "budgets")));
            case "assistant.chat.delegate" -> inTenant(tenantId, () -> kernel(agentOsPort, "AgentOsActionPort")
                .createTask(blankToDefault(optText(a, "taskType"), "assistant"), optText(a, "intent"),
                    requireText(actionCode, a, "goal"), mapOrEmpty(actionCode, a, "inputs"),
                    optInt(actionCode, a, "maxSteps"), mapOrEmpty(actionCode, a, "budgets")));
            case "automation.run" -> inTenant(tenantId, () -> kernel(agentOsPort, "AgentOsActionPort")
                .createTask(blankToDefault(optText(a, "taskType"), "automation"), optText(a, "intent"),
                    requireText(actionCode, a, "goal"), mapOrEmpty(actionCode, a, "inputs"),
                    optInt(actionCode, a, "maxSteps"), mapOrEmpty(actionCode, a, "budgets")));
            case "workflow.ai.step" -> inTenant(tenantId, () -> kernel(agentOsPort, "AgentOsActionPort")
                .createTask(blankToDefault(optText(a, "taskType"), "workflow"), optText(a, "intent"),
                    requireText(actionCode, a, "goal"), mapOrEmpty(actionCode, a, "inputs"),
                    optInt(actionCode, a, "maxSteps"), mapOrEmpty(actionCode, a, "budgets")));
            case "workai.entry" -> {
                List<Map<String, Object>> rows = inTenant(tenantId,
                    () -> kernel(agentOsPort, "AgentOsActionPort").listTasks(optText(a, "status")));
                yield listResult(rows);
            }
            case "capability.roster" -> {
                List<Map<String, Object>> rows = inTenant(tenantId,
                    () -> kernel(digitalEmployeePort, "DigitalEmployeeActionPort").catalog());
                yield listResult(rows);
            }
            case "knowledge.search" -> inTenant(tenantId, () -> kernel(knowledgePort, "KnowledgeActionPort")
                .search(requireText(actionCode, a, "query"), optInt(actionCode, a, "limit")));
            case "model.route" -> inTenant(tenantId, () -> kernel(modelGatewayPort, "ModelGatewayActionPort")
                .route(requireText(actionCode, a, "capability"), boolValue(actionCode, a, "sensitiveData"),
                    optText(a, "requiredRegion")));
            case "open.api.call" -> inTenant(tenantId, () -> kernel(eventBackbonePort, "EventBackboneActionPort")
                .consumeOnce(requireText(actionCode, a, "consumer"), requireText(actionCode, a, "eventId")));
            case "ops.diagnose" -> inTenant(tenantId,
                () -> kernel(opsGovernancePort, "OpsGovernanceActionPort").diagnose());
            case "personal.memory.context" -> inTenant(tenantId,
                () -> kernel(memoryFabricPort, "MemoryFabricActionPort")
                    .contextGraph(optText(a, "subjectId"), optText(a, "query"),
                        optInt(actionCode, a, "budgetTokens")));
            case "prompt.resolve" -> inTenant(tenantId, () -> kernel(promptSkillPort, "PromptSkillActionPort")
                .resolve(requireText(actionCode, a, "code"), optText(a, "bucketKey")));
            case "skill.resolve" -> inTenant(tenantId, () -> kernel(promptSkillPort, "PromptSkillActionPort")
                .resolve(requireText(actionCode, a, "code"), optText(a, "bucketKey")));
            case "eval.case.run" -> inTenant(tenantId, () -> kernel(evalOpsPort, "EvalOpsActionPort")
                .runSuite(requireText(actionCode, a, "code"), optText(a, "candidateVersion"),
                    optText(a, "traceRef")));

            // ==================== 只读 Action：由领域查询服务直供，不进执行器 ====================
            // 20261226-chenweihua：calendar.event.list / file.detail / file.list 已由
            // FileCalendarReadActionExtension 经领域查询服务接入网关（供六个业务模块 AI 原生入口调用），
            // 其余只读动作维持直供并显式拒绝。
            // 20261228：组织域 / 平台域只读（org.dept.query / org.dept.list / org.tree.query /
            // org.position.query / org.post.list / org.role.query / org.user.query / org.user.detail /
            // org.user.search / org.user.role.query / platform.tenant.query / platform.quota.get）
            // 已由 OrgPlatformActionExtension 委派 OrgPlatformReadActionService 接入网关，不再在此拒绝。
            // 20261230：流程域只读（workflow.todo.list / done.list / initiated.list / inst.detail）
            // 已由 WorkflowReadActionExtension 复用 CapabilityRegistry 既有 handler 接入网关，不再在此拒绝。
            case "form.design.detail", "form.design.list", "form.design.version.list",
                 "form.field.version.list", "form.instance.list",
                 "info.article.detail", "info.article.list",
                 "meeting.detail", "meeting.list", "meeting.participant.list",
                 "org.form.template.list",
                 "studio.asset.list", "studio.component.list", "studio.page.detail",
                 "studio.page.list", "studio.project.detail", "studio.project.list",
                 "studio.version.list",
                 "collab.task.checklist.list", "collab.task.comment.list",
                 "collab.task.detail", "collab.task.list", "collab.task.member.list" ->
                throw new IllegalStateException("[ACTION_READ_DIRECT] 只读 Action 由领域查询服务直供: " + actionCode);
            default -> dispatchExtension(actionCode, a, tenantId, userId);
        };
    }

    /** 标准分派未命中时委派给领域扩展 Bean；无扩展认领则维持 ACTION_EXECUTOR_NOT_WIRED 显式失败。 */
    private Map<String, Object> dispatchExtension(String actionCode, Map<String, Object> args,
                                                  String tenantId, Long userId) {
        if (actionExtensions != null) {
            for (ActionExecutorExtension extension : actionExtensions) {
                if (extension.supports(actionCode)) {
                    return extension.execute(actionCode, args, tenantId, userId);
                }
            }
        }
        throw new IllegalStateException("[ACTION_EXECUTOR_NOT_WIRED] 该 Action 尚未接入本执行器: " + actionCode);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> compensate(String compensationCode, Map<String, Object> args,
                                          String tenantId, Long userId) {
        // 补偿必须真实执行：未接入的补偿动作一律显式失败，绝不回「假成功」。
        String uid = uid(userId);
        ensureLoginMatches(uid);
        Map<String, Object> a = args == null ? Map.of() : args;
        Long taskId = longNum(a.get("taskId"));
        String reason = "补偿执行 " + compensationCode + "（调用单 " + a.get("invocationId") + "）";
        return switch (compensationCode) {
            case "collab.task.unfinish" -> {
                if (taskId == null) {
                    throw new IllegalArgumentException("[collab.task.unfinish] 缺少 taskId");
                }
                // 已完成(6) → 进行中(3)：领域状态机允许「重开」，取消/作废仍为终态
                yield inTenant(tenantId, () -> collabTaskAction().updateStatus(tenantId, userId, uid,
                    taskId, OaTaskStatus.IN_PROGRESS, reason));
            }
            case "collab.task.delete" -> {
                if (taskId == null) {
                    throw new IllegalArgumentException("[collab.task.delete] 缺少 taskId");
                }
                yield inTenant(tenantId, () -> oaTaskService.deleteTaskFromCapability(tenantId, userId, uid, taskId));
            }
            default -> throw new IllegalStateException(
                "[ACTION_COMPENSATION_NOT_IMPLEMENTED] 补偿动作尚未接入执行器: " + compensationCode);
        };
    }

    private static String requireText(String actionCode, Map<String, Object> a, String key) {
        String value = str(a.get(key));
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return value.trim();
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    private static String fieldText(Map<String, Object> a, String key) {
        if (!a.containsKey(key) || a.get(key) == null) {
            return null;
        }
        return String.valueOf(a.get(key)).trim();
    }

    /** 20261227-chenweihua：判断扩展契约可选字段是否有任一显式传入（用于分流旧/新执行入口）。 */
    private static boolean hasAnyNonNull(Map<String, Object> a, String... keys) {
        for (String key : keys) {
            if (a.get(key) != null) {
                return true;
            }
        }
        return false;
    }

    private static List<Map<String, Object>> mapListArg(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是数组");
        }
        List<Map<String, Object>> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 的元素必须是对象");
            }
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            out.add(copy);
        }
        return out;
    }

    private static List<Long> longListArg(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new IllegalArgumentException("参数 " + key + " 必须是非空数组");
        }
        List<Long> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item instanceof Number n) {
                out.add(n.longValue());
            } else {
                try {
                    out.add(Long.valueOf(String.valueOf(item)));
                } catch (Exception e) {
                    throw new IllegalArgumentException("参数 " + key + " 包含非法数字");
                }
            }
        }
        return out;
    }

    private static Map<String, String> mapStringArg(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null) {
            return Map.of();
        }
        if (!(raw instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("参数 " + key + " 必须是对象");
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String k = String.valueOf(entry.getKey()).trim();
            if (k.isEmpty()) {
                throw new IllegalArgumentException("参数 " + key + " 的键不能为空");
            }
            Object value = entry.getValue();
            if (value == null) {
                out.put(k, null);
            } else if (value instanceof String s) {
                out.put(k, s);
            } else {
                out.put(k, String.valueOf(value));
            }
        }
        return out;
    }

    private static BigDecimal optDecimal(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null || String.valueOf(raw).isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("参数 " + key + " 必须是数字");
        }
    }

    private static List<String> stringListArg(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof List<?> list)) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是数组");
        }
        List<String> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item == null || String.valueOf(item).isBlank()) {
                throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 的元素不能为空");
            }
            out.add(String.valueOf(item).trim());
        }
        return out;
    }

    private static Map<String, Object> mapArg(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null) {
            return null;
        }
        if (!(raw instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是对象");
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            copy.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return copy;
    }

    private static String optText(Map<String, Object> a, String key) {
        String value = str(a.get(key));
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static Long requireLong(String actionCode, Map<String, Object> a, String key) {
        if (a.get(key) == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        Long value = optLong(actionCode, a, key);
        if (value == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return value;
    }

    /** 契约要求键存在但允许空字符串表示根目录（如 file.move.parentId）。 */
    private static Long requireLongOrRoot(String actionCode, Map<String, Object> a, String key) {
        if (!a.containsKey(key) || a.get(key) == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return optLong(actionCode, a, key);
    }

    private static Long optLong(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            return null;
        }
        try {
            return longNum(raw instanceof String s ? s.trim() : raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是数字: " + raw);
        }
    }

    private static Integer requireInt(String actionCode, Map<String, Object> a, String key) {
        if (a.get(key) == null || (a.get(key) instanceof String s && s.isBlank())) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return optInt(actionCode, a, key);
    }

    private static Integer optInt(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null || (raw instanceof String s && s.isBlank())) {
            return null;
        }
        try {
            return num(raw instanceof String s ? s.trim() : raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是整数: " + raw);
        }
    }

    private static boolean boolValue(String actionCode, Map<String, Object> a, String name) {
        Object raw = a.get(name);
        if (raw == null) {
            return false;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof String s) {
            String text = s.trim();
            if (text.isEmpty() || "false".equalsIgnoreCase(text)) {
                return false;
            }
            if ("true".equalsIgnoreCase(text)) {
                return true;
            }
        }
        throw new IllegalArgumentException("[" + actionCode + "] 参数 " + name + " 必须是布尔值: " + raw);
    }

    private static Map<String, Object> requireObject(String actionCode, Map<String, Object> a, String key) {
        if (a.get(key) == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return toMap(actionCode, key, a.get(key));
    }

    private static Map<String, Object> mapOrEmpty(String actionCode, Map<String, Object> a, String key) {
        Object raw = a.get(key);
        if (raw == null) {
            return new LinkedHashMap<>();
        }
        return toMap(actionCode, key, raw);
    }

    private static Map<String, Object> toMap(String actionCode, String key, Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("[" + actionCode + "] 参数 " + key + " 必须是对象");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            out.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Integer num(Object o) {
        if (o == null) return null;
        return o instanceof Number n ? n.intValue() : Integer.valueOf(String.valueOf(o));
    }

    private static Long longNum(Object o) {
        if (o == null) return null;
        return o instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(o));
    }

    /**
     * 防止管理员代替他人执行写动作：HTTP 会话存在时，登录身份必须与待执行身份一致。
     *
     * <p>口径说明（此前是缺陷）：本项目各登录策略落库的都是
     * {@code StpUtil.login(loginUser.getLoginId())}，而 {@code getLoginId()} 返回
     * {@code userType + ":" + userId}（形如 {@code sys_user:1}），业务侧传的却是<b>裸 userId</b>。
     * 直接拿 loginId 与裸 userId 比较会永远不相等，导致所有经 Action 网关的 OA 写动作被误判为
     * 「代他人执行」而全部失败。这里按「裸 userId」口径比较：先取 loginId 的数字后缀，
     * 再回退到 {@link LoginHelper#getUserIdStr()}（从 token extra 解析）。身份不同仍然拒绝。
     */
    private static void ensureLoginMatches(String uid) {
        try {
            Object loginId = StpUtil.getLoginIdDefaultNull();
            if (loginId == null) {
                return; // 无 Web 会话（定时任务等）时由各领域服务按传入身份兜底校验
            }
            String raw = String.valueOf(loginId);
            if (uid.equals(raw) || uid.equals(numericSuffix(raw)) || uid.equals(currentUserIdStr())) {
                return;
            }
            throw new IllegalStateException("OA 写操作必须以申请人本人身份确认执行");
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception ignore) {
            // 无 Web 会话（定时任务等）时由各领域服务按传入身份兜底校验
        }
    }

    /** loginId 形如 {@code sys_user:1} 时取冒号后的裸 userId；无冒号则原样返回。 */
    private static String numericSuffix(String loginId) {
        int idx = loginId.lastIndexOf(':');
        return idx >= 0 ? loginId.substring(idx + 1) : loginId;
    }

    /** 从 token extra 解析当前登录用户的裸 userId；解析不到返回 null，绝不抛异常干扰判定。 */
    private static String currentUserIdStr() {
        try {
            return LoginHelper.getUserIdStr();
        } catch (Exception e) {
            return null;
        }
    }
}
