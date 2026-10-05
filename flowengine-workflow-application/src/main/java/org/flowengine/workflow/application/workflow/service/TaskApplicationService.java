package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 任务应用服务 - 对应 flowsvc 的 StepController
 * 提供任务办理相关的完整服务
 */
@Service
@RequiredArgsConstructor
public class TaskApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskApplicationService.class);

    /**
     * 20260723-新增：taskId 纠错。
     * 当流程启动时未查到 Flowable 运行时任务（如启动异步/事件触发场景），会写"虚拟 taskId"到 step_sign_user。
     * 后续所有 Flowable API 调用（verify/complete/getNextSteps）需要真实 taskId。
     * 本方法从 step_sign_user 查到 instId，再从 Flowable 运行时表查到真实 taskId。
     *
     * @param taskId 可能为真实 ID（如 "abc123"）或虚拟格式（如 "Activity_xxx_uuid16"）
     * @param userId 可选，用于更精确的查询条件
     * @return 真实 Flowable taskId，若查不到则返回原始 taskId（让下游抛明确错误）
     */
    /**
     * 20260731-修复：fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
     *                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
     *                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
     * 20260731-修复：新增 guessedStepId 推断，支持虚拟 taskId（stepId_UUID）反查。
     */
    private String guessStepIdFromTaskId(String taskId) {
        if (taskId == null || taskId.isBlank()) return null;
        // 1. 虚拟格式 stepId_uuid16
        if (taskId.contains("_")) {
            int idx = taskId.indexOf('_');
            String head = taskId.substring(0, idx);
            if (head.startsWith("Activity_") || head.startsWith("Task_") || head.startsWith("UserTask_")) {
                return head;
            }
        }
        // 2. 真实 taskId 时，从 Flowable 拿 taskDefinitionKey
        try {
            org.flowable.task.api.Task t = flowableEngineService.getTaskById(taskId);
            if (t != null) {
                return t.getTaskDefinitionKey();
            }
            org.flowable.task.api.history.HistoricTaskInstance ht = flowableEngineService.getHistoricTaskById(taskId);
            if (ht != null) {
                return ht.getTaskDefinitionKey();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String resolveRealTaskId(String taskId, String userId) {
        if (taskId == null || taskId.isBlank()) {
            return taskId;
        }
        // 先尝试直接查 Flowable（真实 taskId 走此分支，无额外开销）
        try {
            org.flowable.task.api.Task realTask = flowableEngineService.getTaskById(taskId);
            if (realTask != null) {
                return taskId; // 真实 taskId，直接使用
            }
        } catch (Exception ignored) {
            // 查不到继续走虚拟逻辑
        }
        // taskId 查不到 → 可能是虚拟格式（stepId_UUID16），或历史脏数据已经被回填到真实 taskId 后又被前端
        //              用旧虚拟 taskId 调用进来。先尝试按"虚拟格式 = stepId_xxx"反查 step_sign_user，
        //              再尝试按 instId 纠错。
        log.debug("[taskId纠错] taskId={} 查不到真实任务，尝试从 step_sign_user 推断 instId", taskId);

        // 辅助1：从 taskId 字符串里提取 stepId（虚拟格式为 stepId_uuid16，按 '_' 切，前半段即为 stepId）
        String guessedStepId = null;
        if (taskId.contains("_")) {
            int idx = taskId.indexOf('_');
            String head = taskId.substring(0, idx);
            // 仅当 head 不含数字、看起来像 BPMN id（Activity_xxx）时才视为虚拟格式
            if (head.startsWith("Activity_") || head.startsWith("Task_") || head.startsWith("UserTask_")) {
                guessedStepId = head;
            }
        }

        String instId = null;

        // 辅助2：用 taskId 精确查 step_sign_user
        try {
            StepSignUserPO signUser = stepSignUserMapper.selectByTaskId(taskId);
            if (signUser != null && signUser.getInstid() != null) {
                instId = signUser.getInstid();
            }
        } catch (Exception e) {
            log.debug("[taskId纠错] selectByTaskId({}) 异常: {}", taskId, e.getMessage());
        }

        // 辅助3：用 guessedStepId 兜底查 step_sign_user（处理 step_sign_user.task_id 已被回填为真 taskId 的情况）
        if (instId == null && guessedStepId != null) {
            try {
                List<StepSignUserPO> rows = stepSignUserMapper.selectByStepId(guessedStepId);
                if (rows != null && !rows.isEmpty()) {
                    instId = rows.get(0).getInstid();
                    log.debug("[taskId纠错] 按 guessedStepId={} 命中 step_sign_user，instId={}", guessedStepId, instId);
                }
            } catch (Exception e) {
                log.debug("[taskId纠错] selectByStepId({}) 异常: {}", guessedStepId, e.getMessage());
            }
        }

        if (instId == null) {
            log.debug("[taskId纠错] 找不到 instId, 返回原始值: taskId={}", taskId);
            return taskId;
        }

        // 20260731-修复：fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
        //                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
        //                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
        String realProcInstId = null;
        try {
            realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
        } catch (Exception e) {
            log.warn("[taskId纠错] findProcInstIdByBusinessKey({}) 异常: {}", instId, e.getMessage());
        }
        if (realProcInstId == null || realProcInstId.isBlank()) {
            realProcInstId = instId;
        }

        // 用真实 procInstId 找 active task；优先按 guessedStepId 匹配，否则取第一个
        try {
            List<org.flowable.task.api.Task> tasks =
                    flowableEngineService.listActiveTasksByInstanceId(realProcInstId);
            if (tasks != null && !tasks.isEmpty()) {
                org.flowable.task.api.Task picked = null;
                if (guessedStepId != null) {
                    for (org.flowable.task.api.Task t : tasks) {
                        if (guessedStepId.equals(t.getTaskDefinitionKey())) {
                            picked = t;
                            break;
                        }
                    }
                }
                if (picked == null) picked = tasks.get(0);
                String realId = picked.getId();
                log.info("[taskId纠错] 虚拟taskId={} → 真实taskId={}（instId={}, realProcInstId={}, stepKey={}）",
                        taskId, realId, instId, realProcInstId, picked.getTaskDefinitionKey());
                return realId;
            }
        } catch (Exception e) {
            log.warn("[taskId纠错] listActiveTasksByInstanceId({}) 异常: {}", realProcInstId, e.getMessage());
        }

        log.warn("[taskId纠错] 无法找到真实 taskId（realProcInstId={} 无 active task）：taskId={}", realProcInstId, taskId);
        return taskId; // 查不到就返回原始，让下游抛明确错误
    }

    private final FlowableEngineService flowableEngineService;
    private final StepSignUserMapper stepSignUserMapper;
    private final OpinionMapper opinionMapper;
    private final TempSignUserMapper tempSignUserMapper;
    private final ForwardRecordMapper forwardRecordMapper;
    private final TaskService taskService;
    private final SysUserMapper sysUserMapper;
    private final InstInfoMapper instInfoMapper;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper instStepMapper;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final StepOperationConfigApplicationServiceImpl stepOperationConfigService;
    private final WorkflowStatsCounterService statsCounterService;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;
    private final NextStepUserService nextStepUserService;
    private final ObjectMapper objectMapper;
    private final IdempotentService idempotentService;
    /**
         * 提交后流程处理器（对齐 fc SubmitProcessComponent.submitProcess 后的所有动作）。
     * 直接注入，比 SpringUtil.getBean 更稳健（启动期校验，启动失败立即暴露）。
     * 经核对无循环依赖（SubmitPostProcessService 不依赖本类）。
     */
    private final SubmitPostProcessService submitPostProcessService;
    /**
     * 20260731-新增：流程提交后快照服务（写入 fe_wf_submit_snapshot 表）。
     */
    private final SubmitSnapshotService submitSnapshotService;

    /**
     * 获取我的待办任务
     * <p>
     * 20260723-修复：userId 为空（前端没传 / 没登录态）时，从 SaToken 安全上下文兜底取当前登录用户，
     * 避免 {@code stepSignUserMapper.selectByUserId(null)} 在 PostgreSQL 下
     * 走 {@code WHERE user_id = NULL} 永远返回空集，导致「待我审批」Tab 始终显示 0 条。
     * <p>
     * 取不到登录态时再返回空列表（与前端异常兜底一致）。
     */
    public List<TaskVO> getMyTasks(String userId) {
        String resolvedUserId = resolveCurrentUserId(userId);
        log.info("获取待办任务: userId={} (resolved={})", userId, resolvedUserId);
        List<StepSignUserPO> list = stepSignUserMapper.selectByUserId(resolvedUserId);
        return enrichTasks(list);
    }

    /**
     * 20260723-新增：从入参 userId / SaToken 安全上下文 / LoginHelper 三段兜底解析出当前登录用户 ID。
     * <ul>
     *   <li>入参 userId 非空：直接返回入参</li>
     *   <li>否则从 SaToken 上下文取，失败再退到 LoginHelper</li>
     *   <li>都拿不到 → 返回 null（调用方按业务需要返回空集）</li>
     * </ul>
     */
    private String resolveCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            // SaToken 优先
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            if (loginId != null) {
                return String.valueOf(loginId);
            }
        } catch (Exception ignore) {
            // SaToken 上下文可能未初始化，继续尝试 LoginHelper
        }
        try {
            // RuoYi 的 LoginHelper 兜底
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // 取不到也不抛，避免影响主流程
        }
        return null;
    }

    /**
     * 获取任务详情
     */
    public TaskVO getTaskDetail(String taskId) {
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }
        return convertToVO(task);
    }

    /**
     * 签收任务（从候选池领取）
     */
    @Transactional(rollbackFor = Exception.class)
    public void claimTask(String taskId, String userId) {
        log.info("签收任务: taskId={}, userId={}", taskId, userId);
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在");
        }
        if (task.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("该任务已分配给您");
        }
        
        String procKey = task.getProcKey();
        
        flowableEngineService.claimTask(taskId, userId);
        
        // 更新统计计数器：签收任务，待办+1
        statsCounterService.onTaskAssigned(userId, procKey);
    }

    /**
     * 完成任务/提交审批
     *
     * <p>对齐旧流程 oa-jees…的 SubmitProcessComponent.submitProcess，主要扩展：
     * <ul>
     *   <li>调用 Flowable completeTask 完成任务</li>
     *   <li>调用 SubmitPostProcessService 写下一步骤 step_sign_user（待办）</li>
     *   <li>检测流程是否结束，更新 inst_info.status=3</li>
     *   <li>触发抄送 + 写操作日志 + 触发步骤附加操作</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public void completeTask(String taskId, TaskActionDTO dto) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("task:complete");
        traceContext.setUserId(dto.getUserId());

        try {
            log.info("完成任务: taskId={}, action={}",
                    taskId, dto.getActionType());

            // 20260731-新增：根据 dto.actionType 路由到不同分支
            //   - "reject"：驳回（按 rejectMode 分流到"上一步"/"指定步"）
            //   - "free"  ：自由提交（动作同 next，仅是 selectedStep 来自不同来源）
            //   - "next"  / 空：原"通过提交到下一步"主流程
            String actionType = dto.getActionType();
            if ("reject".equalsIgnoreCase(actionType)) {
                handleRejectRoute(taskId, dto);
                return;
            }
            // free 与 next 走同一个 completeTask 主流程（区别仅是 selectedStep 来源，
            // 已经在后端解析时按 outgoing / 全量 UserTask 不同入口完成，
            // 这里到 completeTask 时只要 nextStepId 即可）

            // 提交前校验（办理人强校验）
            verifyBeforeSubmit(taskId, dto);

            // 获取任务信息（用于更新计数器）
            // 开发时间：2026-09-11 — 操作人优先取登录态，避免客户端伪造 userId
            StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
            String loginUserId = resolveLoginUserId();
            String userId = loginUserId != null ? loginUserId
                    : (dto.getUserId() != null ? dto.getUserId()
                    : (task != null ? task.getUserId() : null));
            if (loginUserId != null) {
                dto.setUserId(loginUserId);
            }
            String procKey = task != null ? task.getProcKey() : null;

            Map<String, Object> variables = dto.getVariables();
            if (variables == null) {
                variables = new HashMap<>();
            }
            if (dto.getApprovalResult() != null) {
                variables.put("approvalResult", dto.getApprovalResult());
            }
            if (dto.getOpinion() != null) {
                variables.put("opinion", dto.getOpinion());
            }
            // 透传前端传的 participants/sponsor/handleType 给后处理器
            if (dto.getParticipants() != null) {
                variables.put("participants", dto.getParticipants());
            }
            if (dto.getSponsor() != null) {
                variables.put("sponsor", dto.getSponsor());
            }
            if (dto.getHandleType() != null) {
                variables.put("handleType", dto.getHandleType());
            }

            // 1) Flowable 完成任务
            flowableEngineService.completeTask(taskId, variables);

            // 1.5) ★ 核心修复：将当前用户的 step_sign_user 标记为"已办"（deal_status = 1）
            // 对齐旧流程 SubmitProcessComponent.submitProcess 中 updateOaStepSignUserForFinish 的逻辑。
            // 若不更新：待我审批列表仍有该任务、已办列表查不到、用户可重复处理。
            // 注意：必须先更新为已办，再调用 SubmitPostProcessService（后者会查询待办状态做幂等判断）。
            // 开发时间：2026-09-11 — 待办状态更新失败必须抛出，禁止与引擎状态不一致后静默成功
            if (task != null && userId != null) {
                try {
                    int updated = stepSignUserMapper.updateByTaskIdAndUserId(taskId, userId, 1);
                    if (updated > 0) {
                        log.info("[完成任务] 更新待办状态为已办: taskId={}, userId={}", taskId, userId);
                    }
                } catch (Exception e) {
                    log.error("[完成任务] 更新待办状态失败: taskId={}, userId={}, err={}",
                            taskId, userId, e.getMessage(), e);
                    throw new WorkflowBusinessException("完成任务失败：更新待办状态异常 — " + e.getMessage());
                }
            }

            // 20260731-新增：★★★ 把当前步骤的 deal_time 写入 fe_wf_inst_step
            //   旧版代码完全没写，导致步骤条永远停在"申请"。
            //   必须在 initNextStepSignUser 之前完成，否则新步骤会先创建、老步骤还是空的。
            //
            // 20260731-根因说明：完整的"提交后处理"必须 atomic 地更新以下 6 张表：
            //   1. fe_wf_step_sign_user  → deal_status=1（已完成，已在 1.5 步做）
            //   2. fe_wf_inst_step       → deal_time=now（当前步骤流转，本步做）
            //   3. fe_wf_inst_info       → current_step_name=下一步（initNextStepSignUser 内部做）
            //   4. fe_wf_opinion         → 审批意见（fetchAddOpinion 写）
            //   5. fe_wf_operate_log     → 操作日志（fetchAddInstOperateLog 写）
            //   6. fe_wf_inst_step（下一步）→ 初始化新步骤（initNextStepSignUser 内部做）
            //
            //   旧版本（oa-jeesite 迁移过来）只做了 1/3/4/5，漏掉了 2。这会导致步骤条永远停在"申请"。
            //   后续会有人接手同样问题，所以这里提供一个工具方法 + 注释，方便后人维护。
            String currentInstId = task != null ? task.getInstid() : null;
            if (task != null && userId != null && currentInstId != null && task.getStepid() != null) {
                try {
                    int updated = instStepMapper.updateDealTime(currentInstId, task.getStepid(), userId);
                    if (updated > 0) {
                        log.info("[完成任务] 更新当前步骤 deal_time 成功: instId={}, stepId={}, userId={}",
                                currentInstId, task.getStepid(), userId);
                    } else {
                        // 20260731-健壮性：updateDealTime 返回 0 有两种情况：
                        //   1) inst_step 已有 deal_time（已处理过，幂等 OK）
                        //   2) inst_step 完全没有该步骤记录（历史脏数据）
                        // 用 selectByInstIdAndStepId 区分。
                        org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO existing =
                                instStepMapper.selectByInstIdAndStepId(currentInstId, task.getStepid());
                        if (existing == null) {
                            log.warn("[完成任务] inst_step 缺少该步骤，主动插入: instId={}, stepId={}, userId={}",
                                    currentInstId, task.getStepid(), userId);
                            org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO insPo =
                                    new org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO();
                            insPo.setStepInstanceId(java.util.UUID.randomUUID().toString().replace("-", ""));
                            insPo.setInstId(currentInstId);
                            insPo.setProcId(task.getProcKey());
                            insPo.setStepId(task.getStepid());
                            insPo.setStepName(task.getStepid()); // 步骤名取不到时用 stepId 兜底
                            insPo.setSortNo(1);
                            insPo.setReceiveTime(java.time.LocalDateTime.now());
                            insPo.setDealTime(java.time.LocalDateTime.now());
                            insPo.setDealUser(userId);
                            insPo.setDelFlag(0);
                            instStepMapper.insertIfAbsent(insPo);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[完成任务] 更新当前步骤 deal_time 失败（不影响主流程）: instId={}, stepId={}, err={}",
                            currentInstId, task.getStepid(), e.getMessage());
                }
            }

            // 2) 更新统计计数器：任务完成，待办-1，已办+1
            if (userId != null) {
                statsCounterService.onTaskCompleted(userId, procKey);
            }

            // 3) 记录审批通过指标
            flowMetrics.recordApprove(procKey, task != null ? task.getStepid() : null);

            // 4) ★ 提交后流程处理（写下一步骤 step_sign_user + 抄送 + 操作日志 + 流程结束判定）
            //    对齐旧流程 SubmitProcessComponent.submitProcess 在 complete 之后的所有动作。
            // 开发时间：2026-09-11 — 关键后处理失败必须对调用方可见，禁止静默成功
            try {
                submitPostProcessService.processAfterSubmit(
                        taskId,
                        userId,
                        dto.getOpinion(),
                        dto.getApprovalResult(),
                        variables);
            } catch (WorkflowBusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("[TaskApplicationService] 提交后处理异常: taskId={}, err={}",
                        taskId, e.getMessage(), e);
                throw new WorkflowBusinessException("提交后处理失败: " + e.getMessage());
            }

            // 20260731-新增：主流程成功后立即采集快照（在主事务内，确保数据可见）
            //   快照表本身用 REQUIRES_NEW，主事务回滚也不影响快照落地。
            try {
                String snapInstId = currentInstId;
                String snapStepId = task != null ? task.getStepid() : null;
                String snapAction = dto.getActionType() != null ? dto.getActionType() : "next";
                submitSnapshotService.captureSnapshot(snapInstId, taskId, snapStepId, userId, snapAction);
            } catch (Exception e) {
                log.warn("[TaskApplicationService] 快照采集异常（不影响主流程）: taskId={}, err={}", taskId, e.getMessage());
            }
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
            flowMetrics.recordApproveDuration(
                    task != null ? task.getProcKey() : null,
                    task != null ? task.getStepid() : null,
                    duration
            );
            log.debug("完成任务完成: taskId={}, duration={}ms", taskId, duration);
        }
    }

    /**
     * 20260731-新增：根据 dto.rejectMode 路由到对应驳回实现。
     * <ul>
     *   <li>source  → rejectTask（退回上一步）</li>
     *   <li>target  → rejectTaskToStep（退回指定步，需 dto.nextStepId 作为目标 stepId）</li>
     * </ul>
     * <p>
     * 两个 reject* 方法内部已做了：
     * <ul>
     *   <li>fe_wf_step_sign_user 状态更新</li>
     *   <li>fe_wf_opinion 意见记录</li>
     *   <li>统计计数器</li>
     *   <li>Flowable rejectToPreviousStep / rejectTask 调用</li>
     * </ul>
     * 这里只负责分发。
     */
    private void handleRejectRoute(String taskId, TaskActionDTO dto) {
        String mode = dto.getRejectMode();
        if (mode == null || mode.isBlank()) {
            // 没有传 rejectMode 默认按"上一步"
            mode = "source";
        }
        String opinion = dto.getOpinion();
        String userId = dto.getUserId();
        if ("target".equalsIgnoreCase(mode)) {
            String targetStepId = dto.getNextStepId();
            if (targetStepId == null || targetStepId.isBlank()) {
                throw new WorkflowBusinessException("退回指定步必须传入 nextStepId 作为目标步骤");
            }
            log.info("[completeTask→rejectRoute] 退回指定步: taskId={}, targetStepId={}, userId={}",
                    taskId, targetStepId, userId);
            rejectTaskToStep(taskId, targetStepId, opinion, userId);
            return;
        }
        // source 或未指定：退回上一步
        log.info("[completeTask→rejectRoute] 退回上一步: taskId={}, userId={}", taskId, userId);
        rejectTask(taskId, opinion, userId);
    }

    /**
     * 提交前校验。对齐旧流程 SubmitProcessComponent.submitProcessVerify。
     *
     * <p>校验项：
     * <ul>
     *   <li>taskId 不能为空</li>
     *   <li>任务必须存在</li>
     *   <li>当前登录用户必须是办理人 / 临时会签人 / 待办签收人（开发时间：2026-09-11 改为强校验）</li>
     * </ul>
     *
     * @throws WorkflowBusinessException 校验失败
     */
    private void verifyBeforeSubmit(String taskId, TaskActionDTO dto) {
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("taskId 不能为空");
        }
        String loginUserId = resolveLoginUserId();
        String operatorId = loginUserId != null ? loginUserId
                : (dto != null ? dto.getUserId() : null);
        // 20260723-新增：虚拟 taskId 纠错（由 BPMN fallback 生成的 taskId 无法直接用于 Flowable API）
        String realTaskId = resolveRealTaskId(taskId, operatorId);
        try {
            org.flowable.task.api.Task t = flowableEngineService.getTaskById(realTaskId);
            if (t == null) {
                throw new WorkflowBusinessException("任务不存在或已完成: " + taskId);
            }
            if (operatorId == null || operatorId.isBlank()) {
                throw new WorkflowBusinessException("无法识别当前操作人，禁止提交");
            }
            if (!isAuthorizedTaskHandler(realTaskId, operatorId, t.getAssignee())) {
                log.warn("[TaskApplicationService] 越权提交拦截: operator={}, taskId={}, assignee={}",
                        operatorId, taskId, t.getAssignee());
                throw new WorkflowBusinessException("无权提交该任务：当前用户不是办理人");
            }
        } catch (WorkflowBusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[TaskApplicationService] 提交前校验异常: taskId={}, err={}", taskId, e.getMessage(), e);
            throw new WorkflowBusinessException("提交前校验失败: " + e.getMessage());
        }

        // ============ 20260803-修复：严格校验目标步骤必须实际选择主办人或经办人 ============
        // 【产品规则】任何提交动作（下一步 / 退回 / 自由提交）的目标步骤，
        // 主办人 + 经办人 合并后必须至少有一个可办理人。这是最后兜底，
        // 即使前端校验被绕过（接口调用方绕过 UI），后端也要拦住。
        //   - 流程结束（end）→ 跳过此校验；
        //   - sponsor、participants、targetUserId 都为空 → 抛 WorkflowBusinessException；
        //   - 抄送（ccUserIds）不在"必须有办理人"范围。
        if (dto == null || dto.getNextStepId() == null || dto.getNextStepId().isBlank()
                || "end".equalsIgnoreCase(dto.getNextStepId())) {
            return; // 流程结束无需校验
        }
        boolean hasSponsor = dto.getSponsor() != null && !dto.getSponsor().isBlank();
        boolean hasParticipants = dto.getParticipants() != null && !dto.getParticipants().isBlank();
        // 20260803-修复：兼容外部接口使用 targetUserId 字段的场景
        boolean hasTargetUserId = dto.getTargetUserId() != null && !dto.getTargetUserId().isBlank();
        if (!hasSponsor && !hasParticipants && !hasTargetUserId) {
            log.warn("[TaskApplicationService] 提交拦截：目标步骤 {} 主办人、经办人、目标用户均为空，taskId={}",
                    dto.getNextStepId(), taskId);
            throw new WorkflowBusinessException("下一步用户为空不能提交，请设置办理人员");
        }
    }

    /**
     * 仅从登录态解析用户 ID（不信任入参）。
     * 开发时间：2026-09-11
     */
    private String resolveLoginUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            if (loginId != null) {
                return normalizeUserId(String.valueOf(loginId));
            }
        } catch (Exception ignore) {
            // continue
        }
        try {
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // continue
        }
        return null;
    }

    /**
     * 是否允许办理任务：Flowable assignee、step_sign_user 待办人或临时会签人。
     */
    private boolean isAuthorizedTaskHandler(String taskId, String operatorId, String assignee) {
        String op = normalizeUserId(operatorId);
        if (op == null || op.isBlank()) {
            return false;
        }
        if (assignee != null && !assignee.isBlank() && op.equals(normalizeUserId(assignee))) {
            return true;
        }
        try {
            StepSignUserPO sign = stepSignUserMapper.selectByTaskId(taskId);
            if (sign != null && sign.getUserId() != null
                    && op.equals(normalizeUserId(sign.getUserId()))
                    && (sign.getDealStatus() == null || sign.getDealStatus() == 0)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查 step_sign_user 失败: taskId={}, err={}", taskId, e.getMessage());
        }
        try {
            if (tempSignUserMapper.isTempSignUser(op, taskId)
                    || tempSignUserMapper.isTempSignUser(operatorId, taskId)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查临时会签失败: taskId={}, err={}", taskId, e.getMessage());
        }
        return false;
    }

    private static String normalizeUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return userId;
        }
        String pure = userId.trim();
        int idx = pure.lastIndexOf(':');
        if (idx >= 0 && idx < pure.length() - 1) {
            pure = pure.substring(idx + 1);
        }
        return pure;
    }

    /**
     * 填充意见操作人真实列（login_name / user_name / approver）。
     * 开发时间：2026-09-11
     */
    private void fillOpinionOperator(OpinionPO opinion, String preferredUserId) {
        if (opinion.getOpinionId() == null || opinion.getOpinionId().isBlank()) {
            opinion.setOpinionId(null); // 触发 PO 内 UUID 兜底
        }
        String uid = resolveLoginUserId();
        if (uid == null || uid.isBlank()) {
            uid = preferredUserId != null ? normalizeUserId(preferredUserId) : null;
        }
        if (uid == null || uid.isBlank()) {
            return;
        }
        String name = getUserNameById(uid);
        opinion.setUserId(uid);
        opinion.setLoginName(uid);
        opinion.setApprover(uid);
        opinion.setUserName(name);
        opinion.setApproverName(name);
    }

    /**
     * 委托任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void delegateTask(String taskId, String targetUserId, String userId) {
        log.info("委托任务: taskId={}, targetUserId={}, userId={}",
                taskId, targetUserId, userId);
        
        // 获取任务信息（用于获取procKey）
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        String procKey = task != null ? task.getProcKey() : null;
        
        flowableEngineService.delegateTask(taskId, targetUserId);
        
        // 更新统计计数器：原用户待办-1，新用户待办+1
        statsCounterService.onTaskTransferred(userId, targetUserId, procKey);
    }

    /**
     * 驳回任务 - 将任务驳回到上一步骤
     * 对应 flowsvc 的驳回功能
     *
     * @param taskId 当前任务ID
     * @param opinion 驳回意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(String taskId, String opinion, String userId) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("task:reject");
        traceContext.setUserId(userId);

        try {
            log.info("驳回任务: taskId={}, opinion={}, userId={}", taskId, opinion, userId);

            // 验证任务存在
            StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
            if (task == null) {
                throw new WorkflowBusinessException("任务不存在: " + taskId);
            }

            // 获取发起人ID和流程Key（用于更新计数器）
            String starterUserId = task.getUserId();
            String procKey = task.getProcKey();

            // 调用引擎层驳回
            flowableEngineService.rejectToPreviousStep(taskId, opinion);

            // 记录驳回意见
            OpinionPO opinionRecord = new OpinionPO();
            opinionRecord.setStepId(task.getStepid());
            opinionRecord.setInstId(task.getInstid());
            opinionRecord.setUserId(userId);
            opinionRecord.setContent(opinion);
            opinionRecord.setOpinionTypeStr("reject");
            opinionRecord.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insert(opinionRecord);

            // 20260801-新增：写驳回操作日志到 fe_wf_operate_log（之前一直漏写，导致日志面板看不到驳回记录）
            try {
                ProcessOperateLogPO logPO = new ProcessOperateLogPO();
                logPO.setId(IdWorker.getId());
                logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
                logPO.setProcessInstanceId(task.getInstid());
                logPO.setStepInstanceId(task.getStepid());
                logPO.setTaskId(taskId);
                logPO.setOperator(userId != null ? userId : "unknown");
                logPO.setAction("REJECT");
                logPO.setOperateType("REJECT");
                logPO.setComment("驳回：" + (opinion != null ? opinion : ""));
                logPO.setApprovalResult("2");
                logPO.setOperateTime(LocalDateTime.now());
                logPO.setDelFlag(0);
                processOperateLogMapper.insertSafe(logPO);
            } catch (Exception e) {
                // 操作日志属审计旁路：写失败不影响驳回本身的业务结果，但必须留痕以便事后追溯
                log.warn("[rejectTask] 操作日志写入失败: taskId={}, err={}", taskId, e.getMessage());
            }

            // 更新统计计数器：任务退回，发起人待办+1
            statsCounterService.onTaskReturned(starterUserId, procKey);

            // 记录驳回指标
            flowMetrics.recordReject(procKey, task.getStepid());

            log.info("驳回任务成功: taskId={}", taskId);
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            log.debug("驳回任务完成: taskId={}, duration={}ms", taskId, duration);
        }
    }

    /**
     * 驳回任务到指定节点
     *
     * @param taskId 当前任务ID
     * @param targetStepId 目标步骤ID
     * @param opinion 驳回意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectTaskToStep(String taskId, String targetStepId, String opinion, String userId) {
        log.info("驳回到指定步骤: taskId={}, targetStepId={}, opinion={}, userId={}",
                taskId, targetStepId, opinion, userId);

        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取发起人ID和流程Key
        String starterUserId = task.getUserId();
        String procKey = task.getProcKey();

        // 执行驳回到指定步骤
        flowableEngineService.rejectTask(taskId, targetStepId, opinion);

        // 记录驳回意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion);
        opinionRecord.setOpinionTypeStr("reject");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        // 更新统计计数器：任务退回，发起人待办+1
        statsCounterService.onTaskReturned(starterUserId, procKey);

        log.info("驳回到指定步骤成功: taskId={}, targetStepId={}", taskId, targetStepId);
    }

    /**
     * 获取可驳回的步骤列表
     *
     * @param taskId 当前任务ID
     * @return 可驳回的节点列表
     */
    /**
     * 20260731-修复：获取可驳回的步骤列表（真正实现）。
     * <p>
     * 修复点：
     *   - 旧实现仅返回空列表，前端"驳回指定步"功能不可用。
     *   - 新实现委托给 FlowableEngineService.getRejectableSteps，
     *     解析 act_hi_actinst 中已完成的 userTask 节点（按时间去重）。
     * <p>
     * 返回 Map 列表是为了与旧的兼容签名一致；前端 StepSelector 在切换
     * "退回 → 退回指定步" 视图时会按这个结构渲染。
     *
     * @param taskId 当前任务ID（已兼容 Activity key 污染）
     * @return 可驳回的历史步骤列表
     */
    public List<Map<String, Object>> getRejectableSteps(String taskId) {
        log.info("获取可驳回步骤: taskId={}", taskId);
        try {
            return flowableEngineService.getRejectableSteps(resolveRealTaskId(taskId, null));
        } catch (Exception e) {
            log.error("[getRejectableSteps] 调用底层失败: taskId={}, err={}", taskId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 20260731-新增：取"退回上一步"的唯一候选步骤（来源步骤）。
     * <p>
     * - 由 FlowableEngineService.getPreviousSourceStep 实现，
     *   如果当前任务是流程第一步（无来源步骤），返回 null，前端应提示"没有上一步"。
     * - 任务不存在时底层会抛 FlowableObjectNotFoundException，让全局异常处理器返回 4xx，
     *   不要被吞掉成"没有上一步"（否则用户得不到准确错误）。
     * - 这里做一次额外包装，纠错真实 taskId。
     *
     * @param taskId 当前任务ID
     * @return 上一步信息（单条 Map）；若无返回 null
     */
    public Map<String, Object> getPreviousSourceStep(String taskId) {
        log.info("获取上一步（退回上一步）: taskId={}", taskId);
        return flowableEngineService.getPreviousSourceStep(resolveRealTaskId(taskId, null));
    }

    /**
     * 20260731-新增：取"自由提交"步骤列表——流程定义中所有 UserTask。
     * <p>
     * 包装 getAllUserTasksOfProcess，纠错真实 taskId 后委托给底层。
     * 排除 startEvent / endEvent / gateway / serviceTask 等非 userTask 节点。
     *
     * @param taskId 当前任务ID
     * @return 全部 UserTask 列表
     */
    public List<Map<String, Object>> getAllSubmitableSteps(String taskId) {
        log.info("获取自由提交候选步骤: taskId={}", taskId);
        try {
            String resolvedTaskId = resolveRealTaskId(taskId, null);

            // 1. 获取基础任务信息
            // 20260803-修复：必须用 resolvedTaskId 而不是原始 taskId。
            // 理由：resolveRealTaskId 内部会按"Flowable 直查 → step_sign_user 精确查 →
            //       guessedStepId 反查 → procInstId 反查"逐步纠错，确保返回的
            //       resolvedTaskId 在 step_sign_user / Flowable 引擎里都能命中。
            //       原始 taskId 是虚拟格式（Activity_xxx_uuid16）或脏数据时，
            //       直接 selectByTaskId(taskId) 会查不到，所以必须用 resolvedTaskId。
            //       （这是与 getNextSteps L1390 保持一致的关键修复。）
            StepSignUserPO task = stepSignUserMapper.selectByTaskId(resolvedTaskId);
            if (task == null) {
                // resolvedTaskId 都查不到 → 任务确实不存在或已结束。
                // 不再用原始 taskId 重查，因为 resolveRealTaskId 已经把 taskId
                //   作为内部"按精确查 step_sign_user"的输入查过一次了（L141-147），
                //   查不到就意味着 step_sign_user 里也没有 taskId 这条记录，再查无意义。
                log.warn("任务不存在: taskId={}, resolvedTaskId={}", taskId, resolvedTaskId);
                return Collections.emptyList();
            }

            // 2. 获取流程所有 UserTask（只含基本信息）
            List<Map<String, Object>> baseUserTasks = flowableEngineService.getAllUserTasksOfProcess(resolvedTaskId);
            if (baseUserTasks == null || baseUserTasks.isEmpty()) {
                return Collections.emptyList();
            }

            // 3. 获取用户解析服务（fe_wf_step_config 已废弃，无需再查 StepConfigService）
            //     步骤人员配置唯一数据源 = fe_wf_step_setting.user_config JSON
            UserResolveAppService userResolveService = null;
            try {
                userResolveService = SpringUtil.getBean(UserResolveAppService.class);
            } catch (Exception e) {
                log.debug("UserResolveAppService 不可用");
            }

            // 5. 构建用户解析上下文
            InstInfoPO instInfo = instInfoMapper.selectByInstId(task.getInstid());
            UserResolveContext ctx = UserResolveContext.builder()
                .instId(task.getInstid())
                .stepId(task.getStepid())
                .starterId(instInfo != null ? instInfo.getStarter() : null)
                .build();

            // 6. 读 stepSetting：唯一数据源 = fe_wf_inst_info.snapshot_step_settings
            // （启动时刻的 stepSetting JSONB 快照，已在 PR #1~#5 期间从 legacy 表写入）
            Map<String, JsonNode> stepSettingDocMap = new HashMap<>();
            if (instInfo != null && instInfo.getSnapshotStepSettings() != null) {
                try {
                    JsonNode snapshot = objectMapper.readTree(instInfo.getSnapshotStepSettings());
                    if (snapshot != null && snapshot.isArray()) {
                        for (JsonNode stepDoc : snapshot) {
                            String sid = stepDoc.path("stepId").asText(null);
                            if (sid != null) {
                                stepSettingDocMap.put(sid, stepDoc.path("doc"));
                            }
                        }
                    } else if (snapshot != null && snapshot.isObject()) {
                        // 兼容：snapshot 是单 step 对象 {stepId, doc: {...}}
                        String sid = snapshot.path("stepId").asText(null);
                        if (sid != null) {
                            stepSettingDocMap.put(sid, snapshot.path("doc"));
                        }
                    }
                } catch (Exception ex) {
                    log.debug("[getAllSubmitableSteps] 解析 instInfo.snapshot_step_settings 失败: {}", ex.getMessage());
                }
            }

            // 7. 遍历每个 UserTask，填充人员配置（数据源唯一 = inst_info.snapshot_step_settings）
            // BPMN 兜底候选用户先按流程定义一次性取回：单条 getCandidateUsers 每个 stepId 都要
            // 查一遍流程定义并解析 BPMN，循环里就是 N 次引擎查询。
            Map<String, List<String>> bpmnCandidates = loadBpmnCandidates(
                    baseUserTasks, task == null ? null : task.getProcKey());
            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> stepInfo : baseUserTasks) {
                String stepId = (String) stepInfo.get("stepId");
                String stepName = (String) stepInfo.get("stepName");

                JsonNode stepDoc = stepSettingDocMap.get(stepId);
                Map<String, Object> stepUserFlags;
                if (stepDoc != null) {
                    stepUserFlags = extractStepUserFlagsFromJson(stepDoc.path("userConfig"));
                } else {
                    // Collections.emptyMap() 推断为 Map<Object, Object>，与 Map<String, Object> 不兼容，
                    // 必须显式 new 一个。
                    stepUserFlags = new HashMap<>();
                }

                Map<String, Object> enriched = new LinkedHashMap<>(stepInfo);
                // boolean 字段全部从 inst_info.snapshot_step_settings.doc.userConfig 取，缺省值按业务规则兜底
                enriched.put("showSponsor", getBoolOrDefault(stepUserFlags, "showSponsor", true));
                enriched.put("showParticipant", getBoolOrDefault(stepUserFlags, "showParticipant", true));
                // 20260802-调整：抄送人产品规则"始终显示"——后端默认改为 true（前端也会兜底为 true）
                enriched.put("showCopyUser", getBoolOrDefault(stepUserFlags, "showCopyUser", true));
                // allowSelectUser: 控制是否可增删人员，缺省 true
                // 【20260802-产品规则】即使 allowSelectUser=true，只要默认人员（sponsorList/participantList/copyList）为空，
                // 前端 StepSelector.vue 仍会强制视为"不允许自选"——不显示 + 按钮、不允许提交时选人。
                // 后端这里照原样返回即可，不强制覆写（后端无业务判断必要，由前端 isAddAllowed() 统一处理）。
                enriched.put("allowSelectUser", getBoolOrDefault(stepUserFlags, "allowSelectUser", true));
                // noDialog: 审批不弹窗，缺省 false
                enriched.put("noDialog", getBoolOrDefault(stepUserFlags, "noDialog", false));
                // autoNextStep / noParticipantStrategy 同样从 stepSetting.user_config 取
                enriched.put("autoNextStep", getBoolOrDefault(stepUserFlags, "autoNextStep", false));
                enriched.put("noParticipantStrategy", getStringOrDefault(stepUserFlags, "noParticipantStrategy", "alert"));

                List<OfficeGroupVO> sponsorsOffice = new ArrayList<>();
                List<OfficeGroupVO> participantsOffice = new ArrayList<>();
                List<OfficeGroupVO> copyUserOffice = new ArrayList<>();
                List<String> sponsorUserIdsOut = new ArrayList<>();
                List<String> participantUserIdsOut = new ArrayList<>();
                List<String> copyUserIdsOut = new ArrayList<>();

                // 解析用户：唯一数据源 = inst_info.snapshot_step_settings.doc.userConfig
                if (stepDoc != null && userResolveService != null) {
                    JsonNode userConfig = stepDoc.path("userConfig");
                    Map<String, List<String>> resolved = resolveUserGroupsFromStepSettingJson(
                            userConfig, ctx, userResolveService);
                    List<String> sponsorUserIds = resolved.get("sponsor");
                    if (sponsorUserIds != null && !sponsorUserIds.isEmpty()) {
                        sponsorsOffice = buildOfficeGroupsByUsers(sponsorUserIds);
                        sponsorUserIdsOut = sponsorUserIds;
                    }
                    List<String> participantUserIds = resolved.get("participant");
                    if (participantUserIds != null && !participantUserIds.isEmpty()) {
                        participantsOffice = buildOfficeGroupsByUsers(participantUserIds);
                        participantUserIdsOut = participantUserIds;
                    }
                    List<String> copyUserIds = resolved.get("copy");
                    if (copyUserIds != null && !copyUserIds.isEmpty()) {
                        copyUserOffice = buildOfficeGroupsByUsers(copyUserIds);
                        copyUserIdsOut = copyUserIds;
                    }
                }

                // 兜底：如果都没拿到，从 BPMN 节点获取候选用户
                if (sponsorsOffice.isEmpty() && participantsOffice.isEmpty()) {
                    List<String> bpmnUsers = bpmnCandidates.get(stepId);
                    if (bpmnUsers != null && !bpmnUsers.isEmpty()) {
                        sponsorsOffice = buildOfficeGroupsByUsers(bpmnUsers);
                        sponsorUserIdsOut = bpmnUsers;
                    }
                }

                enriched.put("sponsorsOffice", sponsorsOffice);
                enriched.put("participantsOffice", participantsOffice);
                enriched.put("copyUserOffice", copyUserOffice);
                enriched.put("sponsorUserIds", sponsorUserIdsOut);
                enriched.put("participantUserIds", participantUserIdsOut);
                enriched.put("copyUserIds", copyUserIdsOut);
                enriched.put("totalCandidateCount", sponsorUserIdsOut.size() + participantUserIdsOut.size() + copyUserIdsOut.size());
                result.add(enriched);
            }

            log.info("获取自由提交候选步骤完成: taskId={}, count={}", taskId, result.size());
            return result;
        } catch (Exception e) {
            log.error("[getAllSubmitableSteps] 调用失败: taskId={}, err={}", taskId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 撤回流程 - 发起人撤回自己发起的流程
     * 只能撤回尚未办结的、自己发起的流程
     * <p>
     * 开发时间: 2026-09-05
     * 作者: chenweihua
     * 更新时间: 2026-09-07 添加并发控制
     * <p>
     * 调用引擎层的撤回方法，通过 Flowable 动态节点迁移机制实现真正的流程回退。
     * 使用幂等性服务防止并发撤回。
     *
     * @param instId 流程实例ID
     * @param userId 撤回操作人ID（必须是发起人）
     * @param opinion 撤回意见
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawProcess(String instId, String userId, String opinion) {
        log.info("撤回流程: instId={}, userId={}, opinion={}", instId, userId, opinion);

        // 使用幂等性服务防止并发撤回（锁30秒）
        String idempotentKey = "withdraw:" + instId;
        boolean locked = idempotentService.tryLock(idempotentKey, 30);
        if (!locked) {
            throw new WorkflowBusinessException("流程正在撤回中，请稍后重试");
        }

        try {
            // 获取流程实例信息
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                throw new WorkflowBusinessException("流程实例不存在: " + instId);
            }

            // 验证撤回操作人是否是流程发起人
            if (instInfo.getStarter() == null || !instInfo.getStarter().equals(userId)) {
                throw new WorkflowBusinessException("只有流程发起人才能撤回流程");
            }

            // 调用引擎层的撤回方法
            flowableEngineService.withdrawProcess(instId, userId, opinion);

            // 记录撤回意见
            OpinionPO opinionRecord = new OpinionPO();
            opinionRecord.setInstId(instId);
            opinionRecord.setUserId(userId);
            opinionRecord.setContent("撤回流程: " + (opinion != null ? opinion : ""));
            opinionRecord.setOpinionTypeStr("withdraw");
            opinionRecord.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insert(opinionRecord);

            // 更新统计计数器
            statsCounterService.onTaskReturned(userId, instInfo.getProcKey());

            log.info("撤回流程成功: instId={}", instId);
        } finally {
            // 释放幂等性锁
            idempotentService.releaseLock(idempotentKey);
        }
    }

    /**
     * 转发任务 - 将任务转发给其他人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param opinion 转发意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void forwardTask(String taskId, String targetUserId, String opinion, String userId) {
        log.info("转发任务: taskId={}, targetUserId={}, opinion={}, userId={}",
                taskId, targetUserId, opinion, userId);

        // 验证任务存在
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取原处理人和流程Key
        String fromUserId = task.getUserId();
        String procKey = task.getProcKey();

        // 执行转发：使用 delegateTask 临时替代（委托给目标用户）
        // 注意：转发与委托的区别是转发会保留原办理人的权限记录
        flowableEngineService.delegateTask(taskId, targetUserId);

        // 记录转发意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("转发任务给: " + targetUserId +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("forward");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        // 更新统计计数器：转发任务，原用户待办-1，新用户待办+1
        statsCounterService.onTaskTransferred(fromUserId, targetUserId, procKey);

        log.info("转发任务成功: taskId={}, targetUserId={}", taskId, targetUserId);
    }

    /**
     * 获取会签用户列表
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签用户列表
     */
    public List<String> getSignUsers(String instId, String stepId) {
        log.info("获取会签用户: instId={}, stepId={}", instId, stepId);
        return flowableEngineService.getSignUsers(instId, stepId);
    }

    /**
     * 获取会签进度
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签进度信息
     */
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        log.info("获取会签进度: instId={}, stepId={}", instId, stepId);
        return flowableEngineService.getSignProgress(instId, stepId);
    }

    /**
     * 加签 - 添加会签办理人
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param targetUserId 目标用户ID
     * @param signType 会签类型: "parallel"(并行), "sequential"(串行)
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String signType, String userId) {
        log.info("加签: instId={}, stepId={}, targetUserId={}, signType={}, userId={}",
                instId, stepId, targetUserId, signType, userId);

        // 执行加签
        flowableEngineService.addSign(instId, stepId, targetUserId, signType);

        // 记录加签意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(instId);
        opinionRecord.setStepId(stepId);
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("加签: " + targetUserId);
        opinionRecord.setOpinionTypeStr("addSign");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        log.info("加签成功: instId={}, targetUserId={}", instId, targetUserId);
    }

    /**
     * 减签 - 移除会签办理人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 要移除的用户ID
     * @param opinion 减签意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String opinion, String userId) {
        log.info("减签: taskId={}, targetUserId={}, opinion={}, userId={}",
                taskId, targetUserId, opinion, userId);

        // 获取任务信息
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 执行减签
        flowableEngineService.removeSign(taskId, targetUserId, opinion);

        // 记录减签意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion != null ? opinion : "减签: " + targetUserId);
        opinionRecord.setOpinionTypeStr("removeSign");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        log.info("减签成功: taskId={}, targetUserId={}", taskId, targetUserId);
    }

    /**
     * 获取实例的任务列表
     */
    public List<TaskVO> getTasksByInstance(String instId) {
        List<StepSignUserPO> list = stepSignUserMapper.selectByInstId(instId);
        return list.stream().map(this::convertToVO).toList();
    }

    private TaskVO convertToVO(StepSignUserPO po) {
        if (po == null) return null;
        TaskVO vo = new TaskVO();
        vo.setTaskId(po.getTaskId());
        vo.setStepId(po.getStepid());
        vo.setInstId(po.getInstid());
        vo.setUserId(po.getUserId());
        vo.setUserType(po.getUserType());
        vo.setDealStatus(po.getDealStatus());
        vo.setCreateTime(po.getCreateTime() != null ? po.getCreateTime().toString() : null);
        vo.setReceiveTime(po.getReadTime() != null ? po.getReadTime().toString() : null);
        return vo;
    }

    /**
     * 20260711-批量补齐任务VO信息（避免N+1） + 20260717-对齐旧流程 ProcInst 字段。
     * <p>字段对齐：</p>
     * <ul>
     *   <li>instName/processName/name/snum/urgency/status/holdUpStatus/timeOutStatus/deleteStatus/startdate → inst_info</li>
     *   <li>curhandler → inst_step.curhandler（当前步骤办理人）</li>
     *   <li>starter/starterName → inst_info.starter + sys_user.nick_name（发起人）</li>
     *   <li>userName → sys_user.nick_name（当前待办人 userId 对应的姓名，不是发起人）</li>
     * </ul>
     */
    private List<TaskVO> enrichTasks(List<StepSignUserPO> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<TaskVO> baseVOs = list.stream().map(this::convertToVO).toList();
        Set<String> instIds = list.stream()
                .map(StepSignUserPO::getInstid)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        if (instIds.isEmpty()) {
            return baseVOs;
        }

        // ============== 批量取实例 ==============
        // 一次查回本页全部实例：逐条 selectByInstId 会随任务数线性放大查询次数
        Map<String, InstInfoPO> instMap = new HashMap<>();
        final int instBatchSize = 500;
        List<String> instIdList = new ArrayList<>(instIds);
        for (int from = 0; from < instIdList.size(); from += instBatchSize) {
            int to = Math.min(from + instBatchSize, instIdList.size());
            List<String> part = instIdList.subList(from, to);
            try {
                List<InstInfoPO> infos = instInfoMapper.selectByInstIds(part);
                if (infos != null) {
                    for (InstInfoPO po : infos) {
                        if (po.getInstId() != null) {
                            instMap.putIfAbsent(po.getInstId(), po);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[任务列表] 批量查询实例失败 size={}, err={}", part.size(), e.getMessage());
            }
        }

        // ============== 收集所有 userId（当前待办人 + 发起人）批量查 sys_user ==============
        // 当前待办人 userId —— 来自 step_sign_user.userId，是当前任务的 assignee
        Set<String> userIds = list.stream()
                .map(StepSignUserPO::getUserId)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        // 发起人 userId —— 来自 inst_info.starter
        Set<String> starters = instMap.values().stream()
                .map(InstInfoPO::getStarter)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        userIds.addAll(starters);

        // 批量查 sys_user —— 兼容 String 和 Long 两种 userId 格式
        Map<String, String> userIdToName = new HashMap<>();
        for (String userId : userIds) {
            try {
                SysUserPO user = safeSelectUserById(userId);
                if (user != null) {
                    String realName = user.getNickName();
                    if (realName == null || realName.isBlank()) realName = user.getUserName();
                    if (realName != null && !realName.isBlank()) {
                        userIdToName.put(userId, realName);
                    }
                }
            } catch (Throwable t) {
                log.debug("[任务列表] 查 sys_user 失败 userId={}, err={}", userId, t.getMessage());
            }
        }

        // ============== 批量查当前办理人（inst_step.curhandler） ==============
        Map<String, String> handlerMap = new HashMap<>();
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> steps =
                    instStepMapper.selectCurrentStepsByInstIds(new ArrayList<>(instIds));
            if (steps != null) {
                for (var step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                        handlerMap.put(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[任务列表] 批量查询curhandler失败: {}", e.getMessage());
        }

        // 步骤操作按钮配置：原本每条任务单独查一次（N 次往返）。
        // 待办列表的流程定义通常只有少数几种，按 procId 去重后批量取回，再由内存索引回填。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Map<String, Map<String, StepOperationConfigDTO>> buttonConfigsByProcId = new HashMap<>();
        try {
            List<String> procIdList = instMap.values().stream()
                    .map(InstInfoPO::getProcId)
                    .filter(s -> s != null && !s.isBlank())
                    .distinct()
                    .toList();
            buttonConfigsByProcId = new HashMap<>(
                    stepOperationConfigService.getConfigsByDefinitionIds(procIdList));
        } catch (Exception e) {
            log.warn("[任务列表] 批量查询步骤按钮配置失败: {}", e.getMessage());
        }

        // ============== 回填所有字段 ==============
        for (TaskVO vo : baseVOs) {
            // userName —— 当前待办人的姓名（来自 step_sign_user.userId）
            if (vo.getUserId() != null) {
                vo.setUserName(userIdToName.getOrDefault(vo.getUserId(), vo.getUserId()));
            }
            // 流程实例字段对齐
            InstInfoPO inst = instMap.get(vo.getInstId());
            if (inst != null) {
                // 20260723-修复：instName 解析。
                // 旧代码 processName != null ? processName : (name != null ? name : processName)
                // 在 processName 为 null 时无论如何都返回 null，等于兜底失效。
                // 修正：processName -> name -> null；避免 processName=null 时两次返回值。
                String instName = inst.getProcessName();
                if (instName == null || instName.isBlank()) {
                    instName = inst.getName();
                }
                vo.setInstName(instName);
                vo.setProcessName(instName);
                vo.setStepName(inst.getCurrentStepName());
                vo.setCurstep(inst.getCurrentStepName());
                vo.setProcKey(inst.getProcKey());
                vo.setProcId(inst.getProcId());
                vo.setCurhandler(handlerMap.get(vo.getInstId()));
                vo.setSn(inst.getSn());
                vo.setUrgency(inst.getUrgency());
                vo.setStartdate(inst.getStartime() != null ? inst.getStartime().toString() : null);
                vo.setStatus(inst.getStatus());
                vo.setHoldUpStatus(inst.getHoldUpStatus());
                vo.setTimeOutStatus(inst.getTimeOutStatus());
                vo.setDeleteStatus(inst.getDeleteStatus());
                vo.setBusinessKey(inst.getBusinessKey());
                // 20260723-补：业务类型 → 直接读 inst_info.business_type（写入时已按 category_id 解析）
                vo.setBusinessType(inst.getBusinessType());
                vo.setTenantId(inst.getTenantId());
                // starter / starterName —— 发起人字段（区别于当前待办人 userName）
                String starter = inst.getStarter();
                vo.setStarter(starter);
                if (starter != null) {
                    vo.setStarterName(userIdToName.getOrDefault(starter, starter));
                }
                // 流程未结束 → 任务在引擎中处于 active 状态（isru=true）
                vo.setIsru(inst.getStatus() != null && inst.getStatus() != INST_STATUS_ENDED);

                // 20260717-新增：填充步骤操作按钮（linkageButton）
                try {
                    String procId = inst.getProcId();
                    String currentStepId = inst.getCurrentStepId();
                    if (procId != null && currentStepId != null) {
                        // 改走上面一次性取回的两级索引，键缺失即视为该步骤没有按钮配置。
                        StepOperationConfigDTO buttonConfig = buttonConfigsByProcId
                                .getOrDefault(procId, Map.of())
                                .get(currentStepId);
                        if (buttonConfig != null && buttonConfig.getButtonConfig() != null) {
                            // 序列化按钮配置为 JSON 数组字符串，兼容前端 linkageButton 字段
                            String buttonJson = objectMapper.writeValueAsString(buttonConfig.getButtonConfig());
                            vo.setLinkageButton(buttonJson);
                            log.debug("[任务列表] 填充按钮配置成功: instId={}, procId={}, stepId={}, buttons={}",
                                    vo.getInstId(), procId, currentStepId, buttonJson);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[任务列表] 填充按钮配置失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }

                // 20260717-新增：填充 appConventionButton（固定顺序的常规按钮）
                // [0]办理 [1]加签 [2]委托 [3]收回 [4]查看
                // 待办(isru=true)时显示：办理、加签、委托
                // 已办时显示：收回
                // 非主办人时显示：查看
                try {
                    boolean isru = Boolean.TRUE.equals(vo.getIsru());
                    List<Map<String, Object>> conventionButtons = new java.util.ArrayList<>();
                    if (isru) {
                        // 待办：办理、加签、委托
                        conventionButtons.add(Map.of("label", "办理", "value", true));
                        conventionButtons.add(Map.of("label", "加签", "value", true));
                        conventionButtons.add(Map.of("label", "委托", "value", true));
                        conventionButtons.add(Map.of("label", "收回", "value", false));
                        conventionButtons.add(Map.of("label", "查看", "value", true));
                    } else {
                        // 已办：收回、查看
                        conventionButtons.add(Map.of("label", "办理", "value", false));
                        conventionButtons.add(Map.of("label", "加签", "value", false));
                        conventionButtons.add(Map.of("label", "委托", "value", false));
                        // 收回按钮逻辑：在 ProcessTaskTable.vue 中通过 takeBack 字段控制
                        conventionButtons.add(Map.of("label", "收回", "value", true));
                        conventionButtons.add(Map.of("label", "查看", "value", true));
                    }
                    vo.setAppConventionButton(objectMapper.writeValueAsString(conventionButtons));
                } catch (Exception e) {
                    log.warn("[任务列表] 填充 appConventionButton 失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }

                // 20260717-新增：填充 appConfigurationButton（自定义按钮，暂无数据源时返回空数组）
                try {
                    vo.setAppConfigurationButton("[]");
                } catch (Exception e) {
                    log.warn("[任务列表] 填充 appConfigurationButton 失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }
            }
        }
        return baseVOs;
    }

    /**
     * 安全地查询 sys_user —— 兼容 String/Long userId，类型转换异常静默降级。
     * 用于 enrichTasks 批量回填 userName/starterName。
     */
    private SysUserPO safeSelectUserById(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        try {
            // 先尝试按 String userId 查（兼容 user_id VARCHAR）
            SysUserPO user = sysUserMapper.selectUserDetailById(userId);
            if (user != null) {
                return user;
            }
        } catch (Throwable ignore) {
            // 字符串转 BIGINT 列失败时静默降级
        }
        try {
            // 再尝试按 Long userId 查（兼容 user_id BIGINT）
            Long longId = Long.parseLong(userId);
            if (longId > 0) {
                return sysUserMapper.selectByLoginName(longId);
            }
        } catch (Throwable ignore) {
            // 解析失败静默降级
        }
        return null;
    }

    // ==================== 状态码常量（与 InstInfoPO.status 语义一致） ====================
    /** fe_wf_inst_info.status: 3-已办结 */
    private static final int INST_STATUS_ENDED = 3;

    // ==================== 待补充功能实现 ====================

    /**
     * 获取我的已办任务
     * 对应 flowsvc 的 /process/yiBan
     * <p>
     * 20260723-修复：userId 为空时同样走 resolveCurrentUserId 兜底，与 getMyTasks 行为一致。
     */
    public List<TaskVO> getMyDoneTasks(String userId, Integer page, Integer size) {
        String resolvedUserId = resolveCurrentUserId(userId);
        log.info("获取已办任务: userId={} (resolved={})", userId, resolvedUserId);
        List<StepSignUserPO> list = stepSignUserMapper.selectDoneByUserId(resolvedUserId, page, size);
        return enrichTasks(list);
    }

    /**
     * 获取已办任务数量
     * <p>
     * 20260723-修复：userId 为空时同样走 resolveCurrentUserId 兜底。
     */
    public long getMyDoneTasksCount(String userId) {
        String resolvedUserId = resolveCurrentUserId(userId);
        return stepSignUserMapper.countDoneByUserId(resolvedUserId);
    }

    /**
     * 转派任务
     * 对应 flowsvc 的 /process/transferTask
     */
    @Transactional(rollbackFor = Exception.class)
    public void transferTask(String taskId, String targetUserId, String userId) {
        log.info("转派任务: taskId={}, targetUserId={}, userId={}", taskId, targetUserId, userId);
        // 转派: 将任务从当前办理人转移给其他人
        flowableEngineService.transferTask(taskId, targetUserId);
    }

    /**
     * 获取下一节点信息（含用户选择数据）
     * 对应 flowsvc 的 /process/getNextSteps
     * 前端 StepSelector 组件需要 sponsorsOffice/participantsOffice/copyUserOffice 数据
     */
    public List<NextStepVO> getNextSteps(String taskId, Map<String, Object> variables) {
        log.info("获取下一节点（含用户数据）: taskId={}", taskId);

        // 20260731-修复：必须先走 resolveRealTaskId，把虚拟 taskId 纠错为真实 Flowable taskId，
        // 否则 step_sign_user 里只有 instId 而没有虚拟 taskId 时会返回空。
        String realTaskId = resolveRealTaskId(taskId, null);
        log.info("getNextSteps 纠错后: raw={}, real={}", taskId, realTaskId);

        // 1. 获取任务信息（用纠错后的真实 taskId）
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(realTaskId);
        String procKey = null;
        String instId = null;
        if (task != null) {
            procKey = task.getProcKey();
            instId = task.getInstid();
        } else {
            // 20260802-修复：step_sign_user.task_id 历史上写的是虚拟格式 stepId_UUID16
            //    （早期 initStartStep 还没学会拿真实 taskId 时写的）。当用户用真实 taskId
            //    来查时，selectByTaskId 会查不到 —— 此时改用 "按 guessedStepId 反查" 兜底：
            //    - 解析 taskId 头的 BPMN activityId（Activity_xxx / Task_xxx）
            //    - 拿 history task.getTaskDefinitionKey() 匹配
            //    - 都失败了再走 Flowable 直接查
            String guessedStepId = guessStepIdFromTaskId(realTaskId);

            log.warn("[getNextSteps] step_sign_user 找不到 taskId={}（real={}），guessedStepId={}，尝试按 stepId 反查 step_sign_user",
                    taskId, realTaskId, guessedStepId);
            if (guessedStepId != null) {
                try {
                    List<StepSignUserPO> rows = stepSignUserMapper.selectByStepId(guessedStepId);
                    if (rows != null && !rows.isEmpty()) {
                        // 优先选 deal_status=0/pending 还在跑的，否则取最新一条
                        StepSignUserPO picked = null;
                        for (StepSignUserPO r : rows) {
                            if (r.getDealStatus() == null || r.getDealStatus() == 0) {
                                picked = r;
                                break;
                            }
                        }
                        if (picked == null) picked = rows.get(0);
                        task = picked;
                        procKey = picked.getProcKey();
                        instId = picked.getInstid();
                        log.info("[getNextSteps] 按 guessedStepId={} 命中 step_sign_user，instId={}, task.id={}",
                                guessedStepId, instId, picked.getId());
                        // 顺手把 step_sign_user.task_id 回填为真实 taskId（兼容后续查询）
                        try {
                            picked.setTaskId(realTaskId);
                            stepSignUserMapper.updateById(picked);
                            log.info("[getNextSteps] 已回填 step_sign_user.task_id: id={} → realTaskId={}", picked.getId(), realTaskId);
                        } catch (Exception ue) {
                            log.warn("[getNextSteps] 回填 step_sign_user.task_id 失败: {}", ue.getMessage());
                        }
                    }
                } catch (Exception e) {
                    log.warn("[getNextSteps] selectByStepId({}) 异常: {}", guessedStepId, e.getMessage());
                }
            }

            if (task == null) {
                log.warn("[getNextSteps] step_sign_user 还是找不到，尝试直接从 Flowable 引擎查 task", taskId, realTaskId);
                // step_sign_user 彻底没记录 → 走 Flowable 直接查 + procInstId → businessKey 反查
                try {
                    org.flowable.task.api.Task fbTask = flowableEngineService.getTaskById(realTaskId);
                    if (fbTask != null) {
                        String fbProcInstId = fbTask.getProcessInstanceId();
                        // 20260802-修复：fbTask.getProcessInstanceId() 是 procInstId（数字），
                        //   但 fe_wf_inst_info.inst_id 是 businessKey（UUID）。必须用
                        //   findProcInstIdByBusinessKey 把 procInstId 反查回 businessKey，
                        //   否则后续查 inst_info 会查不到，ctx.instId 也会带错值。
                        String bizInstId = flowableEngineService.findInstIdByProcInstId(fbProcInstId);
                        instId = bizInstId != null ? bizInstId : fbProcInstId;
                        log.info("[getNextSteps] 从 Flowable 运行时表找到 task: taskId={}, fbProcInstId={}, bizInstId={}",
                                realTaskId, fbProcInstId, instId);
                    } else {
                        org.flowable.task.api.history.HistoricTaskInstance histTask =
                                flowableEngineService.getHistoricTaskById(realTaskId);
                        if (histTask != null) {
                            String fbProcInstId = histTask.getProcessInstanceId();
                            String bizInstId = flowableEngineService.findInstIdByProcInstId(fbProcInstId);
                            instId = bizInstId != null ? bizInstId : fbProcInstId;
                            log.info("[getNextSteps] 从 Flowable 历史表找到 task（流程已结束）: taskId={}, fbProcInstId={}, bizInstId={}",
                                    realTaskId, fbProcInstId, instId);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[getNextSteps] flowableEngineService.getTaskById 异常: {}", e.getMessage());
                }
                if (instId == null) {
                    log.warn("[getNextSteps] 无法找到任何任务信息: taskId={} (real={})", taskId, realTaskId);
                    return Collections.emptyList();
                }
            }
        }

        // 拿 procKey（task 里可能有，fallback 也可从 Flowable 推）
        if (procKey == null || procKey.isBlank()) {
            try {
                org.flowable.task.api.Task fbTask = flowableEngineService.getTaskById(realTaskId);
                if (fbTask != null) {
                    // 推 procKey：先按 definitionKey 查部署
                    String procDefId = fbTask.getProcessDefinitionId();
                    org.flowable.engine.repository.ProcessDefinition pd =
                            flowableEngineService.getProcessDefinition(procDefId);
                    if (pd != null) {
                        procKey = pd.getKey();
                        log.info("[getNextSteps] 从 Flowable 补齐 procKey={}", procKey);
                    }
                }
            } catch (Exception e) {
                log.warn("[getNextSteps] 补齐 procKey 失败: {}", e.getMessage());
            }
        }

        // 3. 从Flowable引擎获取下一节点基本信息（用纠错后的真实 taskId）
        List<Map<String, Object>> baseStepInfos = flowableEngineService.getNextStepInfos(realTaskId, variables);
        if (baseStepInfos == null || baseStepInfos.isEmpty()) {
            log.info("无下一节点: taskId={}", taskId);
            return Collections.emptyList();
        }

        // 3. 获取用户解析服务（fe_wf_step_config 已废弃，无需再查 StepConfigService）
        //     步骤人员配置唯一数据源 = fe_wf_step_setting.user_config JSON
        UserResolveAppService userResolveService = null;
        try {
            userResolveService = SpringUtil.getBean(UserResolveAppService.class);
        } catch (Exception e) {
            log.debug("UserResolveAppService 不可用");
        }

        // 5. 构建用户解析上下文（使用builder模式）
        UserResolveContext ctx = UserResolveContext.builder()
            .instId(instId)
            .stepId(task != null ? task.getStepid() : null)
            .build();

        // 6. 获取发起人信息（用于流程发起人类型的用户解析）
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo != null && instInfo.getStarter() != null) {
            ctx = UserResolveContext.builder()
                .instId(instId)
                .stepId(task != null ? task.getStepid() : null)
                .starterId(instInfo.getStarter())
                .build();
        }

        // 6.5 读 stepSetting：唯一数据源 = inst_info.snapshot_step_settings（启动时刻冻结的 stepSetting JSONB 快照）
        Map<String, JsonNode> stepSettingDocMap = new HashMap<>();
        if (instInfo != null && instInfo.getSnapshotStepSettings() != null) {
            try {
                JsonNode snapshot = objectMapper.readTree(instInfo.getSnapshotStepSettings());
                if (snapshot != null && snapshot.isArray()) {
                    for (JsonNode stepDoc : snapshot) {
                        String sid = stepDoc.path("stepId").asText(null);
                        if (sid != null && !stepSettingDocMap.containsKey(sid)) {
                            stepSettingDocMap.put(sid, stepDoc.path("doc"));
                        }
                    }
                } else if (snapshot != null && snapshot.isObject()) {
                    String sid = snapshot.path("stepId").asText(null);
                    if (sid != null) {
                        stepSettingDocMap.put(sid, snapshot.path("doc"));
                    }
                }
            } catch (Exception ex) {
                log.debug("[getNextSteps] 解析 instInfo.snapshot_step_settings 失败: {}", ex.getMessage());
            }
        }

        // 7. 遍历每个下一节点，构建完整的 NextStepVO（数据源唯一 = inst_info.snapshot_step_settings）
        // BPMN 兜底候选用户先按流程定义一次性取回，循环内只查内存索引
        Map<String, List<String>> bpmnCandidates = loadBpmnCandidates(baseStepInfos, procKey);
        List<NextStepVO> result = new ArrayList<>();
        for (Map<String, Object> stepInfo : baseStepInfos) {
            String stepId = (String) stepInfo.get("stepId");
            String stepName = (String) stepInfo.get("stepName");
            String stepType = (String) stepInfo.get("stepType");

            JsonNode stepDoc = stepSettingDocMap.get(stepId);
            Map<String, Object> stepUserFlags;
            if (stepDoc != null) {
                stepUserFlags = extractStepUserFlagsFromJson(stepDoc.path("userConfig"));
            } else {
                // Collections.emptyMap() 推断为 Map<Object, Object>，与 Map<String, Object> 不兼容，
                // 必须显式 new 一个。
                stepUserFlags = new HashMap<>();
            }

            // 【20260802-产品规则】allowSelectUser 即使后端返回 true，只要默认人员为空，
            // 前端 StepSelector.vue 会强制视为"不允许自选"（见 isAddAllowed 注释）。
            NextStepVO vo = NextStepVO.builder()
                .stepId(stepId)
                .stepName(stepName != null ? stepName : stepId)
                .stepType(stepType)
                .defaultStep(false)
                .showSponsor(getBoolOrDefault(stepUserFlags, "showSponsor", true))
                .showParticipant(getBoolOrDefault(stepUserFlags, "showParticipant", true))
                // 20260802-调整：抄送人产品规则"始终显示"——后端默认改为 true（前端也会兜底为 true）
                .showCopyUser(getBoolOrDefault(stepUserFlags, "showCopyUser", true))
                // allowSelectUser: 控制是否可增删人员，缺省 true
                .allowSelectUser(getBoolOrDefault(stepUserFlags, "allowSelectUser", true))
                // noDialog: 审批不弹窗（免选步骤），缺省 false
                .noDialog(getBoolOrDefault(stepUserFlags, "noDialog", false))
                // autoNextStep: 自动下一步（步骤跳过），缺省 false
                .autoNextStep(getBoolOrDefault(stepUserFlags, "autoNextStep", false))
                // noParticipantStrategy: 找不到经办人处理策略
                .noParticipantStrategy(getStringOrDefault(stepUserFlags, "noParticipantStrategy", "alert"))
                .sponsorsOffice(new ArrayList<>())
                .participantsOffice(new ArrayList<>())
                .copyUserOffice(new ArrayList<>())
                .sponsorUserIds(new ArrayList<>())
                .participantUserIds(new ArrayList<>())
                .copyUserIds(new ArrayList<>())
                .totalCandidateCount(0)
                .build();

            // 解析用户：唯一数据源 = inst_info.snapshot_step_settings.doc.userConfig
            if (stepDoc != null && userResolveService != null) {
                JsonNode userConfig = stepDoc.path("userConfig");
                Map<String, List<String>> resolved = resolveUserGroupsFromStepSettingJson(
                        userConfig, ctx, userResolveService);
                List<String> sponsorUserIds = resolved.get("sponsor");
                if (sponsorUserIds != null && !sponsorUserIds.isEmpty()) {
                    vo.setSponsorsOffice(buildOfficeGroupsByUsers(sponsorUserIds));
                    vo.setSponsorUserIds(sponsorUserIds);
                }
                List<String> participantUserIds = resolved.get("participant");
                if (participantUserIds != null && !participantUserIds.isEmpty()) {
                    vo.setParticipantsOffice(buildOfficeGroupsByUsers(participantUserIds));
                    vo.setParticipantUserIds(participantUserIds);
                }
                List<String> copyUserIds = resolved.get("copy");
                if (copyUserIds != null && !copyUserIds.isEmpty()) {
                    vo.setCopyUserOffice(buildOfficeGroupsByUsers(copyUserIds));
                    vo.setCopyUserIds(copyUserIds);
                }
                int total = vo.getSponsorUserIds().size() + vo.getParticipantUserIds().size() + vo.getCopyUserIds().size();
                vo.setTotalCandidateCount(total);
            }

            // 兜底：以上都没拿到，从 BPMN 节点获取候选用户
            if (vo.getSponsorsOffice().isEmpty() && vo.getParticipantsOffice().isEmpty() && procKey != null) {
                List<String> bpmnUsers = bpmnCandidates.get(stepId);
                if (bpmnUsers != null && !bpmnUsers.isEmpty()) {
                    vo.setSponsorsOffice(buildOfficeGroupsByUsers(bpmnUsers));
                    vo.setSponsorUserIds(bpmnUsers);
                    vo.setTotalCandidateCount(bpmnUsers.size());
                }
            }

            result.add(vo);
        }

        log.info("获取下一节点完成: taskId={}, count={}", taskId, result.size());
        return result;
    }

    /**
     * 预先取回一批步骤在 BPMN 里配置的候选用户
     *
     * <p>遍历步骤时若在循环体内逐个调 {@code getCandidateUsers}，每个 stepId 都会重新
     * 查一次流程定义并解析一遍 BPMN XML。这里按流程定义分组，只解析一次模型后在内存里
     * 分发，循环体内只做 Map 查找。</p>
     *
     * <p>返回空 Map 表示没有可用的 BPMN 兜底数据，调用方按「取不到候选用户」处理，
     * 与逐个调用时全部返回空列表的语义一致。引擎查询失败不向上抛：候选用户只是兜底，
     * 不该让整个步骤列表接口挂掉，降级为空 Map 并留下日志。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     *
     * @param stepInfos 步骤信息列表，取其中的 stepId
     * @param procKey   流程定义 key，为空时直接返回空 Map
     * @return 步骤ID → 候选用户列表；无数据时为空 Map
     */
    private Map<String, List<String>> loadBpmnCandidates(List<Map<String, Object>> stepInfos, String procKey) {
        if (stepInfos == null || stepInfos.isEmpty() || procKey == null || procKey.isBlank()) {
            return Collections.emptyMap();
        }
        List<String> stepIds = new ArrayList<>(stepInfos.size());
        for (Map<String, Object> stepInfo : stepInfos) {
            if (stepInfo == null) {
                continue;
            }
            Object stepId = stepInfo.get("stepId");
            if (stepId instanceof String text && !text.isBlank()) {
                stepIds.add(text);
            }
        }
        if (stepIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, List<String>> candidates = flowableEngineService.getCandidateUsersBatch(stepIds, procKey);
            return candidates == null ? Collections.emptyMap() : candidates;
        } catch (Exception e) {
            log.warn("[BPMN候选用户] 批量查询失败，降级为无兜底: procKey={}, stepCount={}, err={}",
                    procKey, stepIds.size(), e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 根据用户ID列表构建按部门分组的OfficeGroupVO列表
     * 用于前端 StepSelector 组件的 officeGroup 展示
     */
    private List<OfficeGroupVO> buildOfficeGroupsByUsers(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return nextStepUserService.getOfficeGroupUsers(userIds);
    }

    /**
     * 解析 inst_info.snapshot_step_settings.doc.userConfig 的 stepUser 子对象，
     * 提取 sponsorList / participantList / copyList 中的 userGroup 字段，并通过 userResolveService 转成实际用户ID。
     *
     * 返回 Map：key 为 "sponsor" / "participant" / "copy"，value 为对应 UserResolveContext 解析后的用户ID列表。
     */
    private Map<String, List<String>> resolveUserGroupsFromStepSettingJson(JsonNode userConfigNode,
                                                                           UserResolveContext ctx,
                                                                           UserResolveAppService userResolveService) {
        Map<String, List<String>> result = new HashMap<>();
        if (userConfigNode == null || userConfigNode.isNull() || userConfigNode.isMissingNode()) {
            return result;
        }
        try {
            Map<String, Object> stepUser = objectMapper.convertValue(userConfigNode,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (stepUser == null) {
                return result;
            }
            // sponsorList / participantList / copyList 三类
            String[] keys = {"sponsorList", "participantList", "copyList"};
            String[] outKeys = {"sponsor", "participant", "copy"};
            for (int i = 0; i < keys.length; i++) {
                Object listObj = stepUser.get(keys[i]);
                if (!(listObj instanceof List)) {
                    continue;
                }
                List<String> userIds = new ArrayList<>();
                for (Object item : (List<?>) listObj) {
                    if (!(item instanceof Map)) continue;
                    Map<String, Object> entry = (Map<String, Object>) item;
                    // 优先用 userGroup（逻辑用户组）；其次用 userList（直接用户ID列表，逗号分隔）
                    Object userGroup = entry.get("userGroup");
                    if (userGroup != null && !userGroup.toString().isBlank()) {
                        try {
                            List<String> resolved = userResolveService.resolve(userGroup.toString(), ctx);
                            if (resolved != null) userIds.addAll(resolved);
                        } catch (Exception ex) {
                            log.debug("[resolveUserGroupsFromStepSettingJson] resolve userGroup 失败: {}", ex.getMessage());
                        }
                    }
                    Object userListObj = entry.get("userList");
                    if (userListObj instanceof List) {
                        for (Object uid : (List<?>) userListObj) {
                            // 后端契约：userList 元素为 {id: "xxx"} 或 {userId: "xxx"}，也兼容直接字符串 ["1", "2"]
                            if (uid instanceof Map<?, ?> m) {
                                Object idVal = m.get("id");
                                if (idVal == null) idVal = m.get("userId");
                                if (idVal != null && !idVal.toString().isBlank()) {
                                    userIds.add(idVal.toString());
                                }
                            } else if (uid != null && !uid.toString().isBlank()) {
                                userIds.add(uid.toString());
                            }
                        }
                    }
                }
                result.put(outKeys[i], userIds.stream().distinct().collect(Collectors.toList()));
            }
        } catch (Exception e) {
            log.warn("解析 stepSetting.userConfig 失败: {}", e.getMessage(), e);
        }
        return result;
    }

    /**
     * 从 inst_info.snapshot_step_settings.doc.userConfig 提取 stepUser 的所有标量配置。
     * 返回 Object 而不是 Boolean，因为 noParticipantStrategy 是字符串。
     */
    private Map<String, Object> extractStepUserFlagsFromJson(JsonNode userConfigNode) {
        Map<String, Object> result = new HashMap<>();
        if (userConfigNode == null || userConfigNode.isNull() || userConfigNode.isMissingNode()) {
            return result;
        }
        try {
            Map<String, Object> stepUser = objectMapper.convertValue(userConfigNode,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (stepUser == null) return result;
            String[] keys = {
                "showSponsor", "showParticipant", "showCopyUser",
                "allowSelectUser", "noDialog", "noPopModel",
                "autoNextStep"
            };
            for (String k : keys) {
                Object v = stepUser.get(k);
                if (v == null) continue;
                if (v instanceof Boolean) result.put(k, v);
                else if (v instanceof Number) result.put(k, ((Number) v).intValue() != 0);
                else result.put(k, Boolean.parseBoolean(v.toString()));
            }
            // 字符串类型：noParticipantStrategy（alert / error / skip）
            Object strategy = stepUser.get("noParticipantStrategy");
            if (strategy != null) {
                result.put("noParticipantStrategy", strategy.toString());
            }
        } catch (Exception e) {
            log.warn("解析 stepSetting 标志位失败: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 20260802-新增：从 flags Map 读 boolean，缺失或非 boolean 则返回默认值。
     */
    private Boolean getBoolOrDefault(Map<String, Object> flags, String key, boolean defaultValue) {
        Object v = flags.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v == null) return defaultValue;
        return Boolean.parseBoolean(v.toString());
    }

    /**
     * 20260802-新增：从 flags Map 读 String，缺失则返回默认值。
     */
    private String getStringOrDefault(Map<String, Object> flags, String key, String defaultValue) {
        Object v = flags.get(key);
        return v != null ? v.toString() : defaultValue;
    }

    /**
     * 将 SysUserPO 转换为 StepUserVO
     */
    private StepUserVO convertToStepUserVO(SysUserPO user) {
        return StepUserVO.builder()
            .id(user.getUserId() != null ? String.valueOf(user.getUserId()) : null)
            .name(user.getNickName() != null ? user.getNickName() : user.getUserName())
            .nickName(user.getNickName())
            .userName(user.getUserName())
            .photo(user.getAvatar() != null ? String.valueOf(user.getAvatar()) : null)
            .deptId(user.getDeptId() != null ? String.valueOf(user.getDeptId()) : null)
            .deptName(user.getDepartmentName())
            .positionId(user.getPostId() != null ? String.valueOf(user.getPostId()) : null)
            .positionName(user.getPostName())
            .build();
    }

    /**
     * 兼容旧方法 - 返回 Map 结构
     */
    public List<Map<String, Object>> getNextStepsAsMap(String taskId, Map<String, Object> variables) {
        List<NextStepVO> vos = getNextSteps(taskId, variables);
        return vos.stream().map(this::nextStepVOToMap).toList();
    }

    /**
     * NextStepVO 转 Map
     */
    private Map<String, Object> nextStepVOToMap(NextStepVO vo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("stepId", vo.getStepId());
        map.put("stepName", vo.getStepName());
        map.put("stepType", vo.getStepType());
        map.put("defaultStep", vo.getDefaultStep());
        map.put("showSponsor", vo.getShowSponsor());
        map.put("showParticipant", vo.getShowParticipant());
        map.put("showCopyUser", vo.getShowCopyUser());
        map.put("allowSelectUser", vo.getAllowSelectUser());
        // noDialog: 审批不弹窗（免选步骤）
        map.put("noDialog", vo.getNoDialog());
        // autoNextStep: 自动下一步（步骤跳过）
        map.put("autoNextStep", vo.getAutoNextStep());
        // noParticipantStrategy: 找不到经办人处理策略
        map.put("noParticipantStrategy", vo.getNoParticipantStrategy());
        map.put("sponsorsOffice", vo.getSponsorsOffice());
        map.put("participantsOffice", vo.getParticipantsOffice());
        map.put("copyUserOffice", vo.getCopyUserOffice());
        map.put("sponsorUserIds", vo.getSponsorUserIds());
        map.put("participantUserIds", vo.getParticipantUserIds());
        map.put("copyUserIds", vo.getCopyUserIds());
        map.put("totalCandidateCount", vo.getTotalCandidateCount());
        return map;
    }

    /**
     * 获取意见列表
     * 对应 flowsvc 的 /inststep/opinionsList
     */
    public List<OpinionVO> getOpinionList(String instId, String stepId) {
        log.info("获取意见列表: instId={}, stepId={}", instId, stepId);
        List<OpinionPO> poList;
        if (stepId != null && !stepId.isEmpty()) {
            poList = opinionMapper.selectByStepId(stepId);
        } else {
            poList = opinionMapper.selectByInstId(instId);
        }
        return WorkflowPOConverter.INSTANCE.toOpinionVOList(poList);
    }

    /**
     * 加签 - 会签前的加签
     * 对应 flowsvc 的 /process/addSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String userId) {
        addSign(instId, stepId, targetUserId, "parallel", userId);
    }

    /**
     * 减签 - 移除会签中的某个办理人
     * 对应 flowsvc 的 /process/removeSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String userId) {
        removeSign(taskId, targetUserId, null, userId);
    }

    /**
     * 兼容层：用户信息
     */
    public TaskUserProfile getUserInfo(Long userId) {
        SysUserPO u = sysUserMapper.selectByUserId(userId);
        if (u == null) {
            throw new WorkflowBusinessException("用户不存在: " + userId);
        }
        return new TaskUserProfile(u.getUserId(), u.getUserName(), u.getNickName(), null);
    }

    /**
     * 兼容层：待办分页
     */
    public PagedResult<TaskVO> getTodoTasks(Long userId, int pageNum, int pageSize) {
        String uid = String.valueOf(userId);
        int offset = Math.max(0, (pageNum - 1) * pageSize);
        var rows = stepSignUserMapper.selectTodoByUserIdPage(uid, offset, pageSize);
        long total = stepSignUserMapper.countTodoByUserId(uid);
        return new PagedResult<>(rows.stream().map(this::convertToVO).toList(), total, pageNum, pageSize);
    }

    /**
     * 兼容层：已办分页
     */
    public PagedResult<TaskVO> getDoneTasks(Long userId, int pageNum, int pageSize) {
        String uid = String.valueOf(userId);
        int offset = Math.max(0, (pageNum - 1) * pageSize);
        var rows = stepSignUserMapper.selectDoneByUserId(uid, offset, pageSize);
        long total = stepSignUserMapper.countDoneByUserId(uid);
        return new PagedResult<>(rows.stream().map(this::convertToVO).toList(), total, pageNum, pageSize);
    }

    /**
     * 兼容层：任务详情（别名）
     */
    public TaskVO getTask(String taskId) {
        return getTaskDetail(taskId);
    }

    /**
     * 兼容层：下一环节（无流程变量）
     */
    public List<Map<String, Object>> getNextSteps(String taskId, Long userId) {
        return getNextStepsAsMap(taskId, Map.of());
    }

    // ==================== 任务办理页面专用方法 ====================

    /**
     * 获取任务办理详情
     * 包含任务信息、表单配置、流程变量、审批历史等
     *
     * @param taskId 任务ID
     * @return 任务详情DTO
     */
    public TaskDetailDTO getTaskDetailForHandle(String taskId) {
        log.info("获取任务办理详情: taskId={}", taskId);

        // 获取任务基本信息
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取实例信息
        InstInfoPO instInfo = instInfoMapper.selectByInstId(task.getInstid());

        // 获取流程变量
        Map<String, Object> variables = flowableEngineService.getTaskVariables(taskId);

        // 获取审批历史
        List<HistoryStepDTO> historyList = getTaskHistory(taskId);

        // 获取流程追溯SVG
        String traceSvg = flowableEngineService.getProcessTraceSvg(task.getInstid());

        // 构建任务详情DTO
        return new TaskDetailDTO(
            task.getTaskId(),
            task.getStepid(),
            task.getStepid(), // stepName需要从步骤定义获取
            task.getInstid(),
            instInfo != null ? instInfo.getName() : null,
            task.getProcKey(),
            task.getProcKey(), // definitionKey
            task.getProcKey(), // definitionName需要从流程定义获取
            instInfo != null ? instInfo.getName() : null,
            instInfo != null ? instInfo.getBusinessKey() : null,
            task.getUserId(), // starterId
            getUserNameById(task.getUserId()),
            task.getUserId(), // assigneeId
            getUserNameById(task.getUserId()),
            task.getDealStatus() != null ? "pending" : "completed",
            null, // priority
            task.getCreateTime() != null ? task.getCreateTime().toString() : null,
            task.getReadTime() != null ? task.getReadTime().toString() : null,
            null, // dueDate
            false, // overdue
            true, // withdrawable
            true, // urgeable
            true, // delegatable
            true, // rejectable
            true, // signable
            null, // formId
            null, // formVersion
            null, // formConfig
            variables,
            historyList,
            traceSvg
        );
    }

    /**
     * 获取任务变量
     *
     * @param taskId 任务ID
     * @return 流程变量Map
     */
    public Map<String, Object> getTaskVariables(String taskId) {
        log.info("获取任务变量: taskId={}", taskId);
        return flowableEngineService.getTaskVariables(taskId);
    }

    /**
     * 获取任务审批历史
     *
     * @param taskId 任务ID
     * @return 审批历史列表
     */
    public List<HistoryStepDTO> getTaskHistory(String taskId) {
        log.info("获取任务审批历史: taskId={}", taskId);

        // 获取任务信息
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取意见列表
        List<OpinionPO> opinions = opinionMapper.selectByInstId(task.getInstid());

        // 转换为HistoryStepDTO
        return opinions.stream().map(opinion -> new HistoryStepDTO(
            opinion.getStepId(),
            opinion.getStepId(), // stepKey
            opinion.getStepId(), // stepName
            opinion.getUserId(),
            getUserNameById(opinion.getUserId()),
            "completed", // status
            opinion.getOpinionTypeStr(), // result
            opinion.getContent(),
            opinion.getCreateTime() != null ? opinion.getCreateTime().toString() : null,
            opinion.getCreateTime() != null ? opinion.getCreateTime().toString() : null,
            null // duration
        )).toList();
    }

    /**
     * 完成任务办理
     *
     * @param taskId 任务ID
     * @param request 完成任务请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleCompleteTask(String taskId, TaskCompleteRequest request) {
        log.info("完成任务办理: taskId={}, comment={}", taskId, request.getComment());

        // 构建变量
        Map<String, Object> variables = new HashMap<>();
        if (request.getFormData() != null) {
            variables.putAll(request.getFormData());
        }
        if (request.getVariables() != null) {
            variables.putAll(request.getVariables());
        }
        if (request.getComment() != null) {
            variables.put("opinion", request.getComment());
        }
        if (request.getApprovalResult() != null) {
            variables.put("approvalResult", request.getApprovalResult());
        }

        // 完成任务
        flowableEngineService.completeTask(taskId, variables);

        // 记录审批意见
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null && request.getComment() != null) {
            OpinionPO opinion = new OpinionPO();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            fillOpinionOperator(opinion, null);
            opinion.setContent(request.getComment());
            opinion.setOpinionTypeStr("approve");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insertOpinion(opinion);
        }

        log.info("任务办理完成: taskId={}", taskId);
    }

    /**
     * 转交任务
     *
     * @param taskId 任务ID
     * @param request 转交请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleDelegateTask(String taskId, TaskDelegateRequest request) {
        log.info("转交任务: taskId={}, targetUserId={}, reason={}",
                taskId, request.getUserId(), request.getReason());

        flowableEngineService.delegateTask(taskId, request.getUserId());

        // 记录转交意见
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null) {
            OpinionPO opinion = new OpinionPO();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            fillOpinionOperator(opinion, null);
            opinion.setContent("任务转交给: " + getUserNameById(request.getUserId()) +
                    (request.getReason() != null ? "，原因: " + request.getReason() : ""));
            opinion.setOpinionTypeStr("delegate");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insertOpinion(opinion);
        }

        log.info("任务转交成功: taskId={}", taskId);
    }

    /**
     * 退回任务
     *
     * @param taskId 任务ID
     * @param request 退回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleBackTask(String taskId, TaskBackRequest request) {
        log.info("退回任务: taskId={}, targetStepKey={}, reason={}",
                taskId, request.getTargetStepKey(), request.getReason());

        if (request.getTargetStepKey() != null && !request.getTargetStepKey().isEmpty()) {
            // 驳回到指定步骤
            flowableEngineService.rejectTask(taskId, request.getTargetStepKey(), request.getReason());
        } else {
            // 退回上一步
            flowableEngineService.rejectToPreviousStep(taskId, request.getReason());
        }

        // 记录退回意见
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null) {
            OpinionPO opinion = new OpinionPO();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            fillOpinionOperator(opinion, null);
            opinion.setContent("任务退回" + (request.getReason() != null ? "，原因: " + request.getReason() : ""));
            opinion.setOpinionTypeStr("back");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insertOpinion(opinion);
        }

        log.info("任务退回成功: taskId={}", taskId);
    }

    /**
     * 驳回任务
     *
     * @param taskId 任务ID
     * @param request 驳回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleRejectTask(String taskId, TaskRejectRequest request) {
        log.info("驳回任务: taskId={}, opinion={}", taskId, request.getOpinion());

        if (request.getTargetStepId() != null && !request.getTargetStepId().isEmpty()) {
            // 驳回到指定步骤
            flowableEngineService.rejectTask(taskId, request.getTargetStepId(), request.getOpinion());
        } else {
            // 驳回到发起人
            flowableEngineService.rejectToPreviousStep(taskId, request.getOpinion());
        }

        // 记录驳回意见
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null) {
            OpinionPO opinion = new OpinionPO();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            fillOpinionOperator(opinion, null);
            opinion.setContent(request.getOpinion() != null ? request.getOpinion() : "任务驳回");
            opinion.setOpinionTypeStr("reject");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionMapper.insertOpinion(opinion);
        }

        log.info("任务驳回成功: taskId={}", taskId);
    }

    // ==================== 临时会签人功能 ====================

    /**
     * 添加临时会签人
     * 在会签场景下动态增加临时签收人
     * 临时会签人不能影响原会签逻辑，只作为额外审批人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param userId 操作人ID
     * @param opinion 添加意见
     * @return 临时会签记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String addTempSignUser(String taskId, String targetUserId, String userId, String opinion) {
        log.info("添加临时会签人: taskId={}, targetUserId={}, userId={}, opinion={}",
                taskId, targetUserId, userId, opinion);

        // 开发时间：2026-09-11 — 操作人强制取登录态
        String operatorId = resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank()) {
            operatorId = userId;
        }
        if (operatorId == null || operatorId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前操作人");
        }

        // 验证任务存在
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        org.flowable.task.api.Task flowTask = null;
        try {
            flowTask = flowableEngineService.getTaskById(taskId);
        } catch (Exception ignore) {
            // 可能非 Flowable 任务 id
        }
        String assignee = flowTask != null ? flowTask.getAssignee() : null;
        if (!isAuthorizedTaskHandler(taskId, operatorId, assignee)
                && !org.flowengine.common.security.utils.SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException("无权添加临时会签人：当前用户不是该任务办理人");
        }

        // 检查目标用户是否已是会签人
        if (tempSignUserMapper.isTempSignUser(targetUserId, taskId)) {
            throw new WorkflowBusinessException("该用户已是临时会签人");
        }

        // 获取用户信息
        SysUserPO targetUser = sysUserMapper.selectByUserId(Long.valueOf(targetUserId));
        if (targetUser == null) {
            throw new WorkflowBusinessException("目标用户不存在: " + targetUserId);
        }

        SysUserPO operatorUser;
        try {
            operatorUser = sysUserMapper.selectByUserId(Long.valueOf(operatorId));
        } catch (Exception e) {
            operatorUser = null;
        }

        // 获取流程定义名称
        String stepName = task.getStepid();

        // 创建临时会签人记录
        String tempSignUserId = UUID.randomUUID().toString().replace("-", "");
        TempSignUserPO tempSignUser = new TempSignUserPO();
        tempSignUser.setTempSignUserId(tempSignUserId);
        tempSignUser.setInstId(task.getInstid());
        tempSignUser.setProcKey(task.getProcKey());
        tempSignUser.setStepId(task.getStepid());
        tempSignUser.setStepName(stepName);
        tempSignUser.setUserId(targetUserId);
        tempSignUser.setUserName(targetUser.getUserName());
        tempSignUser.setTaskId(null); // 临时会签人没有独立任务ID
        tempSignUser.setParentTaskId(taskId);
        tempSignUser.setAddUserId(operatorId);
        tempSignUser.setAddUserName(operatorUser != null ? operatorUser.getUserName() : operatorId);
        tempSignUser.setAddTime(LocalDateTime.now());
        tempSignUser.setDealStatus(0); // 待办理
        tempSignUser.setValidStatus(1); // 有效
        tempSignUser.setAffectFlow(0); // 不影响主流程
        tempSignUser.setDelFlag(0);
        tempSignUser.setCreateTime(LocalDateTime.now());
        tempSignUser.setUpdateTime(LocalDateTime.now());

        tempSignUserMapper.insert(tempSignUser);

        // 在Flowable中为任务添加候选用户
        flowableEngineService.addCandidateUser(taskId, targetUserId);

        // 记录意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        fillOpinionOperator(opinionRecord, operatorId);
        opinionRecord.setContent("添加临时会签人: " + targetUser.getUserName() +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("addTempSign");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insertOpinion(opinionRecord);

        // 记录操作日志
        logTaskAction(task.getInstid(), taskId, operatorId, operatorUser != null ? operatorUser.getUserName() : operatorId,
                "addTempSign", "添加临时会签人: " + targetUser.getUserName(), null);

        log.info("添加临时会签人成功: tempSignUserId={}, targetUserId={}", tempSignUserId, targetUserId);
        return tempSignUserId;
    }

    public String addTempSignUserByInstStep(String instId, String stepId, String targetUserId, String userId, String opinion) {
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("实例ID不能为空");
        }
        if (stepId == null || stepId.isBlank()) {
            throw new WorkflowBusinessException("步骤ID不能为空");
        }
        List<StepSignUserPO> tasks = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
        StepSignUserPO currentTask = tasks.stream()
                .filter(item -> item.getDealStatus() == null || item.getDealStatus() == 0)
                .findFirst()
                .orElse(tasks.isEmpty() ? null : tasks.get(0));
        if (currentTask == null || currentTask.getTaskId() == null || currentTask.getTaskId().isBlank()) {
            throw new WorkflowBusinessException("任务不存在: " + instId + "," + stepId);
        }
        return addTempSignUser(currentTask.getTaskId(), targetUserId, userId, opinion);
    }

    /**
     * 获取临时会签人列表
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 临时会签人列表
     */
    public List<TempSignUserPO> getTempSignUsers(String instId, String stepId) {
        log.info("获取临时会签人: instId={}, stepId={}", instId, stepId);
        if (stepId != null && !stepId.isEmpty()) {
            return tempSignUserMapper.selectByInstIdAndStepId(instId, stepId);
        }
        return tempSignUserMapper.selectByInstId(instId);
    }

    /**
     * 获取用户的临时会签待办任务
     *
     * @param userId 用户ID
     * @return 待处理的临时会签任务列表
     */
    public List<TempSignUserPO> getPendingTempSignTasks(String userId) {
        log.info("获取临时会签待办: userId={}", userId);
        return tempSignUserMapper.selectPendingByUserId(userId);
    }

    /**
     * 获取临时会签人数量统计
     *
     * @param userId 用户ID
     * @return 待处理数量
     */
    public long countPendingTempSignTasks(String userId) {
        return tempSignUserMapper.countPendingByUserId(userId);
    }

    // ==================== 转发任务功能（保留原办理人） ====================

    /**
     * 转发任务 - 任务转给其他人但保留原办理记录
     * 原办理人仍然保留办理权限
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param opinion 转发意见
     * @param userId 操作人ID
     * @param keepOriginalPermission 是否保留原办理人权限
     * @return 转发记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String forwardTaskWithRecord(String taskId, String targetUserId, String opinion,
                                        String userId, boolean keepOriginalPermission) {
        log.info("转发任务: taskId={}, targetUserId={}, userId={}, keepOriginal={}",
                taskId, targetUserId, userId, keepOriginalPermission);

        // 验证任务存在
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取原办理人信息
        String fromUserId = task.getUserId();
        SysUserPO fromUser = sysUserMapper.selectByUserId(Long.valueOf(fromUserId));
        SysUserPO toUser = sysUserMapper.selectByUserId(Long.valueOf(targetUserId));
        SysUserPO operatorUser = sysUserMapper.selectByUserId(Long.valueOf(userId));

        if (toUser == null) {
            throw new WorkflowBusinessException("目标用户不存在: " + targetUserId);
        }

        // 创建转发记录
        String forwardRecordId = UUID.randomUUID().toString().replace("-", "");
        ForwardRecordPO forwardRecord = new ForwardRecordPO();
        forwardRecord.setForwardRecordId(forwardRecordId);
        forwardRecord.setInstId(task.getInstid());
        forwardRecord.setProcKey(task.getProcKey());
        forwardRecord.setStepId(task.getStepid());
        forwardRecord.setStepName(task.getStepid()); // 步骤名称
        forwardRecord.setTaskId(taskId);
        forwardRecord.setFromUserId(fromUserId);
        forwardRecord.setFromUserName(fromUser != null ? fromUser.getUserName() : fromUserId);
        forwardRecord.setFromDeptName(null); // 可从用户服务获取
        forwardRecord.setToUserId(targetUserId);
        forwardRecord.setToUserName(toUser.getUserName());
        forwardRecord.setToDeptName(null);
        forwardRecord.setForwardUserId(userId);
        forwardRecord.setForwardUserName(operatorUser != null ? operatorUser.getUserName() : userId);
        forwardRecord.setForwardTime(LocalDateTime.now());
        forwardRecord.setForwardOpinion(opinion);
        forwardRecord.setForwardStatus(0); // 待处理
        forwardRecord.setKeepOriginalPermission(keepOriginalPermission ? 1 : 0);
        forwardRecord.setOriginalCanHandle(keepOriginalPermission ? 1 : 0);
        forwardRecord.setNewTaskId(null);
        forwardRecord.setForwardLevel(1);
        forwardRecord.setParentForwardId(null);
        forwardRecord.setNotifyStatus(keepOriginalPermission ? 2 : 1); // 保留权限时通知双方
        forwardRecord.setDelFlag(0);
        forwardRecord.setCreateTime(LocalDateTime.now());
        forwardRecord.setUpdateTime(LocalDateTime.now());

        forwardRecordMapper.insert(forwardRecord);

        // 在Flowable中执行转发：为目标用户创建任务
        // 通过委托方式实现，委托后原任务会被目标用户处理
        flowableEngineService.delegateTask(taskId, targetUserId);

        // 如果保留原办理人权限，需要将原办理人添加为候选用户
        if (keepOriginalPermission) {
            flowableEngineService.addCandidateUser(taskId, fromUserId);
        }

        // 记录意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("转发任务给: " + toUser.getUserName() +
                "，" + (keepOriginalPermission ? "原办理人保留权限" : "原办理人不再有权限") +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("forward");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        // 记录操作日志
        logTaskAction(task.getInstid(), taskId, userId,
                operatorUser != null ? operatorUser.getUserName() : userId,
                "forward", "转发任务给: " + toUser.getUserName(), null);

        // 更新统计
        if (keepOriginalPermission) {
            // 保留权限时：目标用户待办+1，原用户不变
            statsCounterService.onTaskAssigned(targetUserId, task.getProcKey());
        } else {
            // 不保留权限时：目标用户待办+1，原用户待办-1
            statsCounterService.onTaskTransferred(fromUserId, targetUserId, task.getProcKey());
        }

        log.info("转发任务成功: forwardRecordId={}, targetUserId={}", forwardRecordId, targetUserId);
        return forwardRecordId;
    }

    /**
     * 转发任务（默认保留原办理人权限）
     */
    public String forwardTaskWithRecord(String taskId, String targetUserId, String opinion, String userId) {
        return forwardTaskWithRecord(taskId, targetUserId, opinion, userId, true);
    }

    /**
     * 获取转发记录列表
     *
     * @param instId 流程实例ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecords(String instId) {
        log.info("获取转发记录: instId={}", instId);
        return forwardRecordMapper.selectByInstId(instId);
    }

    /**
     * 获取任务的所有转发记录
     *
     * @param taskId 任务ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecordsByTaskId(String taskId) {
        log.info("获取任务转发记录: taskId={}", taskId);
        return forwardRecordMapper.selectByTaskId(taskId);
    }

    /**
     * 获取用户作为转发目标的待处理任务
     *
     * @param userId 用户ID
     * @return 待处理转发记录列表
     */
    public List<ForwardRecordPO> getPendingForwardTasks(String userId) {
        log.info("获取待处理转发任务: userId={}", userId);
        return forwardRecordMapper.selectPendingByToUserId(userId);
    }

    /**
     * 获取用户作为原办理人的转发任务（保留权限的）
     *
     * @param userId 用户ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecordsAsOriginal(String userId) {
        log.info("获取原办理人转发记录: userId={}", userId);
        return forwardRecordMapper.selectByFromUserId(userId);
    }

    /**
     * 检查用户是否有任务办理权限（包括原办理人和转发目标）
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否有权限
     */
    public boolean hasTaskHandlePermission(String taskId, String userId) {
        // 检查是否是转发目标
        if (forwardRecordMapper.isForwardTarget(userId, taskId)) {
            return true;
        }
        // 检查是否是原办理人（保留权限的）
        if (forwardRecordMapper.hasOriginalPermission(userId, taskId)) {
            return true;
        }
        // 检查是否是任务的直接办理人
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null && userId.equals(task.getUserId())) {
            return true;
        }
        return false;
    }

    /**
     * 取消签收任务 - 将签收的任务释放回待签收池
     * 对应 flowsvc 的取消签收接口
     */
    @Transactional(rollbackFor = Exception.class)
    public void unclaimTask(String taskId) {
        log.info("[取消签收] taskId={}", taskId);
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        // 调用 Flowable 引擎的取消签收
        flowableEngineService.unclaimTask(taskId);
        log.info("[取消签收] 成功: taskId={}", taskId);
    }

    // ==================== 工具方法 ====================

    /**
     * 根据用户ID获取用户名
     */
    private String getUserNameById(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        try {
            SysUserPO user = sysUserMapper.selectByUserId(Long.valueOf(userId));
            return user != null ? user.getUserName() : userId;
        } catch (Exception e) {
            log.warn("获取用户信息失败: userId={}", userId, e);
            return userId;
        }
    }

    /**
     * 记录任务操作日志
     * 20260731-修复：之前是占位实现（只 log.debug，不写库）。
     * 现在通过 ProcessOperateLogMapper.insertSafe 真正写入 fe_wf_operate_log 表，
     * 确保后端关键操作（加签/转发/委托/抄送等）都有审计记录。
     */
    private void logTaskAction(String instId, String taskId, String userId, String userName, String action, String content, Map<String, Object> extraData) {
        try {
            org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO logPO =
                    new org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO();
            logPO.setId(IdWorker.getId());
            logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
            logPO.setProcessInstanceId(instId);
            logPO.setTaskId(taskId);
            logPO.setOperator(userId != null ? userId : "unknown");
            logPO.setOperatorName(userName);
            // DB 表只有 action 列没有 operate_type，operateType 实际是 action
            String resolvedAction = action != null ? action : "UNKNOWN";
            logPO.setAction(resolvedAction);
            logPO.setOperateType(resolvedAction);
            logPO.setOperateContent(content);
            logPO.setOperateTime(LocalDateTime.now());
            logPO.setDelFlag(0);
            if (extraData != null && !extraData.isEmpty()) {
                logPO.setExtraData(new ObjectMapper().writeValueAsString(extraData));
            }
            processOperateLogMapper.insertSafe(logPO);
        } catch (Exception e) {
            // 日志写入失败不影响主流程，仅记录 warn
            log.warn("[TaskApplicationService] logTaskAction 写入操作日志失败: instId={}, action={}, err={}",
                    instId, action, e.getMessage());
        }
    }

    /**
     * 20260731-新增：流程数据完整性诊断。
     * <p>
     * 检查某实例相关的 6 张表是否数据齐全，用于端到端测试 / 排错。
     * 任何 @GetMapping("/diagnose") 都可以调用此接口查看流程状态。
     * </p>
     *
     * @param instId 流程实例 ID
     * @return 诊断报告 Map
     */
    public java.util.Map<String, Object> diagnoseFlowData(String instId) {
        java.util.Map<String, Object> report = new java.util.LinkedHashMap<>();
        report.put("instId", instId);
        java.util.List<String> issues = new java.util.ArrayList<>();

        // 1. inst_info
        InstInfoPO info = instInfoMapper.selectByInstId(instId);
        if (info == null) {
            issues.add("❌ fe_wf_inst_info: 记录不存在");
        } else {
            report.put("inst_info.status", info.getStatus());
            report.put("inst_info.current_step_name", info.getCurrentStepName());
            if (info.getStatus() == null) issues.add("⚠️ inst_info.status 为 null");
        }

        // 2. step_sign_user
        var signUsers = stepSignUserMapper.selectByInstId(instId);
        report.put("step_sign_user.count", signUsers == null ? 0 : signUsers.size());
        if (signUsers == null || signUsers.isEmpty()) {
            issues.add("❌ fe_wf_step_sign_user: 没有任何待办记录");
        }

        // 3. inst_step (核心问题表)
        var instSteps = instStepMapper.selectByInstId(instId);
        report.put("inst_step.count", instSteps == null ? 0 : instSteps.size());
        if (instSteps != null) {
            long finished = instSteps.stream().filter(s -> s.getDealTime() != null).count();
            long pending = instSteps.stream().filter(s -> s.getDealTime() == null).count();
            report.put("inst_step.finished", finished);
            report.put("inst_step.pending", pending);
            if (finished == 0 && (signUsers == null || signUsers.isEmpty())) {
                issues.add("❌ fe_wf_inst_step: 无任何已完成记录（步骤条会卡在'申请'）");
            }
        }

        // 4. opinion
        var opinions = opinionMapper.selectByInstId(instId);
        report.put("opinion.count", opinions == null ? 0 : opinions.size());

        // 5. operate_log
        var logs = processOperateLogMapper.selectByProcessInstanceId(instId);
        report.put("operate_log.count", logs == null ? 0 : logs.size());
        if (logs == null || logs.isEmpty()) {
            issues.add("⚠️ fe_wf_operate_log: 没有任何操作日志");
        }

        // 6. stepsForFrontend 模拟走一步
        if (info != null) {
            try {
                org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService pias =
                    org.flowengine.common.core.utils.SpringUtils.getBean(org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService.class);
                // 直接调私有不方便，改为通过 /process/instance/profile?instId=X 路径（让前端触发）
                report.put("frontend_trigger", "重新打开详情页触发 getProfileDetail + syncFlowableHistoryToInstStep");
            } catch (Exception e) {
                log.warn("[diagnoseFlowData] 获取 ProcessInstanceApplicationService 失败: {}", e.getMessage());
            }
        }

        report.put("issues", issues);
        report.put("healthy", issues.isEmpty());
        return report;
    }
}
