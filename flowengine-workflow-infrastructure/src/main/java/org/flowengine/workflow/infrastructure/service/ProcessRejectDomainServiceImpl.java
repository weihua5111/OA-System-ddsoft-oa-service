package org.flowengine.workflow.infrastructure.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService;
import org.flowengine.workflow.domain.service.ProcessRejectRules;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowable.engine.ProcessEngine;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowable.task.api.history.HistoricTaskInstanceQuery;
import org.flowable.task.api.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程退回领域服务实现（infrastructure层）
 *
 */
@Service
@RequiredArgsConstructor
public class ProcessRejectDomainServiceImpl implements IProcessRejectDomainService {

    private static final Logger log = LoggerFactory.getLogger(ProcessRejectDomainServiceImpl.class);

    private final InstInfoMapper instInfoMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final OpinionMapper opinionMapper;
    private final InstBackMapper instBackMapper;
    private final FlowableEngineService flowableEngineService;
    private final ProcessEngine processEngine;
    /**
     * 系统用户查询 —— 用于在写入退回记录时拿到发起人/上一步审批人的姓名展示。
     * 之前依赖 InstInfoPO.getStarterName()（dummy 返回 null），导致退回时"toUserName"为空。
     */
    private final SysUserMapper sysUserMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BackResult rejectToStarter(String instId, String stepId, String userId, String userName, String opinion) {
        log.info("退回给发起人: instId={}, stepId={}, userId={}", instId, stepId, userId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + instId);
        }

        BackValidationResult validation = validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        String starterId = instInfo.getStarter();
        if (starterId == null || starterId.isBlank()) {
            throw new WorkflowBusinessException("未找到流程发起人");
        }

        // ★ 主动注入发起人姓名到 instInfo —— 后续 instInfo.getStarterName() 才能返回真实姓名
        instInfo.setStarterName(safeLookupUserName(starterId));

        Task currentTask = flowableEngineService.getTaskById(
                stepSignUserMapper.selectByInstId(instId).stream()
                        .filter(s -> stepId.equals(s.getStepId()))
                        .filter(s -> userId.equals(s.getUserId()))
                        .findFirst()
                        .map(StepSignUserPO::getTaskId)
                        .orElse(null)
        );

        String startUserTaskId = findStartUserTaskId(instId);
        if (startUserTaskId == null) {
            throw new WorkflowBusinessException("未找到发起人任务节点");
        }

        // 退回给发起人 - 记录操作（Flowable 8.0 不支持 BackPrevStepCmd）
        log.info("退回给发起人: taskId={}, targetStepId={}", 
                currentTask != null ? currentTask.getId() : "null", startUserTaskId);

        StepSignUserPO currentSignUser = stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .orElse(null);

        if (currentSignUser != null) {
            currentSignUser.setDealStatus(1);
            currentSignUser.setDealTime(LocalDateTime.now());
            stepSignUserMapper.updateById(currentSignUser);
        }

        Task newTask = flowableEngineService.getTaskById(startUserTaskId);
        String newTaskId = newTask != null ? newTask.getId() : null;

        InstBackPO backRecord = new InstBackPO();
        backRecord.setInstId(instId);
        backRecord.setFromStepId(stepId);
        backRecord.setFromStepName(findStepName(instId, stepId));
        backRecord.setFromUserId(userId);
        backRecord.setFromUserName(userName);
        backRecord.setToStepId(startUserTaskId);
        backRecord.setToStepName("发起人");
        backRecord.setToUserId(starterId);
        backRecord.setToUserName(instInfo.getStarterName());
        backRecord.setBackTime(LocalDateTime.now());
        backRecord.setToTaskId(newTaskId);
        backRecord.setBackType(BACK_TYPE_TO_STARTER);
        backRecord.setOpinion(opinion);
        backRecord.setCreateTime(LocalDateTime.now());
        instBackMapper.insert(backRecord);

        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(instId);
        opinionRecord.setStepId(stepId);
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion);
        opinionRecord.setOpinionTypeStr("back");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        log.info("退回给发起人完成: instId={}, toUserId={}", instId, starterId);
        return new BackResult(
                true, BACK_TYPE_TO_STARTER, stepId, backRecord.getFromStepName(),
                startUserTaskId, "发起人", starterId, instInfo.getStarterName(),
                newTaskId, "退回给发起人成功"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BackResult rejectToPrevStep(String instId, String stepId, String userId, String userName, String opinion) {
        log.info("退回上一步: instId={}, stepId={}, userId={}", instId, stepId, userId);

        BackValidationResult validation = validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        BackableStep prevStep = findPrevApprovedStep(instId, stepId);
        if (prevStep == null) {
            throw new WorkflowBusinessException("未找到上一步审批记录");
        }

        Task currentTask = stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .map(s -> flowableEngineService.getTaskById(s.getTaskId()))
                .orElse(null);

        // 退回上一步 - 记录操作（Flowable 8.0 不支持 BackPrevStepCmd）
        log.info("退回上一步: taskId={}, targetStepId={}", 
                currentTask != null ? currentTask.getId() : "null", prevStep.stepId());

        StepSignUserPO currentSignUser = stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .orElse(null);

        if (currentSignUser != null) {
            currentSignUser.setDealStatus(1);
            currentSignUser.setDealTime(LocalDateTime.now());
            stepSignUserMapper.updateById(currentSignUser);
        }

        InstBackPO backRecord = new InstBackPO();
        backRecord.setInstId(instId);
        backRecord.setFromStepId(stepId);
        backRecord.setFromStepName(findStepName(instId, stepId));
        backRecord.setFromUserId(userId);
        backRecord.setFromUserName(userName);
        backRecord.setToStepId(prevStep.stepId());
        backRecord.setToStepName(prevStep.stepName());
        backRecord.setToUserId(prevStep.userId());
        backRecord.setToUserName(prevStep.userName());
        backRecord.setBackTime(LocalDateTime.now());
        backRecord.setBackType(BACK_TYPE_TO_PREV);
        backRecord.setOpinion(opinion);
        backRecord.setCreateTime(LocalDateTime.now());
        instBackMapper.insert(backRecord);

        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(instId);
        opinionRecord.setStepId(stepId);
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion);
        opinionRecord.setOpinionTypeStr("back");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        log.info("退回上一步完成: instId={}, toStepId={}", instId, prevStep.stepId());
        return new BackResult(
                true, BACK_TYPE_TO_PREV, stepId, backRecord.getFromStepName(),
                prevStep.stepId(), prevStep.stepName(), prevStep.userId(), prevStep.userName(),
                null, "退回上一步成功"
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BackResult rejectToStep(String instId, String stepId, String targetStepId, String userId, String userName, String opinion) {
        log.info("退回指定步骤: instId={}, stepId={}, targetStepId={}", instId, stepId, targetStepId);

        BackValidationResult validation = validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        Task currentTask = stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .map(s -> flowableEngineService.getTaskById(s.getTaskId()))
                .orElse(null);

        // 退回指定步骤 - 记录操作（Flowable 8.0 不支持 BackPrevStepCmd）
        log.info("退回指定步骤: taskId={}, targetStepId={}", 
                currentTask != null ? currentTask.getId() : "null", targetStepId);

        StepSignUserPO currentSignUser = stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .filter(s -> userId.equals(s.getUserId()))
                .findFirst()
                .orElse(null);

        if (currentSignUser != null) {
            currentSignUser.setDealStatus(1);
            currentSignUser.setDealTime(LocalDateTime.now());
            stepSignUserMapper.updateById(currentSignUser);
        }

        InstBackPO backRecord = new InstBackPO();
        backRecord.setInstId(instId);
        backRecord.setFromStepId(stepId);
        backRecord.setFromStepName(findStepName(instId, stepId));
        backRecord.setFromUserId(userId);
        backRecord.setFromUserName(userName);
        backRecord.setToStepId(targetStepId);
        backRecord.setToStepName(findStepName(instId, targetStepId));
        backRecord.setBackTime(LocalDateTime.now());
        backRecord.setBackType(BACK_TYPE_TO_STEP);
        backRecord.setOpinion(opinion);
        backRecord.setCreateTime(LocalDateTime.now());
        instBackMapper.insert(backRecord);

        log.info("退回指定步骤完成: instId={}, toStepId={}", instId, targetStepId);
        return new BackResult(
                true, BACK_TYPE_TO_STEP, stepId, backRecord.getFromStepName(),
                targetStepId, backRecord.getToStepName(), null, null,
                null, "退回指定步骤成功"
        );
    }

    @Override
    public BackValidationResult validateBackPermission(String instId, String stepId, String userId) {
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        // 20261212-chenweihua：判定归位 ProcessRejectRules；待办行用 Supplier 延迟查询，
        // 保持原先「实例不存在/状态不允许时不再查签字人」的访问顺序。
        // 按当前步骤过滤属取数口径，留在此处；行投影字段一一对应，无转换。
        return ProcessRejectRules.validateBack(
                instInfo != null,
                instInfo != null ? instInfo.getStatus() : null,
                () -> stepSignUserMapper.selectByInstId(instId).stream()
                        .filter(s -> stepId.equals(s.getStepId()))
                        .map(s -> new StepSignUserRow(s.getUserId(), s.getUserType(), s.getDealStatus(), s.getTaskId()))
                        .toList(),
                userId);
    }

    @Override
    public List<BackableStep> getBackableSteps(String instId, String stepId) {
        List<OpinionPO> opinions = opinionMapper.selectByInstId(instId);

        // opinionType 是 Integer 码（OpinionPO.TYPE_CODE_TO_INT：approve=3），
        // 旧写法拿字符串 "approve"/"pass" 与 Integer 比较恒 false，可退回步骤恒空。
        // "pass" 属 approvalResult 码表而非 opinionType 码表（全仓无任何写入方），只比 approve=3。
        return opinions.stream()
                .filter(o -> Integer.valueOf(3).equals(o.getOpinionType()))
                .collect(Collectors.groupingBy(OpinionPO::getStepId))
                .entrySet().stream()
                .filter(e -> !e.getKey().equals(stepId))
                .map(e -> {
                    OpinionPO latest = e.getValue().stream()
                            .max(Comparator.comparing(OpinionPO::getCreateTime))
                            .orElse(e.getValue().get(0));
                    return new BackableStep(
                            latest.getStepId(),
                            findStepName(instId, latest.getStepId()),
                            latest.getUserId(),
                            null,
                            latest.getCreateTime(),
                            null
                    );
                })
                .toList();
    }

    private String findStartUserTaskId(String instId) {
        HistoricTaskInstanceQuery query = processEngine.getHistoryService()
                .createHistoricTaskInstanceQuery()
                .processInstanceId(instId)
                .finished();
        List<HistoricTaskInstance> tasks = query.list();
        if (tasks != null && !tasks.isEmpty()) {
            return tasks.stream()
                    .min(Comparator.comparing(HistoricTaskInstance::getStartTime))
                    .map(HistoricTaskInstance::getTaskDefinitionKey)
                    .orElse(null);
        }
        return null;
    }

    private BackableStep findPrevApprovedStep(String instId, String currentStepId) {
        List<OpinionPO> opinions = opinionMapper.selectByInstId(instId);

        // 同 getBackableSteps：opinionType 为 Integer 码，approve=3；字符串比较恒 false 已修正
        return opinions.stream()
                .filter(o -> Integer.valueOf(3).equals(o.getOpinionType()))
                .filter(o -> !currentStepId.equals(o.getStepId()))
                .max(Comparator.comparing(OpinionPO::getCreateTime))
                .map(o -> new BackableStep(
                        o.getStepId(),
                        findStepName(instId, o.getStepId()),
                        o.getUserId(),
                        o.getUserId(),
                        o.getCreateTime(),
                        null
                ))
                .orElse(null);
    }

    private String findStepName(String instId, String stepId) {
        return stepSignUserMapper.selectByInstId(instId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .findFirst()
                .map(s -> stepId)
                .orElse(stepId);
    }

    /**
     * 安全地查询用户名（兼容 String/Long userId，不抛异常）。
     * 用于退回/驳回场景写入 toUserName 字段，保证历史记录可读。
     */
    private String safeLookupUserName(String userId) {
        if (userId == null || userId.isBlank()) {
            return "";
        }
        try {
            SysUserPO user = sysUserMapper.selectUserDetailById(userId);
            if (user != null) {
                if (user.getNickName() != null && !user.getNickName().isBlank()) {
                    return user.getNickName();
                }
                if (user.getUserName() != null && !user.getUserName().isBlank()) {
                    return user.getUserName();
                }
            }
        } catch (Throwable t) {
            // DB 类型转换异常或查询异常 —— 静默降级，不影响主流程
        }
        return userId;
    }
}
