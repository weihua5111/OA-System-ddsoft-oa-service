package org.flowengine.workflow.application.workflow.service;
import org.flowengine.workflow.domain.model.definition.StepSetting;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.task.api.Task;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 提交后流程处理器
 *
 * <p>对齐旧oa-jees…的 {@code SubmitProcessComponent.submitProcess} 在调用
 * {@code taskService.complete} <strong>之后</strong>的所有动作，包括：
 * <ol>
 *   <li>{@link #initNextStepSignUser} —— 写下一步骤的 step_sign_user，让"待我审批"接口能查到新待办</li>
 *   <li>{@link #markInstStatusIfEnded} —— 检测 Flowable 历史实例是否结束，是则更新 inst_info.status=3</li>
 *   <li>{@link #triggerStepCc} —— 写 inst_cc 抄送记录（提交时最终选择的抄送人优先，未传则用步骤预设）</li>
 *   <li>{@link #recordOperateLogToProcessTable} —— 写 fe_wf_operate_log 操作日志，供前端日志面板展示</li>
 *   <li>{@link #triggerStepAppendFun} —— 触发步骤附加操作（自动抄送/抄送/触发其它流程等）</li>
 * </ol>
 *
 * <h3>健壮性策略</h3>
 * <ul>
 *   <li>：引擎与业务共享同一 Spring 事务。关键步骤（初始化下一步待办）失败必须上抛，
 *       让整体（含引擎推进）一起回滚；辅助步骤（抄送/日志/通知）try-catch 尽力而为。</li>
 *   <li>无下一步骤 → 直接判定为流程结束，更新 status=3。</li>
 *   <li>重复调用（已存在 step_sign_user）→ 幂等跳过。</li>
 * </ul>
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubmitPostProcessService {

    // ==================== 状态码常量（与 InstInfoPO.status 语义一致） ====================
    /** fe_wf_inst_info.status: 1-申请 */
    public static final int INST_STATUS_APPLY = 1;
    /** fe_wf_inst_info.status: 2-执行中 */
    public static final int INST_STATUS_RUNNING = 2;
    /** fe_wf_inst_info.status: 3-已办结 */
    public static final int INST_STATUS_ENDED = 3;

    // ==================== step_sign_user 字段常量 ====================
    private static final int SIGN_USER_TYPE_SPONSOR = 1;
    private static final int SIGN_USER_TYPE_PARTICIPANT = 2;
    private static final int DEAL_STATUS_PENDING = 0;
    private static final int SHOW_STATUS_VISIBLE = 1;

    // ==================== 操作日志 类型常量 ====================
    private static final String LOG_TYPE_SUBMIT = "submit";
    private static final String APPROVAL_RESULT_PASS = "1";
    private static final String APPROVAL_RESULT_REJECT = "2";

    // ==================== 附加操作 事件常量（对齐旧流程 ProcStepFunEvent） ====================
    /** 通知 */
    private static final String EVENT_SEND_MSG = "sendMsg";
    /** 抄送 */
    private static final String EVENT_COPY_TO = "copyTo";
    /** 启动子流程 */
    private static final String EVENT_START_FLOW = "startFlow";
    /** 执行SQL */
    private static final String EVENT_EXECUTE_SQL = "executeSql";
    /** 执行接口 */
    private static final String EVENT_EXECUTE_INTERFACE = "executeInterface";
    /** 执行事件 */
    private static final String EVENT_EXECUTE_EVENT = "executeEVent";
    /** 数据存储-单元格 */
    private static final String EVENT_DATA_STORAGE_CELL = "dataStorage_cell";
    /** 数据存储-列 */
    private static final String EVENT_DATA_STORAGE_COLUMN = "dataStorage_column";
    /** 数据存储-页 */
    private static final String EVENT_DATA_STORAGE_SHEET = "dataStorage_sheet";

    // ==================== 附加操作 触发类型（对齐旧流程 ProcStepAppendFun） ====================
    /** 流程到达时 */
    public static final String APPEND_FUN_STEP_ARRIVE = "stepArrive";
    /** 流程离开时 */
    public static final String APPEND_FUN_STEP_OUT = "stepOut";
    /** 流程首次提交意见时 */
    public static final String APPEND_FUN_FIRST_SUBMIT_OPINION = "stepFirstSubmitOpinion";
    /** 流程阅读时 */
    public static final String APPEND_FUN_STEP_READ = "stepRead";
    /** 流程超时时（当前未在提交链路触发） */
    public static final String APPEND_FUN_STEP_TIMEOUT = "stepTimeOut";
    /** 按钮被点击时 */
    public static final String APPEND_FUN_ASSIGN_BUTTON = "assignButton";

    // ==================== 注入业务对象常量 ====================
    /** 直接 userList 用户 */
    private static final String TARGET_USER = "user";
    /** 指定步骤的办理人 */
    private static final String TARGET_LOGIC_USER = "logicUser";
    /** 指定用户列表 */
    private static final String TARGET_ASSIGN_USER = "assignUser";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // ==================== 依赖注入 ====================

    private final FlowableEngineService flowableEngineService;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final org.flowengine.workflow.domain.repository.StepSettingRepository stepSettingLegacyRepository;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final InstCcApplicationService instCcApplicationService;
    private final UserResolveAppService userResolveAppService;
    /** PR #3 硬阻塞：legacy 表 step 配置 + 审批人解析 */
    private final org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver stepApproverResolver;
    // 预选人员统一解析（配置值→ctx），与候选预览/resolveApprovers 同口径
    private final org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService stepUserConfigResolveService;
    /**
     * 消息发送应用服务 —— 对齐旧流程 SendMsgUtil.sendMsg（通过 MsgSender 抽象，
     * 默认实现是日志，部署时可替换为真实推送通道）。
     */
    private final SendMsgApplicationService sendMsgApplicationService;
    /**
     * 系统用户查询 —— 用于把 loginName 解析为 userId、nickName、departmentName。
     * 替代之前 Class.forName + SpringUtil.getBean + 反射的脆弱实现。
     */
    private final SysUserMapper sysUserMapper;
    // 流程通知服务（本文件已在步骤 2.5 调用 sendNextStepTodoBatch）
    private final NotificationApplicationService notificationApplicationService;
    // 结束事件抄送服务（流程 status=3 时触发）
    private final EventCcApplicationService eventCcApplicationService;
    // 结束时冻结运行时快照（产品第 7 条）
    private final ProcessInstanceSnapshotService processInstanceSnapshotService;
    // D3 会签（协同工作）运行时门槛 —— 进入步骤通知名单过滤
    private final CollaborationGateService collaborationGateService;
    // SQL / 接口类附加操作执行器（外部调用不放在提交事务内）
    private final AppendFunExecutorService appendFunExecutorService;
    // 启动业务类附加操作（三种副本模式）
    private final AppendFunStartFlowService appendFunStartFlowService;

    /**
     * 自身代理。
     *
     * <p>：引擎与业务共享同一 Spring 事务后，{@link #markInstStatusIfEnded}、
     * {@link #initNextStepSignUser}、{@link #recordOperateLogToProcessTable} 三个方法已由
     * REQUIRES_NEW 改为 REQUIRED —— 必须加入外层 {@code completeTask} 事务，与引擎推进原子提交/回滚：
     * 独立新事务既读不到引擎尚未提交的推进结果（initNextStepSignUser 会查空导致待办丢失），
     * 也会在外层回滚时留下「状态已办结 / 待办已写 / 日志已记」的脏数据。
     *
     * <p>仍统一走代理调用，让注解声明的事务边界显式生效，避免内部 this 调用绕过代理产生语义歧义。
     *
     * <p>{@code @Lazy} 用于打破「注入自身」构成的循环依赖。
     */
    @Autowired
    @Lazy
    private SubmitPostProcessService self;

    // ====================================================================================
    // 1. 主入口：提交后处理
    // ====================================================================================

    /**
     * 主入口：在 Flowable 引擎完成 taskService.complete 之后调用。
     *
     * @param taskId         刚完成的 Flowable Task ID
     * @param userId         操作人（登录账号）
     * @param opinion        审批意见（可能为 null）
     * @param approvalResult 审批结果: pass / reject / null
     * @param variables      流程变量（含 participants、sponsor 等可选参数）
     * @return 处理结果摘要
     */
    public SubmitPostResult processAfterSubmit(String taskId,
                                                String userId,
                                                String opinion,
                                                Object approvalResult,
                                                Map<String, Object> variables) {
        if (taskId == null || taskId.isBlank()) {
            log.warn("[提交后处理] 跳过：taskId 为空");
            return SubmitPostResult.empty();
        }

        // 归一化 approvalResult 为字符串
        String approvalResultStr = normalizeApprovalResult(approvalResult);

        Task completedTask;
        try {
            completedTask = flowableEngineService.getTaskById(taskId);
        } catch (Exception e) {
            log.warn("[提交后处理] 获取任务失败（任务已被引擎清理，可能正常结束）: taskId={}, err={}",
                    taskId, e.getMessage());
            completedTask = null;
        }

        // ============================================================
        // FIX：之前用 completedTask.getProcessInstanceId()（Flowable PROC_INST_ID）
        //   查 fe_wf_inst_info / step_sign_user / inst_step，导致全部查不到（这些表的 inst_id 是 businessKey），
        //   进而 sponsorUsers/participantUsers 都为空 → nextStep 的 step_sign_user 写不进去，
        //   流程实例 inst_info.current_step_id 不更新，整个流程后续找不到当前待办人。
        //
        // 正确做法：从 fe_wf_step_sign_user 用 taskId 反查，拿到业务 inst_id（businessKey）。
        //   fe_wf_step_sign_user.inst_id 是完整的 businessKey（如 7d44024b387f4f81b9dffdffba193c6a），
        //   该步骤被提交时一定存在一条 step_sign_user 记录（始化阶段写入）。
        // ============================================================
        String instId = null;
        if (taskId != null && !taskId.isBlank()) {
            try {
                org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO signUser =
                        stepSignUserMapper.selectByTaskId(taskId);
                if (signUser != null && signUser.getInstid() != null && !signUser.getInstid().isBlank()) {
                    instId = signUser.getInstid();
                }
            } catch (Exception e) {
                log.warn("[提交后处理] 通过 taskId 反查 inst_id 失败: taskId={}, err={}", taskId, e.getMessage());
            }
        }
        // 兜底 1：用 completedTask 的 ProcessInstanceId（但这通常是 PROC_INST_ID，会导致后续查不到，
        //          只能在排查问题时短暂使用，业务主流程上不应该走到这里）
        if (instId == null || instId.isBlank()) {
            instId = completedTask != null ? completedTask.getProcessInstanceId() : null;
            log.warn("[提交后处理] 通过 step_sign_user 反查 inst_id 失败，回退使用 PROC_INST_ID={}（可能后续查不到业务表）",
                    instId);
        }
        // 兜底 2：必须拿到业务 inst_id，否则后处理无法写待办（开发时间：2026-09-11）
        if (instId == null || instId.isBlank()) {
            log.error("[提交后处理] 无法解析 inst_id，taskId={}，无法继续提交后处理", taskId);
            throw WorkflowBusinessException.internal("提交后处理失败：无法解析流程实例ID，taskId=" + taskId);
        }

        String fromStepId = completedTask != null ? completedTask.getTaskDefinitionKey() : null;
        String fromStepName = completedTask != null ? completedTask.getName() : null;

        log.info("[提交后处理] 开始: taskId={}, instId={}, fromStep={}, userId={}, result={}",
                taskId, instId, fromStepId, userId, approvalResultStr);

        if (instId == null || instId.isBlank()) {
            log.warn("[提交后处理] 跳过：无法解析 instId，taskId={}", taskId);
            return SubmitPostResult.empty();
        }

        // ===== 步骤 0：检查流程是否已经结束 =====
        boolean instEnded = isProcessEnded(instId);
        if (instEnded) {
            log.info("[提交后处理] 流程已结束，更新 inst_info.status=3: instId={}", instId);
            // 走自身代理调用：该方法为 REQUIRED，加入外层事务，与引擎结束原子提交/回滚
            self.markInstStatusIfEnded(instId);
            // 流程结束时也要写日志
            try {
                self.recordOperateLogToProcessTable(instId, fromStepId, fromStepName, userId, opinion, approvalResultStr,
                        InitNextStepResult.empty(), SubmitPostResult.builder()
                                .instId(instId).processEnded(true).sponsorCount(0).participantCount(0).ccCount(0).build());
            } catch (Exception e) {
                log.warn("[提交后处理] 写 fe_wf_operate_log 失败: instId={}, err={}", instId, e.getMessage());
            }
            return SubmitPostResult.builder()
                    .instId(instId)
                    .processEnded(true)
                    .nextStepId(null)
                    .nextStepName(null)
                    .sponsorCount(0)
                    .participantCount(0)
                    .ccCount(0)
                    .build();
        }

        // ===== 步骤 1：写下一步骤 step_sign_user（关键路径，失败必须向上抛出）=====
        // 开发时间：2026-09-11 作者：chenweihua — 修复「引擎已推进、待办未写入」静默失败
        InitNextStepResult initResult;
        try {
            initResult = self.initNextStepSignUser(instId, userId, variables);
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.error("[提交后处理] 初始化下一步骤失败: instId={}, err={}", instId, e.getMessage(), e);
                throw WorkflowBusinessException.internal("提交后处理失败：初始化下一步待办异常 — " + e.getMessage());
            }
        }

        // ===== 步骤 1.2：无下一步 → 判定流程结束（P0-2 兜底）=====
        // complete 之后已无活动 UserTask，说明流程走到了结束事件
        //（本系统全为用户任务节点且异步执行器关闭）。步骤 0 的历史查询若因异常漏判，
        // 这里以「无下一步」作权威兜底标办结，避免实例永久卡在 status=2。
        if (initResult == null || initResult.getNextStepId() == null) {
            log.info("[提交后处理] 无下一步，判定流程结束: instId={}", instId);
            self.markInstStatusIfEnded(instId);
            // 流程结束时也要写日志（与步骤 0 的结束分支一致）
            try {
                self.recordOperateLogToProcessTable(instId, fromStepId, fromStepName, userId, opinion, approvalResultStr,
                        InitNextStepResult.empty(), SubmitPostResult.builder()
                                .instId(instId).processEnded(true).sponsorCount(0).participantCount(0).ccCount(0).build());
            } catch (Exception e) {
                log.warn("[提交后处理] 写 fe_wf_operate_log 失败: instId={}, err={}", instId, e.getMessage());
            }
            return SubmitPostResult.builder()
                    .instId(instId)
                    .processEnded(true)
                    .nextStepId(null)
                    .nextStepName(null)
                    .sponsorCount(0)
                    .participantCount(0)
                    .ccCount(0)
                    .build();
        }

        // ===== 步骤 1.5：写操作日志（审计）—— 在获取 initResult 之后调用，确保 extraData 包含下一步骤信息 =====
        try {
            self.recordOperateLogToProcessTable(instId, fromStepId, fromStepName, userId, opinion, approvalResultStr,
                    initResult, SubmitPostResult.builder()
                            .instId(instId).processEnded(false)
                            .nextStepId(initResult.getNextStepId()).nextStepName(initResult.getNextStepName())
                            .sponsorCount(initResult.getSponsorUsers() != null ? initResult.getSponsorUsers().size() : 0)
                            .participantCount(initResult.getParticipantUsers() != null ? initResult.getParticipantUsers().size() : 0)
                            .ccCount(0).build());
        } catch (Exception e) {
            log.warn("[提交后处理] 写 fe_wf_operate_log 失败（不影响主流程）: instId={}, err={}", instId, e.getMessage());
        }

        // ===== 步骤 2：给下一节点的新待办人发通知 =====
        if (initResult != null && initResult.getNextStepId() != null) {
            try {
                java.util.Set<String> nextAssignees = new java.util.LinkedHashSet<>();
                if (initResult.getSponsorUsers() != null) nextAssignees.addAll(initResult.getSponsorUsers());
                if (initResult.getParticipantUsers() != null) nextAssignees.addAll(initResult.getParticipantUsers());
                if (userId != null) {
                    nextAssignees.remove(userId);
                }
                // D3 会签通知规则 —— 顺序/逆序审批 + 按顺序通知时，
                // 进入步骤只通知顺序上的第一位经办人，后续每记录一次会签意见再通知下一位。
                List<String> notifyUsers = collaborationGateService.filterEntryNotifyUsers(
                        instId, initResult.getNextStepId(), new ArrayList<>(nextAssignees));
                if (!notifyUsers.isEmpty()) {
                    org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO instPoForNotice =
                            instInfoMapper.selectByInstId(instId);
                    String processNameForNotice = (instPoForNotice != null && instPoForNotice.getProcessName() != null && !instPoForNotice.getProcessName().isBlank())
                            ? instPoForNotice.getProcessName()
                            : (instPoForNotice != null && instPoForNotice.getName() != null ? instPoForNotice.getName() : "流程");
                    notificationApplicationService.sendNextStepTodoBatch(
                            instId, processNameForNotice, initResult.getNextStepName(), notifyUsers);
                }
            } catch (Exception e) {
                log.warn("[提交后处理] 发下一节点待办通知失败: instId={}, err={}", instId, e.getMessage());
            }
        }

        // ===== 步骤 3：流程附带抄送 =====
        int ccCount = 0;
        try {
            // 传入 variables，让抄送优先采纳提交弹框最终选择的 ccUserIds（需求 1.3）
            ccCount = triggerStepCc(instId, initResult.nextStepId, initResult.nextStepName,
                    initResult.nextTaskId, userId, opinion, variables);
        } catch (Exception e) {
            log.warn("[提交后处理] 触发抄送失败（不影响主流程）: instId={}, err={}", instId, e.getMessage());
        }

        // ===== 步骤 4：步骤附加操作（procStepAppendFun）=====
        // SQL / 接口属于外部调用，提交事务未结束前执行会拉长事务，
        // 且失败不应回滚已经完成的审批；统一放到事务提交后执行。
        final String nextStepId = initResult.nextStepId;
        final String nextStepName = initResult.nextStepName;
        final String appendInstId = instId;
        final String appendFromStepId = fromStepId;
        final String appendFromStepName = fromStepName;
        final String appendUserId = userId;
        runAfterCommit(() -> {
            try {
                triggerStepAppendFun(appendInstId, appendFromStepId, appendFromStepName,
                        nextStepId, nextStepName, appendUserId);
            } catch (Exception e) {
                log.warn("[提交后处理] 触发步骤附加操作失败（不影响主流程）: instId={}, err={}",
                        appendInstId, e.getMessage());
            }
        });

        log.info("[提交后处理] 完成: instId={}, nextStep={}, sponsor={}, participant={}, cc={}, ended=false",
                instId, initResult.nextStepId, initResult.sponsorUsers.size(),
                initResult.participantUsers.size(), ccCount);

        return SubmitPostResult.builder()
                .instId(instId)
                .processEnded(false)
                .nextStepId(initResult.nextStepId)
                .nextStepName(initResult.nextStepName)
                .sponsorCount(initResult.sponsorUsers.size())
                .participantCount(initResult.participantUsers.size())
                .ccCount(ccCount)
                .build();
    }

    // ====================================================================================
    // 2. 判断流程是否已结束
    // ====================================================================================

    /**
     * 通过 Flowable 历史实例查询判断流程是否已结束。
     * <p>如果历史实例的 endTime 不为空 → 流程已结束。
     * <p>：instId 是 businessKey（不是引擎数字 procInstId），必须先经
     * findProcInstIdByBusinessKey 换算再查历史。此前直接拿 businessKey 当 processInstanceId
     * 查询恒为 null → 流程永远判不了结束、inst_info.status 永远停在 2。
     */
    public boolean isProcessEnded(String instId) {
        if (instId == null || instId.isBlank()) {
            return false;
        }
        try {
            // businessKey → 引擎 procInstId（运行中查 runtime，已结束查 history，均可命中）
            String procInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
            if (procInstId == null || procInstId.isBlank()) {
                return false;
            }
            HistoricProcessInstance hist = flowableEngineService.getHistoricProcessInstance(procInstId);
            return hist != null && hist.getEndTime() != null;
        } catch (Exception e) {
            log.debug("[提交后处理] 流程结束状态查询异常: instId={}, err={}", instId, e.getMessage());
            return false;
        }
    }

    /**
     * 把已结束的流程的 inst_info.status 改成 3（已办结）。
     */
    // REQUIRES_NEW → REQUIRED。办结状态必须与引擎结束原子提交/回滚，
    // 独立事务会在外层回滚时留下「流程未结束但 status 已置 3」的脏数据。
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void markInstStatusIfEnded(String instId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        // 先在 Java 侧排除明显无需落库的场景（实例不存在 / 已办结），避免一次无意义的写
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            log.warn("[提交后处理] inst_info 不存在，无法更新状态: instId={}", instId);
            return;
        }
        // 仅在"运行中/申请中"才允许改为"已办结"
        if (instInfo.getStatus() != null && instInfo.getStatus() == INST_STATUS_ENDED) {
            log.debug("[提交后处理] inst_info.status 已是 3（已办结），跳过: instId={}", instId);
            return;
        }
        // updateStatus 已返回影响行数，此处据此判断是否真的落库。
        // 上面的 Java 侧检查只是快速通道，真正的判据必须是 SQL 影响行数——两个线程可以同时通过 SELECT 检查，
        // 只有数据库侧的 del_flag / 行命中才是权威结论。
        int updated = instInfoMapper.updateStatus(instId, INST_STATUS_ENDED);
        if (updated == 0) {
            log.warn("[提交后处理] inst_info.status 改为 3 失败（实例已被逻辑删除或不存在）: instId={}", instId);
            return;
        }
        log.info("[提交后处理] inst_info.status 改为 3（已办结）: instId={}", instId);

        // 状态确认落库后立刻冻结运行时快照。
        // 放在状态更新之后而不是之前——只有真正结束的实例才需要快照；
        // 放在之后万一快照失败，状态已是 3，实例仍可正常访问，错误可事后补。
        processInstanceSnapshotService.persistEndSnapshot(instId);

        // 流程结束，触发结束事件抄送（如果有配置的话）
        String procId = instInfo.getProcId();
        String starter = instInfo.getStarter();
        if (procId != null && !procId.isBlank() && starter != null && !starter.isBlank()) {
            try {
                eventCcApplicationService.triggerEndEventCc(instId, procId, starter);
            } catch (Exception e) {
                log.warn("[提交后处理] 结束事件抄送失败: instId={}, procId={}, err={}", instId, procId, e.getMessage());
            }
        }

        // D8 —— 办结确认落库后通知发起人（原 sendStatusChangeNotification 无调用方，
        // 发起人收不到办结消息）。辅助通知尽力而为：失败只记日志，不影响办结主链路。
        if (starter != null && !starter.isBlank()) {
            try {
                notificationApplicationService.sendStatusChangeNotification(
                        starter, instId, instInfo.getTitle(), "办理中", "已办结");
            } catch (Exception e) {
                log.warn("[提交后处理] 办结通知发起人失败: instId={}, starter={}, err={}", instId, starter, e.getMessage());
            }
        }
    }

    // ====================================================================================
    // 3. 写下一步骤的 step_sign_user
    // ====================================================================================

    /**
     * 在 Flowable 任务完成后，从 Flowable 拉取当前 active UserTask，
     * 把它们写到 fe_wf_inst_step + fe_wf_step_sign_user，
     * 让"待我审批"接口能立即查到新待办。
     *
     * <p>这是旧流程 StartProcessComponent.assignNextStepUser 的等价实现。
     *
     * @param instId   流程实例ID
     * @param userId   操作人（当前步骤的办理人，用于日志）
     * @param variables 流程变量（可能含 participants、sponsor、handleType 等）
     * @return 初始化结果（含 nextStepId / nextStepName / 主办人列表 / 经办人列表）
     */
    // REQUIRES_NEW → REQUIRED。本方法要读引擎刚推进出的活动任务，
    // 共事务后这些写入尚在外层事务未提交，独立新事务根本读不到（恒查空 → 待办丢失）；
    // 加入外层事务同时保证「引擎推进 + 下一步待办」原子提交/回滚。
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public InitNextStepResult initNextStepSignUser(String instId, String userId,
                                                   Map<String, Object> variables) {
        if (instId == null || instId.isBlank()) {
            return InitNextStepResult.empty();
        }

        // ============ 1. 拉取当前 active UserTask ============
        // fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的（不是 procInstId），
        //                必须先用 findProcInstIdByBusinessKey 反查真正的 procInstId 才能查到任务。
        String realProcInstId;
        try {
            realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
        } catch (Exception e) {
            log.warn("[提交后处理] findProcInstIdByBusinessKey({}) 异常: {}", instId, e.getMessage());
            realProcInstId = null;
        }
        if (realProcInstId == null || realProcInstId.isBlank()) {
            realProcInstId = instId;
        }
        List<Task> activeTasks = flowableEngineService.listActiveTasksByInstanceId(realProcInstId);
        if (activeTasks.isEmpty()) {
            log.info("[提交后处理] 当前无 active UserTask: instId={}, realProcInstId={}", instId, realProcInstId);
            return InitNextStepResult.empty();
        }

        // 并行网关下一次会激活多个 UserTask，必须逐个分支初始化，
        // 不能只取第一个 —— 否则第二个分支的审批人永远拿不到待办，
        // 表现为并行流程随机出现"一方有待办、一方没有"。
        // listActiveTasksByInstanceId 已按 create_time 升序，因此第一个即"最早创建的代表步骤"。
        List<Task> branchTasks = distinctByStepId(activeTasks);
        if (branchTasks.isEmpty()) {
            log.info("[提交后处理] active UserTask 均无 stepId，跳过: instId={}", instId);
            return InitNextStepResult.empty();
        }
        if (branchTasks.size() > 1) {
            log.info("[提交后处理] 检测到 {} 个并行分支，逐个初始化待办: instId={}", branchTasks.size(), instId);
        }

        InitNextStepResult representative = null;
        List<String> allSponsors = new ArrayList<>();
        List<String> allParticipants = new ArrayList<>();
        for (int i = 0; i < branchTasks.size(); i++) {
            // 前端传入的 participants/sponsor/handleType 只对应它选择的那一步，
            // 因此只对代表步骤生效，其余分支一律从 StepSetting 自行解析，避免把一批错误的人写进另一个分支。
            InitNextStepResult single = initSignUserForStep(instId, userId, branchTasks.get(i),
                    variables, i == 0);
            if (representative == null) {
                representative = single;
            }
            if (single.getSponsorUsers() != null) {
                allSponsors.addAll(single.getSponsorUsers());
            }
            if (single.getParticipantUsers() != null) {
                allParticipants.addAll(single.getParticipantUsers());
            }
        }

        // 回填 inst_info 的 current_step_* 用代表分支的信息（与改动前一致）
        updateInstInfoCurrentStep(instId, representative.getNextStepId(),
                representative.getNextStepName(), representative.getNextTaskId());

        log.info("[提交后处理] 初始化下一步骤完成: instId={}, 分支数={}, 代表步骤={}, 主办={}, 经办={}",
                instId, branchTasks.size(), representative.getNextStepId(),
                allSponsors.size(), allParticipants.size());

        // 返回值保持"单步骤字段 + 全部分支人员并集"的语义：
        // 步骤字段取代表分支，人员并集可以保证下游通知不会因为多分支而漏人。
        return InitNextStepResult.builder()
                .nextStepId(representative.getNextStepId())
                .nextStepName(representative.getNextStepName())
                .nextTaskId(representative.getNextTaskId())
                .sponsorUsers(allSponsors)
                .participantUsers(allParticipants)
                .build();
    }

    /**
     * 按 stepId 去重（多实例任务会产生同一 stepId 的多条 Task）。
     */
    private List<Task> distinctByStepId(List<Task> activeTasks) {
        LinkedHashMap<String, Task> byStepId = new LinkedHashMap<>();
        for (Task task : activeTasks) {
            String stepId = task.getTaskDefinitionKey();
            if (stepId == null || stepId.isBlank()) {
                continue;
            }
            byStepId.putIfAbsent(stepId, task);
        }
        return new ArrayList<>(byStepId.values());
    }

    /**
     * 为单个分支（步骤）写入 fe_wf_inst_step + fe_wf_step_sign_user。
     *
     * <p>：从 {@link #initNextStepSignUser} 中抽出，使其可被并行网关的每个分支复用。
     * 单个分支内部的逻辑与原实现逐行保持一致。
     *
     * @param useFrontendSelection 是否采纳 variables 里前端传的 participants / sponsor
     */
    private InitNextStepResult initSignUserForStep(String instId, String userId, Task nextTask,
                                                   Map<String, Object> variables,
                                                   boolean useFrontendSelection) {
        String nextStepId = nextTask.getTaskDefinitionKey();
        String nextTaskId = nextTask.getId();
        String nextStepName = nextTask.getName();
        if (nextStepName == null || nextStepName.isBlank()) {
            nextStepName = nextStepId;
        }

        // ============ 幂等保护 ============
        // 只认「未办」待办：若把已办记录也算进来，流程被驳回或循环回退到同一 step_id 时，
        // 历史那条 deal_status=1 的记录会让此处误判为「本步骤已有待办」而整段跳过，
        // 新待办一条都不创建，该步骤无人可办，流程永久挂起需人工改库。
        List<StepSignUserPO> existingForStep =
                stepSignUserMapper.selectPendingByInstIdAndStepId(instId, nextStepId);
        if (existingForStep != null && !existingForStep.isEmpty()) {
            log.info("[提交后处理] 幂等跳过：nextStepId={} 已有 {} 条待办", nextStepId, existingForStep.size());
            return InitNextStepResult.builder()
                    .nextStepId(nextStepId)
                    .nextStepName(nextStepName)
                    .nextTaskId(nextTaskId)
                    .sponsorUsers(Collections.emptyList())
                    .participantUsers(Collections.emptyList())
                    .build();
        }

        // ============ 3. 解析主办人 + 经办人 ============
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        String starterId = instInfo != null ? instInfo.getStarter() : userId;

        List<String> sponsorUsers = new ArrayList<>();
        List<String> participantUsers = new ArrayList<>();

        // 优先使用提交时传入的 participants / sponsor（页面弹框选择 / 接口参数 / 自动规则）
        // 非代表分支不采纳前端传入的人员：那只对应前端实际选择的那一步
        if (useFrontendSelection) {
            // 移除 SEC-23-01「审批人必须落在步骤配置范围内」的硬校验。
            // 产品需求明确：步骤配置的主办人/经办人/抄送人只是预设（供提交弹框回显、未传人时兜底），
            // 提交时最终确定的人员（弹框追加/删除/重选、接口设置、自动规则）才是目标步骤的最终人员，
            // 服务端直接采信，不再以「不在配置范围内」为由拒绝提交。
            extractParticipantsFromVariables(variables, sponsorUsers, participantUsers);
        }

        // 如果前端没传，再尝试从 StepSetting 解析（预设兜底）
        if (sponsorUsers.isEmpty() && participantUsers.isEmpty()) {
            boolean noApprover = false;
            try {
                resolveNextStepUsersFromSetting(instId, instInfo, nextStepId, userId, starterId,
                        sponsorUsers, participantUsers);
            } catch (WorkflowBusinessException e) {
                // 类型合并后本 catch 也会命中领域校验失败，那一类原先不被这里截走，原样上抛。
                if (!e.isContractFailure()) {
                    throw e;
                }
                // 步骤无预设配置时，统一报「办理人不能空」，
                // 与「提交未选人」的拦截文案一致；其他错误（如实例版本缺失）原样抛出。
                if ("STEP_HAS_NO_APPROVER".equals(e.getErrorCode())) {
                    noApprover = true;
                } else {
                    throw e;
                }
            }
            // 找不到经办人时读步骤预设 handleType 兜底（未设置不走此逻辑）；
            // '4'不允许提交在兜底内直接拦截；无兜底配置时保持原拦截口径
            if (sponsorUsers.isEmpty() && participantUsers.isEmpty()) {
                boolean fellBack = applyPresetHandleTypeFallback(instInfo, nextStepId, userId, starterId,
                        sponsorUsers, participantUsers);
                if (!fellBack && noApprover) {
                    throw WorkflowBusinessException.stepHandlerEmpty(nextStepId);
                }
            }
        }

        // ============ 4. handleType 处理（1=指定人员 2=退回提交人 3=自动跳过 4=禁止提交 5=发给发起人） ============
        String handleType = extractHandleType(variables);
        if (handleType != null && !handleType.isBlank()) {
            applyHandleType(handleType, nextStepId, instInfo, sponsorUsers, participantUsers, userId, starterId);
        }

        // ============ 5. 办理人校验：经办人必须有，主办人可有可无（ ============
        // 产品规则：有主办人时主办人自动成为经办人之一（去重合并）；
        // 合并后经办人仍为空（无预设 + 提交未选人 + handleType 未指定人）→ 拦截提交。
        // 移除旧「降级兜底为发起人」逻辑——那会把发起人静默写成办理人，
        // 掩盖步骤无人配置的问题，造成流程已流转但目标步骤实际无人办理。
        for (String s : sponsorUsers) {
            if (s != null && !s.isBlank() && !participantUsers.contains(s)) {
                participantUsers.add(s);
            }
        }
        if (participantUsers.isEmpty()) {
            log.warn("[提交后处理] 目标步骤无办理人，拦截提交: instId={}, stepId={}", instId, nextStepId);
            throw WorkflowBusinessException.stepHandlerEmpty(nextStepId);
        }

        // ============ 写 fe_wf_inst_step ============
        InstStepPO instStep = new InstStepPO();
        instStep.setStepInstanceId(UUID.randomUUID().toString().replace("-", ""));
        instStep.setInstId(instId);
        instStep.setProcId(instInfo != null ? instInfo.getProcId() : null);
        instStep.setStepId(nextStepId);
        instStep.setStepName(nextStepName);
        instStep.setSortNo(getNextSortNo(instId, instInfo != null ? instInfo.getProcId() : null));
        instStep.setReceiveTime(LocalDateTime.now());
        instStep.setDealUser(buildCurhandler(sponsorUsers, participantUsers));
        instStep.setDelFlag(0);
        instStepMapper.insert(instStep);

        // ============ 写 fe_wf_step_sign_user ============
        // 锁到启动时的版本，避免新部署版本污染老实例后续步骤的待办。
        Integer lockedProcVersion = instInfo != null ? instInfo.getProcVersion() : null;
        String lockedModelId = (instInfo != null && instInfo.getProcDefinitionDbId() != null)
                ? String.valueOf(instInfo.getProcDefinitionDbId()) : null;
        Set<String> writtenUsers = new HashSet<>();
        int sortNo = 1;
        for (String uid : new LinkedHashSet<>(sponsorUsers)) {
            if (uid == null || uid.isBlank() || writtenUsers.contains(uid)) {
                continue;
            }
            insertSignUser(instId, nextStepId, nextTaskId, uid, SIGN_USER_TYPE_SPONSOR, sortNo++,
                    lockedProcVersion, lockedModelId);
            writtenUsers.add(uid);
        }
        for (String uid : new LinkedHashSet<>(participantUsers)) {
            if (uid == null || uid.isBlank() || writtenUsers.contains(uid)) {
                continue;
            }
            insertSignUser(instId, nextStepId, nextTaskId, uid, SIGN_USER_TYPE_PARTICIPANT, sortNo++,
                    lockedProcVersion, lockedModelId);
            writtenUsers.add(uid);
        }

        log.info("[提交后处理] 初始化分支待办完成: instId={}, stepId={}, 主办={}, 经办={}",
                instId, nextStepId, sponsorUsers.size(), participantUsers.size());

        // inst_info 的 current_step_* 只回填代表分支，由上层 {@link #initNextStepSignUser} 统一处理
        return InitNextStepResult.builder()
                .nextStepId(nextStepId)
                .nextStepName(nextStepName)
                .nextTaskId(nextTaskId)
                .sponsorUsers(new ArrayList<>(sponsorUsers))
                .participantUsers(new ArrayList<>(participantUsers))
                .build();
    }

    /**
     * 写一条 step_sign_user。
     * <p>：必须传入启动时的 procVersion + modelId，保证新待办的版本与启动时一致。
     */
    private void insertSignUser(String instId, String stepId, String taskId,
                                String userId, int userType, int sortNo,
                                Integer procVersion, String modelId) {
        StepSignUserPO signUser = new StepSignUserPO();
        signUser.setStepSignUserId(UUID.randomUUID().toString().replace("-", ""));
        signUser.setInstid(instId);
        signUser.setStepid(stepId);
        signUser.setTaskId(taskId);
        signUser.setUserId(userId);
        signUser.setUserType(userType);
        signUser.setSortNo(sortNo);
        signUser.setDealStatus(DEAL_STATUS_PENDING);
        signUser.setShowStatus(SHOW_STATUS_VISIBLE);
        signUser.setJumpStatus(0);
        signUser.setTempStatus(0);
        signUser.setTransferStatus(0);
        signUser.setProcVersion(procVersion != null ? procVersion : 1);
        signUser.setModelId(modelId);
        signUser.setCreateTime(LocalDateTime.now());
        signUser.setDelFlag(0);
        try {
            // 改用 insertIgnore（ON CONFLICT DO NOTHING）。
            // 为什么：会签场景下两个办理人同时提交会撞 uk_sign_inst_step_user_type 唯一索引，
            // 普通 insert 抛 DuplicateKeyException 后 PostgreSQL 会把整个事务置为 aborted，
            // 后续语句连带失败，表面报的是与根因无关的 "current transaction is aborted"。
            // ON CONFLICT DO NOTHING 不产生错误，不污染事务，并发重复属预期结果。
            int inserted = stepSignUserMapper.insertIgnore(signUser);
            if (inserted == 0) {
                log.info("[提交后处理] 待办已存在，跳过（并发重复提交）: instId={}, stepId={}, userId={}",
                        instId, stepId, userId);
            }
        } catch (DataAccessException e) {
            // 不再吞掉数据库异常。
            // 为什么原来 catch 住只打 warn 是危险的：写入失败后本方法照常返回，上层认为
            // 「下一步待办已创建」并继续发通知、返回提交成功，而该审批人的待办永远不会出现，
            // 表现为流程静默卡死且无人知晓。真实故障必须向上抛，由事务回滚并暴露给调用方。
            log.error("[提交后处理] 写 step_sign_user 失败: instId={}, stepId={}, userId={}, err={}",
                    instId, stepId, userId, e.getMessage(), e);
            throw new ServiceException("初始化下一步待办失败：" + e.getMessage());
        }
    }

    // ====================================================================================
    // 4. 触发抄送
    // ====================================================================================

    /**
     * 写目标步骤的抄送记录到 fe_wf_inst_cc（addCc 内部逐人发抄送通知）。
     *
     * <p>：抄送人来源改为「提交时最终选择优先」（需求 1.3：
     * 主办人/经办人/抄送人以提交时的最终选择为准，与主办/经办人的采信规则对齐）：
     * <ul>
     *   <li>variables 含 ccUserIds 键（提交弹框回传）→ 直接采信该逗号分隔列表；
     *       空串表示用户显式清空抄送人 → 本次不抄送，不再回退预设；</li>
     *   <li>variables 为 null 或无该键（新建首步骤 / 接口未传）→ 沿用步骤预设 copyList。</li>
     * </ul>
     *
     * @param variables 提交时流程变量（可能含 ccUserIds；新建首步骤场景传 null）
     * @return 成功抄送的人数
     */
    public int triggerStepCc(String instId, String nextStepId, String nextStepName,
                              String nextTaskId, String userId, String opinion,
                              Map<String, Object> variables) {
        if (instId == null || nextStepId == null) {
            return 0;
        }
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return 0;
        }
        List<String> ccUserIds;
        if (variables != null && variables.containsKey("ccUserIds")) {
            // 提交弹框最终选择：逗号分隔 → 去空白/去重（LinkedHashSet 保序），空串得到空列表=不抄送
            Object raw = variables.get("ccUserIds");
            Set<String> finalCc = new LinkedHashSet<>();
            if (raw != null) {
                for (String uid : String.valueOf(raw).split(",")) {
                    if (uid != null && !uid.isBlank()) {
                        finalCc.add(uid.trim());
                    }
                }
            }
            ccUserIds = new ArrayList<>(finalCc);
            log.info("[提交后处理] 抄送人采纳提交时最终选择: instId={}, stepId={}, count={}",
                    instId, nextStepId, ccUserIds.size());
        } else {
            ccUserIds = extractCcUsersFromSetting(instInfo, nextStepId, userId);
        }
        if (ccUserIds.isEmpty()) {
            log.debug("[提交后处理] 本次无抄送人（未配置或已清空）: stepId={}", nextStepId);
            return 0;
        }

        CcSaveRequest req = new CcSaveRequest(
                instId, userId, nextStepId, nextStepName, nextTaskId, opinion, ccUserIds);

        try {
            var resp = instCcApplicationService.addCc(instId, req);
            int successCount = (resp != null && resp.success()) ? resp.count() : 0;
            log.info("[提交后处理] 抄送成功: instId={}, stepId={}, count={}", instId, nextStepId, successCount);
            return successCount;
        } catch (Exception e) {
            log.warn("[提交后处理] 抄送失败: instId={}, stepId={}, err={}", instId, nextStepId, e.getMessage());
            return 0;
        }
    }

    // ====================================================================================
    // 5. 操作日志
    // ====================================================================================

    /**
     * 写一条 fe_wf_operate_log（前端日志面板读的表）。
     * <p>前端 ProcessInstOperateLog 组件调 GET /getInstOperateLogList 读的就是这张表。
     * 两表不一致导致 processAfterSubmit 写完日志前端完全看不到。
     * 这里补写一份到 fe_wf_operate_log，确保所有提交/审批操作都能在日志面板展示。
     */
    // REQUIRES_NEW → REQUIRED。操作日志必须与提交动作原子一致，
    // 否则业务回滚后会留下「一次从未发生的提交」的日志。
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public void recordOperateLogToProcessTable(String instId, String stepId, String stepName,
                                               String userId, String opinion, String approvalResult,
                                               InitNextStepResult initResult, SubmitPostResult submitResult) {
        if (instId == null || instId.isBlank()) {
            log.debug("[提交后处理] fe_wf_operate_log 跳过：instId 为空");
            return;
        }
        try {
            ProcessOperateLogPO po = new ProcessOperateLogPO();
            po.setId(IdWorker.getId());
            po.setProcessInstanceId(instId);
            po.setStepInstanceId(stepId != null ? stepId : "");
            po.setOperator(userId != null ? userId : "unknown");
            po.setAction("SUBMIT");
            po.setComment(opinion != null ? opinion : "");
            // approvalResult 映射: 1/pass/agree/approved -> "1"，2/reject/disagree -> "2"
            String ar = approvalResult != null ? approvalResult.toLowerCase() : "";
            if ("1".equals(ar) || "pass".equals(ar) || "agree".equals(ar) || "approved".equals(ar)) {
                po.setAfterStatus("1");
            } else if ("2".equals(ar) || "reject".equals(ar) || "disagree".equals(ar)) {
                po.setAfterStatus("2");
            } else {
                po.setAfterStatus(approvalResult);
            }
            po.setOperateTime(LocalDateTime.now());

            // 构建详细 extraData：提交时本步骤信息 + 下一步骤信息 + 通知信息
            java.util.Map<String, Object> extraData = new LinkedHashMap<>();
            extraData.put("fromStepId", stepId != null ? stepId : "");
            extraData.put("fromStepName", stepName != null ? stepName : "");
            extraData.put("approvalResult", approvalResult != null ? approvalResult : "");
            extraData.put("opinion", opinion != null ? opinion : "");

            if (initResult != null) {
                java.util.Map<String, Object> nextStepInfo = new LinkedHashMap<>();
                nextStepInfo.put("nextStepId", initResult.getNextStepId() != null ? initResult.getNextStepId() : "");
                nextStepInfo.put("nextStepName", initResult.getNextStepName() != null ? initResult.getNextStepName() : "");
                nextStepInfo.put("nextTaskId", initResult.getNextTaskId() != null ? initResult.getNextTaskId() : "");
                nextStepInfo.put("sponsorUsers", initResult.getSponsorUsers() != null ? initResult.getSponsorUsers() : Collections.emptyList());
                nextStepInfo.put("participantUsers", initResult.getParticipantUsers() != null ? initResult.getParticipantUsers() : Collections.emptyList());
                extraData.put("nextStep", nextStepInfo);
            }
            if (submitResult != null) {
                java.util.Map<String, Object> summary = new java.util.LinkedHashMap<>();
                summary.put("processEnded", submitResult.isProcessEnded());
                summary.put("sponsorCount", submitResult.getSponsorCount());
                summary.put("participantCount", submitResult.getParticipantCount());
                summary.put("ccCount", submitResult.getCcCount());
                extraData.put("submitSummary", summary);
            }
            po.setExtraData(JSON.toJSONString(extraData));

            int rows = processOperateLogMapper.insertSafe(po);
            if (rows > 0) {
                log.info("[提交后处理] fe_wf_operate_log 写入成功: instId={}, rows={}", instId, rows);
            } else {
                log.warn("[提交后处理] fe_wf_operate_log 写入失败(rows=0): instId={}", instId);
            }
        } catch (Exception e) {
            // 替换printStackTrace为logger，修复CODE-H2
            log.error("[提交后处理] fe_wf_operate_log 写入异常: instId={}", instId, e);
        }
    }

    // ====================================================================================
    // 6. 步骤附加操作（procStepAppendFun）
    // ====================================================================================

    /**
     * 触发步骤附加操作 —— 对齐旧流程 ProcStepAppendFunThread.doFun 的核心逻辑。
     *
     * <p>从 {@code fe_wf_step_setting.attach_config.appendFunList} JSON 中读取
     * {@code stepAppendFun} 配置，遍历事件列表，按事件类型分发到对应的执行器：</p>
     *
     * <ul>
     *   <li><b>sendMsg</b>（通知）→ 调用 {@link SendMsgApplicationService} 发送消息</li>
     *   <li><b>copyTo</b>（抄送）→ 复用 {@link InstCcApplicationService#addCc}</li>
     *   <li><b>startFlow</b>（启动子流程）→ 占位日志（复杂业务暂不实现）</li>
     *   <li><b>dataStorage_cell/column/sheet</b>（数据存储）→ 占位日志</li>
     *   <li><b>executeInterface / executeEVent</b> → 占位日志</li>
     * </ul>
     *
     * <p>本方法只读 attach_config 的 appendFunList 子字段，对应新系统按 Tab 分列存储后的
     * "附加操作 Tab" 数据（前端 StepSettingVO.appendFunList）。</p>
     *
     * <p><b>健壮性</b>：每一步都用独立 try-catch 包裹，单个事件失败不影响其它事件和主流程。
     * 该方法无返回值（对齐旧 Thread 的异步、无返回语义）。</p>
     *
     * @param instId      流程实例ID
     * @param fromStepId  刚离开的步骤ID（stepOut 触发场景）
     * @param fromStepName 刚离开的步骤名称
     * @param toStepId    即将到达的步骤ID（stepArrive 触发场景）；null 表示无下一步
     * @param toStepName  即将到达的步骤名称
     * @param userId      当前操作人（登录账号）
     */
    public void triggerStepAppendFun(String instId,
                                     String fromStepId, String fromStepName,
                                     String toStepId, String toStepName,
                                     String userId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        log.info("[步骤附加操作] 开始: instId={}, fromStep={}, toStep={}, userId={}",
                instId, fromStepId, toStepId, userId);

        try {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                log.warn("[步骤附加操作] inst_info 不存在: instId={}", instId);
                return;
            }
            StepSetting fromSetting = selectStepSetting(
                    instId, instInfo.getProcId(), instInfo.getProcKey(), fromStepId);
            StepSetting toSetting = toStepId != null
                    ? selectStepSetting(instId, instInfo.getProcId(), instInfo.getProcKey(), toStepId)
                    : null;

            // 1. 触发 stepArrive（到达新步骤时的附加操作）
            boolean stepArriveHandled = false;
            if (toStepId != null) {
                stepArriveHandled = runAppendFunEvents(instInfo, toSetting, APPEND_FUN_STEP_ARRIVE,
                        toStepId, toStepName, instId, userId, null);
            }
            // 兜底：如果步骤没有配置 stepArrive 附加操作，仍然按"流程到达"语义发送通知。
            // 对齐旧流程 ProcStepAppendFunThread.sendMsg 的 stepArrive 分支：每到一步必发通知。
            if (toStepId != null && !stepArriveHandled) {
                try {
                    List<String> sponsorUsers = lookupNextStepSponsorUsers(instId, toStepId);
                    if (!sponsorUsers.isEmpty()) {
                        String title = "新流程待办: " + (instInfo.getName() != null ? instInfo.getName() : "");
                        sendMsgApplicationService.sendTodoMsg(instId, toStepId, sponsorUsers, title);
                        log.info("[步骤附加操作] 兜底发送 stepArrive 通知: instId={}, stepId={}, count={}",
                                instId, toStepId, sponsorUsers.size());
                    }
                } catch (Exception e) {
                    log.warn("[步骤附加操作] 兜底 stepArrive 通知失败（不影响主流程）: instId={}, stepId={}, err={}",
                            instId, toStepId, e.getMessage());
                }
            }

            // 2. 触发 stepOut（离开旧步骤时的附加操作）
            if (fromStepId != null) {
                runAppendFunEvents(instInfo, fromSetting, APPEND_FUN_STEP_OUT,
                        fromStepId, fromStepName, instId, userId, null);
            }

            // 3. stepFirstSubmitOpinion 由 OpinionApplicationService.addOpinion 在用户真正
            //    提交意见时触发，并做「该步骤该用户第一条意见」判定；提交任务链路不再触发。
            //    stepRead 由阅读接口触发，stepTimeOut 由定时扫描触发。
            log.info("[步骤附加操作] 完成: instId={}", instId);
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.warn("[步骤附加操作] 异常（不影响主流程）: instId={}, err={}", instId, e.getMessage());
            }
        }
    }

    /**
     * 供阅读/按钮等非提交链路触发步骤附加操作。
     *
     * @param triggerType 触发类型，取 APPEND_FUN_* 常量
     * @param button      按钮触发时的按钮 key，其它场景传 null
     */
    public void triggerAppendFun(String instId, String stepId, String triggerType, String button, String userId) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank() || triggerType == null) {
            return;
        }
        runAfterCommit(() -> {
            try {
                InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
                if (instInfo == null) {
                    return;
                }
                StepSetting setting = selectStepSetting(
                        instId, instInfo.getProcId(), instInfo.getProcKey(), stepId);
                runAppendFunEvents(instInfo, setting, triggerType, stepId, null, instId, userId, button);
            } catch (Exception e) {
                log.warn("[步骤附加操作] 触发失败: type={}, instId={}, stepId={}, err={}",
                        triggerType, instId, stepId, e.getMessage());
            }
        });
    }

    /** 有事务时等提交后再执行外部调用；无事务时立即执行。 */
    private void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /**
     * 查询下一步骤的主办人列表（用于兜底发送 stepArrive 通知）。
     */
    private List<String> lookupNextStepSponsorUsers(String instId, String stepId) {
        try {
            List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
            if (signUsers == null || signUsers.isEmpty()) {
                return Collections.emptyList();
            }
            return signUsers.stream()
                    .filter(u -> u.getUserType() != null && u.getUserType() == SIGN_USER_TYPE_SPONSOR)
                    .map(StepSignUserPO::getUserId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
        } catch (Exception e) {
            log.debug("[步骤附加操作] 查询下一步骤主办人失败: stepId={}, err={}", stepId, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 按 appendFunType 从 attach_config 解析事件列表并执行。
     * 所有 instanceof 都是安全的，无须 @SuppressWarnings。
     *
     * @return true = 至少执行了一个事件（用于触发兜底通知），false = 无事件可执行
     */
    private boolean runAppendFunEvents(InstInfoPO instInfo,
                                       StepSetting setting,
                                       String appendFunType,
                                       String stepId, String stepName,
                                       String instId, String userId, String triggerButton) {
        if (setting == null) {
            return false;
        }
        // PR #5 修复：legacy PO 没有 doc 字段；attach_config 是独立列（PO.attachConfig）。
        // 用 JsonNode 解析 attachConfig 字符串，模拟原 v3 doc.path("attachConfig") 接口。
        if (setting.getAttachConfig() == null || setting.getAttachConfig().isBlank()) {
            return false;
        }
        com.fasterxml.jackson.databind.JsonNode attachConfigNode;
        try {
            attachConfigNode = OBJECT_MAPPER.readTree(setting.getAttachConfig());
        } catch (Exception ex) {
            log.warn("[runAppendFunEvents] attachConfig 解析失败: stepId={}, err={}", stepId, ex.getMessage());
            return false;
        }
        if (attachConfigNode == null || attachConfigNode.isMissingNode() || attachConfigNode.isNull()) {
            return false;
        }
        String attachConfigJson = attachConfigNode.toString();
        if (attachConfigJson.isBlank()) {
            return false;
        }
        try {
            Map<String, Object> attachConfig = OBJECT_MAPPER.readValue(
                    attachConfigJson, new TypeReference<Map<String, Object>>() {});
            if (attachConfig == null) {
                return false;
            }
            // appendFunList 嵌套在 attachConfig 内的子字段（v3.0 同样约定）
            Object appendFunListObj = attachConfig.get("appendFunList");
            if (!(appendFunListObj instanceof Map<?, ?>) || ((Map<?, ?>) appendFunListObj).isEmpty()) {
                return false;
            }
            Map<?, ?> appendFunList = (Map<?, ?>) appendFunListObj;
            // stepAppendFun 是 appendFunList 内的固定键，对齐旧 stepSet.stepAppendFun
            // 20261130-chenweihua：新前端把 6 个触发槽位直接写在 appendFunList 下，
            // 旧流程则多包一层 stepAppendFun。两种形状都要认，否则页面配了后端永远读不到。
            Object stepAppendFunObj = appendFunList.get("stepAppendFun");
            Map<?, ?> stepAppendFun = stepAppendFunObj instanceof Map<?, ?> nested
                    ? nested
                    : Map.of();
            Object funListObj = appendFunList.get(appendFunType);
            if (!(funListObj instanceof List<?>)) {
                funListObj = stepAppendFun.get(appendFunType);
            }
            if (!(funListObj instanceof List<?>) || ((List<?>) funListObj).isEmpty()) {
                return false;
            }
            List<?> funList = (List<?>) funListObj;
            log.debug("[步骤附加操作] 解析到 {} 事件列表: type={}, count={}",
                    appendFunType, appendFunType, funList.size());

            int executedCount = 0;
            for (Object item : funList) {
                if (!(item instanceof Map<?, ?> funJson)) {
                    continue;
                }
                String event = strVal(funJson.get("event"));
                if (event == null || event.isBlank()) {
                    continue;
                }
                // 按钮触发必须命中配置的按钮 key，否则点任意按钮都会执行全部附加操作。
                if (APPEND_FUN_ASSIGN_BUTTON.equals(appendFunType)) {
                    String configuredButton = strVal(funJson.get("button"));
                    if (configuredButton == null || !configuredButton.equals(triggerButton)) {
                        continue;
                    }
                }
                try {
                    executeAppendFunEvent(event, funJson, instInfo, stepId, stepName,
                            instId, userId, appendFunType);
                    executedCount++;
                } catch (Exception e) {
                    if (e instanceof WorkflowBusinessException wbe && wbe.isContractFailure()) {
                        throw wbe;
                    } else {
                        log.warn("[步骤附加操作] 执行事件失败: type={}, event={}, err={}",
                                appendFunType, event, e.getMessage());
                    }
                }
            }
            return executedCount > 0;
        } catch (Exception e) {
            log.debug("[步骤附加操作] 解析 {} 配置失败: stepId={}, err={}",
                    appendFunType, stepId, e.getMessage());
            if (e instanceof WorkflowBusinessException wbe) {
                throw wbe;
            }
            return false;
        }
    }

    /**
     * 执行单个附加操作事件（对齐旧流程 ProcStepAppendFunThread.doEvent 的 switch 分支）。
     * 无强制类型转换，无须 @SuppressWarnings。
     */
    private void executeAppendFunEvent(String event, Map<?, ?> funJson,
                                       InstInfoPO instInfo,
                                       String stepId, String stepName,
                                       String instId, String userId, String triggerType) {
        switch (event) {
            case EVENT_SEND_MSG: {
                List<String> targetUsers = resolveAppendFunUserList(funJson, instInfo, stepId);
                if (!targetUsers.isEmpty()) {
                    String title = "新流程待办: " + (instInfo.getName() != null ? instInfo.getName() : "");
                    sendArrivalNotice(instInfo, stepId, targetUsers, title);
                }
                break;
            }
            case EVENT_COPY_TO: {
                List<String> targetUsers = resolveAppendFunUserList(funJson, instInfo, stepId);
                if (!targetUsers.isEmpty()) {
                    // 步骤附加操作的抄送复用 InstCcApplicationService，
                    // 与 triggerStepCc 走相同落库 + 通知链路。
                    try {
                        CcSaveRequest req = new CcSaveRequest(
                                instId, userId, stepId, stepName, null,
                                "步骤附加操作自动抄送", targetUsers);
                        instCcApplicationService.addCc(instId, req);
                    } catch (Exception e) {
                        log.warn("[步骤附加操作] copyTo 抄送失败: stepId={}, err={}",
                                stepId, e.getMessage());
                    }
                }
                break;
            }
            case EVENT_EXECUTE_SQL:
            case EVENT_EXECUTE_INTERFACE:
                // 外部调用交给独立执行器，失败只写日志，不打断提交。
                appendFunExecutorService.execute(event, funJson, instId, stepId, userId, triggerType);
                break;
            case EVENT_START_FLOW:
                // 三种副本模式：按配置人数启动新实例，首步人员按模式覆盖。
                appendFunStartFlowService.start(funJson, instId, stepId, userId, triggerType);
                break;
            case EVENT_DATA_STORAGE_CELL:
            case EVENT_DATA_STORAGE_COLUMN:
            case EVENT_DATA_STORAGE_SHEET:
            case EVENT_EXECUTE_EVENT:
                // 旧实现直接抛异常会让整笔审批回滚；
                // 保留「配了不生效」的可见性，但改为落日志，不阻断主流程。
                log.warn("[步骤附加操作] 未实现事件被触发: event={}, instId={}, stepId={}",
                        event, instId, stepId);
                appendFunExecutorService.recordUnsupported(event, instId, stepId, userId, triggerType);
                break;
            default:
                log.warn("[步骤附加操作] 未知事件类型: event={}", event);
        }
    }

    /**
     * 解析附加操作配置中的目标用户列表（对齐旧流程 ProcStepAppendFunThread.getUserList 的
     * stepUser/assignUser/logicUser 三个 target）。
     * 无强制类型转换，无须 @SuppressWarnings。
     */
    private List<String> resolveAppendFunUserList(Map<?, ?> funJson,
                                                  InstInfoPO instInfo, String stepId) {
        String target = strVal(funJson.get("target"));
        String value = strVal(funJson.get("value"));  // stepId 或 userGroup
        Object userListObj = funJson.get("userList");

        // 兼容 target=user 的场景：直接拿 userList 数组里的 userId
        if (TARGET_USER.equalsIgnoreCase(target)) {
            List<String> ids = extractUserIds(userListObj);
            if (ids.isEmpty()) {
                log.warn("[步骤附加操作] target=user 但 userList 为空或格式不匹配: stepId={}", stepId);
            }
            return ids;
        }
        // assignUser：指定用户列表
        if (TARGET_ASSIGN_USER.equalsIgnoreCase(target)) {
            List<String> ids = extractUserIds(userListObj);
            if (ids.isEmpty()) {
                log.warn("[步骤附加操作] target=assignUser 但 userList 为空或格式不匹配: stepId={}", stepId);
            }
            return ids;
        }
        // logicUser：指定步骤的办理人 / 表单人员
        if (TARGET_LOGIC_USER.equalsIgnoreCase(target)) {
            if (value == null || value.isBlank()) {
                log.warn("[步骤附加操作] target=logicUser 但 value 字段为空: stepId={}", stepId);
                return Collections.emptyList();
            }
            // value 是目标 stepId，查 fe_wf_step_sign_user 拿该步骤的 userId 列表
            return queryStepSignUserIds(instInfo.getInstId(), value, stepId);
        }
        // stepUser（value 是另一个 stepId）：从该步骤的 step_sign_user 取用户
        if (value != null && !value.isBlank()) {
            return queryStepSignUserIds(instInfo.getInstId(), value, stepId);
        }
        log.debug("[步骤附加操作] 未识别的 target 字段且 value 为空，跳过: stepId={}, target={}", stepId, target);
        return Collections.emptyList();
    }

    /**
     * 查询某步骤的 step_sign_user 去重 userId 列表。
     */
    private List<String> queryStepSignUserIds(String instId, String targetStepId, String currentStepId) {
        try {
            List<StepSignUserPO> stepUsers = stepSignUserMapper.selectByInstIdAndStepId(
                    instId, targetStepId);
            if (stepUsers == null || stepUsers.isEmpty()) {
                log.debug("[步骤附加操作] 目标步骤无待办人: instId={}, targetStepId={}",
                        instId, targetStepId);
                return Collections.emptyList();
            }
            return stepUsers.stream()
                    .map(StepSignUserPO::getUserId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
        } catch (Exception e) {
            log.warn("[步骤附加操作] 查询步骤待办人失败: instId={}, stepId={}, targetStepId={}, err={}",
                    instId, currentStepId, targetStepId, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 发送"步骤到达/离开/首次提交"通知 —— 对齐旧流程 ProcStepAppendFunThread.sendMsg 的
     * stepArrive/stepOut/stepFirstSubmitOpinion 分支。
     *
     * @param instInfo 流程实例 PO（已查询过）
     * @param stepId   步骤ID
     * @param userIds  目标用户列表
     * @param title    消息标题
     */
    private void sendArrivalNotice(InstInfoPO instInfo, String stepId,
                                   List<String> userIds, String title) {
        try {
            sendMsgApplicationService.sendTodoMsg(instInfo.getInstId(), stepId, userIds, title);
        } catch (Exception e) {
            log.warn("[步骤附加操作] 发送通知失败: stepId={}, err={}", stepId, e.getMessage());
        }
    }

    // ====================================================================================
    // 7. 在提交主链路触发消息通知 —— 对齐旧流程 SendMsgUtil.sendMsg 的待办消息类型
    // ====================================================================================

    /**
     * 手动触发"流程到达"消息通知。
     * <p>用途：当外部系统（如手工回调、集成服务）需要单独触发流程到达通知时调用。</p>
     * <p>注：在主提交链路中，{@link #triggerStepAppendFun} 已自动处理 stepArrive 通知（含兜底），
     * 无需再单独调用本方法以避免重复通知。</p>
     *
     * @param instId   流程实例ID
     * @param stepId   步骤ID
     * @param userIds  目标用户列表
     */
    public void notifyStepArrive(String instId, String stepId, List<String> userIds) {
        if (instId == null || stepId == null || userIds == null || userIds.isEmpty()) {
            return;
        }
        try {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                return;
            }
            String title = "新流程待办: " + (instInfo.getName() != null ? instInfo.getName() : "");
            sendMsgApplicationService.sendTodoMsg(instId, stepId, userIds, title);
            log.info("[手动通知] stepArrive 消息已发送: instId={}, stepId={}, count={}",
                    instId, stepId, userIds.size());
        } catch (Exception e) {
            log.warn("[手动通知] stepArrive 消息发送失败（不影响主流程）: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
    }

    // ====================================================================================
    // 私有工具方法
    // ====================================================================================

    /**
     * 从 variables 抽取前端传的 participants/sponsor。
     * <p>
     * 兼容性：
     * - sponsor：支持 String（逗号分隔）或 List 形式
     * - participants：支持 String（逗号分隔）或 List 形式
     * </p>
     */
    private void extractParticipantsFromVariables(Map<String, Object> variables,
                                                  List<String> sponsorUsers,
                                                  List<String> participantUsers) {
        if (variables == null) {
            return;
        }
        // sponsor（单个）—— 支持 String 和 List
        Object sponsor = variables.get("sponsor");
        if (sponsor instanceof String s && !s.isBlank()) {
            for (String u : s.split(",")) {
                if (!u.isBlank()) {
                    sponsorUsers.add(u.trim());
                }
            }
        } else if (sponsor instanceof List<?> sponsorList) {
            for (Object o : sponsorList) {
                if (o != null) {
                    String u = String.valueOf(o);
                    if (!u.isBlank()) {
                        sponsorUsers.add(u);
                    }
                }
            }
        }
        // participants（逗号分隔或数组形式）
        Object participants = variables.get("participants");
        if (participants instanceof String s && !s.isBlank()) {
            for (String u : s.split(",")) {
                if (!u.isBlank()) {
                    participantUsers.add(u.trim());
                }
            }
        } else if (participants instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    String u = String.valueOf(o);
                    if (!u.isBlank()) {
                        participantUsers.add(u);
                    }
                }
            }
        }
    }

    /**
     * 从 StepSetting 解析主办人 + 经办人。
     *
     * <p>PR #3 硬阻塞改造：
     * <ul>
     *   <li>v3 表查空不再静默 return → 改走 legacy 表兜底读 userConfig</li>
     *   <li>legacy 表无配置 / userConfig 为空 → 抛 STEP_HAS_NO_APPROVER（HTTP 400）</li>
     *   <li>userConfig 解析失败 → 同样抛错（不允许掩盖）</li>
     * </ul>
     */
private void resolveNextStepUsersFromSetting(String instId, InstInfoPO instInfo, String stepId,
                                                 String currentUserId, String starterId,
                                                 List<String> sponsorUsers, List<String> participantUsers) {
        // 原先传 instInfo.getProcId() 当 modelId，
        // 而 fe_wf_step_setting_legacy.model_id 存的是 fe_wf_model.id 的数字雪花 ID → 恒查 0 行。
        // 改用 modelid 列 + 实例版本，走三元组精确读取。
        String procId = instInfo != null ? instInfo.getProcId() : null;
        String stepModelId = instInfo != null ? instInfo.getModelid() : null;
        Integer stepProcVersion = instInfo != null
                ? ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId()) : null;
        if (stepModelId == null || stepModelId.isBlank() || stepProcVersion == null) {
            log.error("[提交后处理] 无法确定实例配置版本: instId={}, modelid={}, procId={}", instId, stepModelId, procId);
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instId, stepModelId, stepProcVersion, "实例既没有 modelid 列也没有可解析的 proc_id");
        }
        // PR #5 修复：v3 表已废弃，统一走 legacy；StepApproverResolver 在 step 无配置或 userConfig 为空时直接抛 STEP_HAS_NO_APPROVER
        String userConfigJson = stepApproverResolver.loadUserConfigJson(stepModelId, stepProcVersion, stepId);
        Map<String, Object> userConfig;
        try {
            userConfig = OBJECT_MAPPER.readValue(userConfigJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[提交后处理] userConfig 解析失败, 视为无审批人: stepId={}, err={}", stepId, e.getMessage());
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        if (userConfig == null || userConfig.isEmpty()) {
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }

        // 人员字段唯一契约（与步骤设置页 UserConfigPanel 保存结构一致）：
        // 主办人 sponsorUserGroup + sponsor，经办人 partnerUserGroup + participants
        resolveUserGroupList(userConfig.get("sponsorList"), "sponsorUserGroup", "sponsor",
                instInfo, stepId, currentUserId, starterId, sponsorUsers);

        // 解析 participantList
        resolveUserGroupList(userConfig.get("participantList"), "partnerUserGroup", "participants",
                instInfo, stepId, currentUserId, starterId, participantUsers);
    }

    /**
     * 解析 userGroupList 中的每一条（sponsorList / participantList 的元素）。
     * 人员项只有一套字段：userGroupKey 为用户组类型，userArrKey 为人员数组。
     * 全部用 instanceof 判断，无须 @SuppressWarnings。
     */
    private void resolveUserGroupList(Object groupListObj, String userGroupKey, String userArrKey,
                                      InstInfoPO instInfo, String stepId, String currentUserId,
                                      String starterId, List<String> outList) {
        // 改走统一解析：原实现只认 user 型 id 数组与 flowStarter，
        // 其余类型配置值（指定步骤 key/角色/职位/部门/表单字段/条件列表）全丢，解析恒空
        UserResolveContext ctx = UserResolveContext.builder()
                .instId(instInfo != null ? instInfo.getInstId() : null)
                .procId(instInfo != null ? instInfo.getProcId() : null)
                .stepId(stepId)
                .currentUserId(currentUserId)
                .starterId(starterId)
                .build();
        outList.addAll(stepUserConfigResolveService.resolveList(groupListObj, userGroupKey, userArrKey, ctx));
    }

    /**
     * 从 JSON 数组中提取 userId 列表（兼容多种数据形态）。
     * <ul>
     *   <li>{@code [{userId:"u1"}, {userId:"u2"}]} —— 标准形态</li>
     *   <li>{@code [{id:"u1"}, {id:"u2"}]} —— 兼容 id 字段</li>
     *   <li>{@code ["u1", "u2"]} —— 纯字符串数组</li>
     *   <li>{@code [123, 456]} —— 数字数组（按 toString 转）</li>
     * </ul>
     */
    private List<String> extractUserIds(Object userArr) {
        if (userArr == null) {
            return Collections.emptyList();
        }
        if (!(userArr instanceof List<?> arr)) {
            log.warn("[步骤附加操作] userList 不是数组: type={}", userArr.getClass().getSimpleName());
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Object o : arr) {
            if (o == null) {
                continue;
            }
            if (o instanceof Map<?, ?> m) {
                // 兼容 id（后端契约）和 userId（旧格式）
                Object uid = m.get("id");
                if (uid == null) {
                    uid = m.get("userId");
                }
                if (uid != null) {
                    String s = String.valueOf(uid);
                    if (!s.isBlank()) {
                        ids.add(s);
                    }
                }
            } else {
                // 字符串 / 数字 / 其它类型 → 全部走 toString
                String s = String.valueOf(o);
                if (!s.isBlank()) {
                    ids.add(s);
                }
            }
        }
        return ids;
    }

    /**
     * 从 StepSetting.user_config 读取抄送人列表（copyList）。
     * 全部用 instanceof 判断，无须 @SuppressWarnings。
     *
     * <p>copyList 解析时需要正确传入 currentUserId（处理人）和 starterId（发起人），
     * 用于 userGroup 中引用发起人/处理人的场景。</p>
     */
    public List<String> extractCcUsersFromSetting(InstInfoPO instInfo, String stepId,
                                                  String currentUserId) {
        try {
            // PR #5 修复：v3 表已废弃，统一走 legacy；userConfig 在 fe_wf_step_setting_legacy.user_config
            // 原传 instInfo.getProcId() 当 modelId（数字 ID 才匹配）→ 恒 0 行。
            String ccModelId = instInfo.getModelid();
            Integer ccProcVersion = ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId());
            if (ccModelId == null || ccModelId.isBlank() || ccProcVersion == null) {
                log.error("[提交后处理-抄送] 无法确定实例配置版本: instId={}, modelid={}, procId={}",
                        instInfo.getInstId(), ccModelId, instInfo.getProcId());
                throw WorkflowBusinessException.instanceVersionConfigMissing(
                        instInfo.getInstId(), ccModelId, ccProcVersion,
                        "实例既没有 modelid 列也没有可解析的 proc_id");
            }
            String userConfigJson = stepApproverResolver.loadUserConfigJson(ccModelId, ccProcVersion, stepId);
            Map<String, Object> userConfig = OBJECT_MAPPER.readValue(
                    userConfigJson, new TypeReference<Map<String, Object>>() {});
            Object copyListObj = userConfig.get("copyList");
            if (!(copyListObj instanceof List<?> copyList) || copyList.isEmpty()) {
                return Collections.emptyList();
            }
            // 防御：currentUserId 为 null 时降级为 starter（避免后续解析异常）
            String safeCurrentUserId = (currentUserId != null && !currentUserId.isBlank())
                    ? currentUserId : instInfo.getStarter();
            String safeStarterId = (instInfo.getStarter() != null && !instInfo.getStarter().isBlank())
                    ? instInfo.getStarter() : safeCurrentUserId;
            List<String> ccUserIds = new ArrayList<>();
            for (Object item : copyList) {
                if (!(item instanceof Map<?, ?> map)) {
                    continue;
                }
                // 后端契约：userGroup + userList
                String userGroup = strVal(map.get("userGroup"));
                Object copyArr = map.get("userList");
                // 兼容存量配置的历史字段名 copyUserGroup + copy。
                // 步骤设置页早期保存的 user_config 用的是 copyUserGroup/copy，只认新 key 会得到空抄送列表，
                // 表现为"该步骤明明配了抄送人，却没人收到抄送"。
                if (userGroup == null || userGroup.isBlank()) {
                    userGroup = strVal(map.get("copyUserGroup"));
                }
                if (copyArr == null) {
                    copyArr = map.get("copy");
                }
                // 归一化为 copyUserGroup/copy 后走统一解析，
                // 兼容存量 userGroup/userList 契约，且非 user 型配置值不再丢失
                @SuppressWarnings("unchecked")
                Map<String, Object> normalized = new HashMap<>((Map<String, Object>) map);
                normalized.put("copyUserGroup", userGroup);
                normalized.put("copy", copyArr);
                UserResolveContext ccCtx = UserResolveContext.builder()
                        .instId(instInfo.getInstId())
                        .procId(instInfo.getProcId())
                        .stepId(stepId)
                        .currentUserId(safeCurrentUserId)
                        .starterId(safeStarterId)
                        .build();
                ccUserIds.addAll(stepUserConfigResolveService.resolveItem(normalized, "copyUserGroup", "copy", ccCtx));
            }
            return ccUserIds.stream()
                    .filter(java.util.Objects::nonNull)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .toList();
        } catch (Exception e) {
            log.debug("[提交后处理] 解析 copyList 失败: stepId={}, err={}", stepId, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 从 variables 抽取 handleType。
     */
    private String extractHandleType(Map<String, Object> variables) {
        if (variables == null) {
            return null;
        }
        Object ht = variables.get("handleType");
        return ht != null ? String.valueOf(ht) : null;
    }

    /**
     * 应用 handleType 规则（1=指定人员 2=退回提交人 3=自动跳过 4=禁止提交 5=发给发起人）
     * <p>：'2'退回提交人=本次提交人（区别于'5'发起人）；
     * '4'禁止提交改为抛异常拦截——旧实现静默清空待办人会让流程流转后目标步骤无人办理。
     */
    private void applyHandleType(String handleType, String stepId, InstInfoPO instInfo,
                                  List<String> sponsorUsers, List<String> participantUsers,
                                  String userId, String starterId) {
        log.info("[提交后处理] handleType={}, instId={}", handleType,
                instInfo != null ? instInfo.getInstId() : null);
        switch (handleType) {
            case "1":
                // 指定人员：保持 sponsorUsers / participantUsers 已有值
                break;
            case "2":
                // 退回提交人：把待办人改为本次提交人
                sponsorUsers.clear();
                participantUsers.clear();
                if (userId != null && !userId.isBlank()) {
                    sponsorUsers.add(userId);
                    participantUsers.add(userId);
                }
                break;
            case "3":
                // 自动跳过：清空待办人（后续步骤由 Engine 处理）
                log.info("[提交后处理] handleType=3 自动跳过，不写下一步待办");
                sponsorUsers.clear();
                participantUsers.clear();
                break;
            case "4":
                // 禁止提交：拦截本次提交（含引擎推进整体回滚）
                throw WorkflowBusinessException.stepSubmitForbidden(stepId);
            case "5":
                // 发给发起人
                sponsorUsers.clear();
                participantUsers.clear();
                if (starterId != null && !starterId.isBlank()) {
                    sponsorUsers.add(starterId);
                    participantUsers.add(starterId);
                }
                break;
            default:
                log.warn("[提交后处理] 未知 handleType={}", handleType);
        }
    }

    /**
     * 找不到经办人时读步骤预设 handleType 兜底（未设置不走此逻辑）：
     * 1=指定人员(handleTypeUser) 2=退回提交人 4=不允许提交(拦截) 5=发给发起人。
     *
     * @return 是否兜底出办理人；'4' 直接抛异常拦截提交
     */
    private boolean applyPresetHandleTypeFallback(InstInfoPO instInfo, String stepId, String userId,
                                                  String starterId, List<String> sponsorUsers,
                                                  List<String> participantUsers) {
        String modelId = instInfo != null ? instInfo.getModelid() : null;
        Integer procVersion = instInfo != null
                ? ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId()) : null;
        if (modelId == null || modelId.isBlank() || procVersion == null) {
            return false;
        }
        Map<String, Object> config;
        try {
            String json = stepApproverResolver.loadUserConfigJson(modelId, procVersion, stepId);
            config = OBJECT_MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            // 无配置/解析失败：不走兜底，保持原拦截口径
            return false;
        }
        Object ht = config != null ? config.get("handleType") : null;
        String handleType = ht != null ? String.valueOf(ht) : null;
        if (handleType == null || handleType.isBlank()) {
            return false;
        }
        log.info("[提交后处理] 找不到经办人，按步骤预设 handleType={} 兜底: stepId={}", handleType, stepId);
        switch (handleType) {
            case "1":
                // 指定人员：配置 handleTypeUser 作为经办人
                participantUsers.addAll(extractUserIds(config.get("handleTypeUser")));
                break;
            case "2":
                if (userId != null && !userId.isBlank()) {
                    sponsorUsers.add(userId);
                    participantUsers.add(userId);
                }
                break;
            case "4":
                throw WorkflowBusinessException.stepSubmitForbidden(stepId);
            case "5":
                if (starterId != null && !starterId.isBlank()) {
                    sponsorUsers.add(starterId);
                    participantUsers.add(starterId);
                }
                break;
            default:
                return false;
        }
        return !participantUsers.isEmpty();
    }

    /**
     * 按版本隔离查 StepSetting（。
     * <p>
     * 查询优先级：
     * <ol>
     *   <li>根据 inst_id 查 fe_wf_inst_info 拿到启动时的 model_id（=proc_definition_db_id）+ proc_version；</li>
     *   <li>按 (model_id, proc_version, step_id) 三键精确查 step_setting；</li>
     *   <li>兜底：按 procId（已无意义，仅 legacy 兼容）查；</li>
     *   <li>兜底：按 procKey + 模型最新版本查。</li>
     * </ol>
     */
    private StepSetting selectStepSetting(String instId, String procId, String procKey, String stepId) {
        // PR #5 修复：v3 表已废弃（0 行），统一走 legacy 表（fe_wf_step_setting_legacy）。
        // 查 (model_id, proc_version, step_id) 三键：proc_version 从 inst_info 拿。
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            return null;
        }
        try {
            InstInfoPO inst = instInfoMapper.selectByInstId(instId);
            if (inst == null) return null;
            // modelId 用 procDefinitionDbId（Long），legacy.modelId 是 varchar(64) 兼容 Long.toString
            String modelId = inst.getProcDefinitionDbId() != null
                    ? String.valueOf(inst.getProcDefinitionDbId())
                    : (procId != null ? procId : (procKey != null ? procKey : null));
            Integer procVersion = inst.getProcVersion();
            if (modelId == null || procVersion == null) {
                log.debug("[selectStepSetting] inst_info 缺关键字段: instId={}, modelId={}, procVersion={}",
                        instId, modelId, procVersion);
                return null;
            }
            StepSetting po =
                    stepSettingLegacyRepository.findOne(modelId, procVersion, stepId)
                            .orElse(null);
            if (po != null) {
                log.debug("[selectStepSetting] 命中 legacy 表: instId={}, modelId={}, procVersion={}, stepId={}",
                        instId, modelId, procVersion, stepId);
            }
            return po;
        } catch (Exception e) {
            log.warn("[selectStepSetting] 查 legacy 表失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
            return null;
        }
    }

    /**
     * 计算下一步骤的 sortNo（基于已有步骤数 +1）。
     */
    private int getNextSortNo(String instId, String procId) {
        try {
            List<InstStepPO> existing = instStepMapper.selectByInstId(instId);
            return (existing == null ? 0 : existing.size()) + 1;
        } catch (Exception e) {
            return 1;
        }
    }

    /**
     * 把 sponsor + participant 拼接成"当前办理人"字符串（多用户逗号分隔）。
     */
    private String buildCurhandler(List<String> sponsorUsers, List<String> participantUsers) {
        Set<String> set = new LinkedHashSet<>();
        if (sponsorUsers != null) {
            set.addAll(sponsorUsers);
        }
        if (participantUsers != null) {
            set.addAll(participantUsers);
        }
        return String.join(",", set);
    }

    /**
     * 回填 fe_wf_inst_info 的 currentStepId/currentStepName/taskid。
     * 当没有下一步骤（流程已结束）时，不调用此方法或传 null 跳过，
     *   避免 status 被错误地覆盖为 RUNNING（应该保持流程已结束判定时的 3/9）。
     */
    private void updateInstInfoCurrentStep(String instId, String stepId, String stepName, String taskId) {
        // stepId 为 null 表示流程已结束，不更新 inst_info
        if (stepId == null || stepId.isBlank()) {
            log.info("[提交后处理] stepId 为空，跳过 inst_info 回填（流程可能已结束）: instId={}", instId);
            return;
        }
        try {
            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po == null) {
                return;
            }
            po.setCurrentStepId(stepId);
            po.setCurrentStepName(stepName);
            po.setTaskid(taskId);
            po.setStatus(INST_STATUS_RUNNING);
            po.setUpdateTime(LocalDateTime.now());
            instInfoMapper.updateById(po);
        } catch (Exception e) {
            log.warn("[提交后处理] 回填 inst_info 失败: instId={}, err={}", instId, e.getMessage());
        }
    }

    /**
     * 查询用户名（兜底为 userId 本身）。
     * <p>
     * 原实现是 Class.forName + SpringUtil.getBean + 反射调用 SysUserMapper，
     * 当 SysUserMapper 方法签名变化时会静默降级为返回 userId，且没有日志告警。
     * 现改为直接注入 SysUserMapper，类型安全 + 启动期校验。
     * </p>
     * <p>
     * 查询策略（避免冗余 SQL）：
     * ①如果 userId 是纯数字字符串 → 直接按 Long userId 查（避免对 BIGINT 列传字符串触发类型转换异常）；
     * ②如果 userId 是非数字字符串（如 loginName "admin"）→ 按 String userId 查；
     * ③查不到 → 降级为返回原 userId。
     * 这样兼容前端传 userId（数字）或 loginName（字符串）的两种场景。
     * </p>
     *
     * @param userId 登录账号或 userId（兼容两种入参）
     * @return 真实姓名/昵称；查不到则返回原值
     */
    private String lookupUserName(String userId) {
        if (userId == null || userId.isBlank()) {
            return userId;
        }
        try {
            SysUserPO user = lookupUserOnce(userId);
            if (user != null) {
                if (user.getNickName() != null && !user.getNickName().isBlank()) {
                    return user.getNickName();
                }
                if (user.getUserName() != null && !user.getUserName().isBlank()) {
                    return user.getUserName();
                }
            }
        } catch (Throwable t) {
            log.debug("[提交后处理] 查询用户名失败，回退 userId: userId={}, err={}", userId, t.getMessage());
        }
        return userId;
    }

    /**
     * 查询部门名（兜底为空串）。
     * <p>改为直接注入 SysUserMapper，类型安全。</p>
     */
    private String lookupDeptName(String userId) {
        if (userId == null || userId.isBlank()) {
            return "";
        }
        try {
            SysUserPO user = lookupUserOnce(userId);
            if (user != null && user.getDepartmentName() != null) {
                return user.getDepartmentName();
            }
        } catch (Throwable t) {
            log.debug("[提交后处理] 查询部门名失败，回退空串: userId={}, err={}", userId, t.getMessage());
        }
        return "";
    }

    /**
     * 单次查询：智能选择 userId 的类型，避免冗余 SQL。
     * <ul>
     *   <li>纯数字字符串（如 "123"）→ 用 {@code selectUserDetailById(Long)} 查</li>
     *   <li>非数字字符串（如 "admin"）→ 用 {@code selectUserDetailById(String)} 查</li>
     *   <li>数字字符串也 fallback 用 loginName 查（兼容 DB schema）</li>
     * </ul>
     */
    private SysUserPO lookupUserOnce(String userId) {
        Long userIdLong = parseLongSafe(userId);
        // 路径 A：userId 是纯数字 → 直接用 Long 查（避免向 BIGINT 列传字符串触发 DB 类型转换异常）
        if (userIdLong != null && userIdLong > 0) {
            SysUserPO user = safeSelectByUserIdAsLong(userIdLong);
            if (user != null) {
                return user;
            }
            // 数字 userId 未查到 → 兜底用 loginName 查一次
            return safeSelectByLoginName(userIdLong);
        }
        // 路径 B：userId 是非数字字符串（如 loginName "admin"）→ 按 String 查
        return safeSelectByUserId(userId);
    }

    /**
     * 安全地按 userId 字符串查询 —— 捕获"非数字 userId 传给 BIGINT 列"的数据库异常，降级为返回 null。
     * 旧实现里 selectByLoginName(Long) 传 -1L 是无效查询；本方法通过异常捕获避免无效查询。
     */
    private SysUserPO safeSelectByUserId(String userId) {
        try {
            return sysUserMapper.selectUserDetailById(userId);
        } catch (Throwable t) {
            // 数据库类型转换异常（userId 是非数字字符串，列是 BIGINT）—— 静默降级为 null
            log.debug("[提交后处理] selectUserDetailById(String) 类型转换降级: userId={}, err={}",
                    userId, t.getMessage());
            return null;
        }
    }

    /**
     * 按 Long userId 调用 String 参数版本（兼容 selectUserDetailById(String) 签名）。
     * DB driver 自动将 Long 转字符串。
     */
    private SysUserPO safeSelectByUserIdAsLong(Long userIdLong) {
        try {
            return sysUserMapper.selectUserDetailById(String.valueOf(userIdLong));
        } catch (Throwable t) {
            log.debug("[提交后处理] selectUserDetailById(Long) 降级: userId={}, err={}",
                    userIdLong, t.getMessage());
            return null;
        }
    }

    /**
     * 按 Long userId 查询（loginName）—— 异常同样静默降级。
     */
    private SysUserPO safeSelectByLoginName(Long userIdLong) {
        try {
            return sysUserMapper.selectByLoginName(userIdLong);
        } catch (Throwable t) {
            log.debug("[提交后处理] selectByLoginName 类型转换降级: userId={}, err={}",
                    userIdLong, t.getMessage());
            return null;
        }
    }

    /**
     * 安全地解析 Long。返回 null 表示输入不是有效数字（而非 -1L，避免误导调用方）。
     * 这样调用方可以用 if (userIdLong != null && userIdLong > 0) 明确判断。
     */
    private Long parseLongSafe(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static String strVal(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /**
     * 归一化 approvalResult 为字符串。
     * <ul>
     *   <li>Integer / int: 1=pass / 2=reject</li>
     *   <li>String: 直接返回（小写）</li>
     *   <li>其它: toString</li>
     *   <li>null: 返回 "pass"（默认）</li>
     * </ul>
     */
    private static String normalizeApprovalResult(Object approvalResult) {
        if (approvalResult == null) {
            return "pass";
        }
        if (approvalResult instanceof Integer i) {
            return i == 1 ? "pass" : "reject";
        }
        if (approvalResult instanceof Number n) {
            return n.intValue() == 1 ? "pass" : "reject";
        }
        String s = approvalResult.toString().toLowerCase();
        if (s.isBlank()) {
            return "pass";
        }
        // 兼容 "1" / "2" / "pass" / "reject"
        if ("1".equals(s) || "pass".equals(s) || "agree".equals(s) || "approved".equals(s)) {
            return "pass";
        }
        if ("2".equals(s) || "reject".equals(s) || "disagree".equals(s)) {
            return "reject";
        }
        return s;
    }

    // ====================================================================================
    // 内部 DTO
    // ====================================================================================

    /**
     * 初始化下一步骤的结果。
     */
    @lombok.Data
    @lombok.Builder
    public static class InitNextStepResult {
        private String nextStepId;
        private String nextStepName;
        private String nextTaskId;
        private List<String> sponsorUsers;
        private List<String> participantUsers;

        public static InitNextStepResult empty() {
            return InitNextStepResult.builder()
                    .nextStepId(null)
                    .nextStepName(null)
                    .nextTaskId(null)
                    .sponsorUsers(Collections.emptyList())
                    .participantUsers(Collections.emptyList())
                    .build();
        }
    }

    /**
     * 提交后处理的总结果。
     */
    @lombok.Data
    @lombok.Builder
    public static class SubmitPostResult {
        private String instId;
        private boolean processEnded;
        private String nextStepId;
        private String nextStepName;
        private int sponsorCount;
        private int participantCount;
        private int ccCount;

        public static SubmitPostResult empty() {
            return SubmitPostResult.builder()
                    .instId(null)
                    .processEnded(false)
                    .sponsorCount(0)
                    .participantCount(0)
                    .ccCount(0)
                    .build();
        }
    }
}
