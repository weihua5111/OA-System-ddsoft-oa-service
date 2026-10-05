package org.flowengine.workflow.application.workflow.service;

import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import lombok.RequiredArgsConstructor;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 加签 / 减签 / 临时签收人相关操作。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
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
    private final TaskExecutionService taskExecutionService;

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
