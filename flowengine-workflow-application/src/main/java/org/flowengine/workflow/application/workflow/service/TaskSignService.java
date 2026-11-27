package org.flowengine.workflow.application.workflow.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 加签 / 减签 / 临时签收人相关操作。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 *
 * <p>调用约束：事务边界与对 Controller 的暴露面由 {@link TaskApplicationService} 统一收口，
 * 外部一律通过它进入，不要直接注入本类。绕过门面调用虽然当前也能工作，
 * 但会跳过门面上标注的 {@code @Transactional}，事务边界就与经门面进来不一致了。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskSignService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskSignService.class);

    private final FlowableEngineService flowableEngineService;
    private final OpinionMapper opinionMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final SysUserMapper sysUserMapper;
    private final TempSignUserMapper tempSignUserMapper;
    private final TaskSupportService taskSupportService;
    /** 20261127-chenweihua：加签/临时经办人要同步「当前办理人」列（fe_wf_inst_step.deal_user） */
    private final org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper instStepMapper;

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
     * 加签 - 会签前的加签
     * 对应 flowsvc 的 /process/addSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String userId) {
        addSign(instId, stepId, targetUserId, "parallel", userId);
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
     * 减签 - 移除会签中的某个办理人
     * 对应 flowsvc 的 /process/removeSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String userId) {
        removeSign(taskId, targetUserId, null, userId);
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
        String operatorId = taskSupportService.resolveLoginUserId();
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
        if (!taskSupportService.isAuthorizedTaskHandler(taskId, operatorId, assignee)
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

        // 20261127-chenweihua：加签/临时经办人 = 给「当前进行中的步骤」增加一个经办人。
        // 原实现只写 fe_wf_temp_sign_user + Flowable candidate，而待办列表读的是
        // fe_wf_step_sign_user，被加签人根本看不到这条待办、也没有本步骤办理权限。
        // 这里补一条真实的经办人待办行（user_type=2），并同步「当前办理人」列。
        addPendingTempHandlerRow(task, targetUserId);

        // 在Flowable中为任务添加候选用户
        flowableEngineService.addCandidateUser(taskId, targetUserId);

        // 记录意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        taskSupportService.fillOpinionOperator(opinionRecord, operatorId);
        opinionRecord.setContent("添加临时会签人: " + targetUser.getUserName() +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("addTempSign");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insertOpinion(opinionRecord);

        // 记录操作日志
        taskSupportService.logTaskAction(task.getInstid(), taskId, operatorId, operatorUser != null ? operatorUser.getUserName() : operatorId,
                "addTempSign", "添加临时会签人: " + targetUser.getUserName(), null);

        log.info("添加临时会签人成功: tempSignUserId={}, targetUserId={}", tempSignUserId, targetUserId);
        return tempSignUserId;
    }

    /**
     * 20261127-chenweihua：为「被加签人」补一条本步骤的经办人待办（fe_wf_step_sign_user）。
     *
     * <p><b>为什么需要</b>：加签的业务语义是「给当前正在进行的步骤增加多一个经办人」。
     * 待办列表、办理权限、当前办理人三处都只认 fe_wf_step_sign_user；
     * 只写 fe_wf_temp_sign_user 的话，被加签人在列表上看不到这条待办，也无法办理。
     *
     * <p>细节：
     * <ul>
     *   <li>user_type=2（经办人），主办人仍是原办理人，不改变步骤主办；</li>
     *   <li>复用同一条 Flowable 任务（task_id 与原待办一致），办理时走同一 taskId；</li>
     *   <li>temp_status=1 标记「临时加签产生」，便于和步骤原有经办人区分；</li>
     *   <li>sort_no 排在本步骤现有行之后；已存在同人未办行时直接跳过（避免重复待办/唯一索引冲突）。</li>
     * </ul>
     *
     * @param task         当前待办行（提供 instId/stepId/taskId/procKey/版本信息）
     * @param targetUserId 被加签人
     */
    private void addPendingTempHandlerRow(StepSignUserPO task, String targetUserId) {
        String instId = task.getInstid();
        String stepId = task.getStepid();
        List<StepSignUserPO> rows = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);

        // 该用户在本步骤已有未办行 → 不需要再插（否则会同人重复待办）
        boolean alreadyPending = rows != null && rows.stream().anyMatch(r -> targetUserId.equals(r.getUserId())
                && (r.getDealStatus() == null || r.getDealStatus() == 0));
        if (alreadyPending) {
            log.info("[加签] 该用户已是本步骤未办办理人，跳过插入待办: instId={}, stepId={}, userId={}",
                    instId, stepId, targetUserId);
            return;
        }

        int maxSortNo = 0;
        if (rows != null) {
            for (StepSignUserPO row : rows) {
                if (row.getSortNo() != null && row.getSortNo() > maxSortNo) {
                    maxSortNo = row.getSortNo();
                }
            }
        }

        StepSignUserPO pendingRow = new StepSignUserPO();
        pendingRow.setStepSignUserId(UUID.randomUUID().toString().replace("-", ""));
        pendingRow.setInstid(instId);
        pendingRow.setProcKey(task.getProcKey());
        pendingRow.setStepid(stepId);
        pendingRow.setUserId(targetUserId);
        pendingRow.setUserType(2);          // 2-经办人
        pendingRow.setSortNo(maxSortNo + 1);
        pendingRow.setDealStatus(0);         // 0-待办理
        pendingRow.setCreateTime(LocalDateTime.now());
        pendingRow.setShowStatus(1);
        pendingRow.setJumpStatus(0);
        pendingRow.setTempStatus(1);         // 临时加签产生
        pendingRow.setTransferStatus(0);
        pendingRow.setTaskId(task.getTaskId());
        pendingRow.setDelFlag(0);
        pendingRow.setProcVersion(task.getProcVersion());
        pendingRow.setModelId(task.getModelId());
        stepSignUserMapper.insertIgnore(pendingRow);

        // 同步 fe_wf_inst_step.deal_user（列表「当前办理人」取自这一列）
        java.util.LinkedHashSet<String> handlerIds = new java.util.LinkedHashSet<>();
        if (rows != null) {
            for (StepSignUserPO row : rows) {
                if ((row.getDealStatus() == null || row.getDealStatus() == 0)
                        && row.getUserId() != null && !row.getUserId().isBlank()) {
                    handlerIds.add(row.getUserId());
                }
            }
        }
        handlerIds.add(targetUserId);
        instStepMapper.updatePendingCurhandler(instId, stepId, String.join(",", handlerIds));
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

}
