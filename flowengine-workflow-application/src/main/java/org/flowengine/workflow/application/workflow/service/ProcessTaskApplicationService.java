package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessTaskVO;
import org.flowengine.workflow.application.workflow.vo.ProcOpinionVO;
import org.flowengine.workflow.application.workflow.vo.ProcTaskVO;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.opinion.ProcOpinion;
import org.flowengine.workflow.domain.model.task.ProcTask;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.ProcTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 流程任务应用服务
 *
 */
@Service
@RequiredArgsConstructor
public class ProcessTaskApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessTaskApplicationService.class);

    private final ProcTaskRepository procTaskRepository;
    private final ProcOpinionRepository procOpinionRepository;
    private final OpinionApplicationService opinionApplicationService;
    private final FlowableEngineGateway flowableEngineGateway;

    /**
     * 分页查询流程任务
     */
    public List<ProcTaskVO> queryPage(ProcessTaskQueryDTO query) {
        log.info("查询流程任务列表: assignee={}, status={}", query.getAssignee(), query.getStatus());

        // Wrapper 拼装与分页口径下沉 ProcTaskRepositoryAdapter（第十批），条件/排序/整除页码逐字保持
        List<ProcTask> taskList = procTaskRepository.findPage(
                query.getAssignee(), query.getStatus(), query.getProcDefKey(),
                query.getProcInstId(), query.getBusinessKey(),
                query.getPageNum(), query.getPageSize());
        return WorkflowPOConverter.INSTANCE.toProcTaskVOListFromDomain(taskList);
    }

    /**
     * 查询待办任务
     */
    public List<ProcTaskVO> getTodoTasks(String assignee) {
        log.info("查询待办任务: assignee={}", assignee);
        List<ProcTask> taskList = procTaskRepository.findTodoByAssignee(assignee);
        return WorkflowPOConverter.INSTANCE.toProcTaskVOListFromDomain(taskList);
    }

    /**
     * 根据任务ID查询
     */
    public ProcTaskVO getByTaskId(String taskId) {
        log.info("查询任务详情: taskId={}", taskId);
        ProcTask po = procTaskRepository.findByTaskId(taskId);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在 " + taskId);
        }
        return WorkflowPOConverter.INSTANCE.toProcTaskVOFromDomain(po);
    }

    /**
     * 签收任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void claim(String taskId, String userId) {
        log.info("签收任务: taskId={}, userId={}", taskId, userId);

        ProcTask po = procTaskRepository.findByTaskId(taskId);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在");
        }

        flowableEngineGateway.claimTask(taskId, userId);

        po.setAssignee(userId);
        po.setStatus(1);
        procTaskRepository.updateById(po);

        log.info("签收任务成功: taskId={}", taskId);
    }

    /**
     * 完成任务/审批
     */
    @Transactional(rollbackFor = Exception.class)
    public void complete(ProcessTaskActionDTO dto, String userId) {
        log.info("完成任务: taskId={}, action={}", dto.getTaskId(), dto.getActionType());

        ProcTask po = procTaskRepository.findByTaskId(dto.getTaskId());
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在");
        }

        // 根据操作类型处理
        switch (dto.getActionType()) {
            case "approve" -> flowableEngineGateway.completeTask(dto.getTaskId(), dto.getVariables());
            case "reject" -> flowableEngineGateway.rejectTask(dto.getTaskId(), dto.getOpinion(), null);
            case "back" -> flowableEngineGateway.backTask(dto.getTaskId(), dto.getBackToTaskId());
            case "transfer" -> flowableEngineGateway.transferTask(dto.getTaskId(), dto.getTransferTo());
            case "delegate" -> flowableEngineGateway.delegateTask(dto.getTaskId(), dto.getDelegateTo());
            default -> throw new WorkflowBusinessException("不支持的操作类型: " + dto.getActionType());
        }

        // 记录审批意见
        ProcOpinion opinion = new ProcOpinion();
        opinion.setInstId(po.getProcInstId());
        opinion.setTaskId(dto.getTaskId());
        opinion.setApprover(userId);
        opinion.setOpinion(dto.getOpinion());
        opinion.setResult(dto.getActionType());
        opinion.setApproveTime(java.time.LocalDateTime.now());
        opinion.setBusinessKey(po.getBusinessKey());
        opinion.setBusinessType(po.getBusinessType());
        opinion.setCreateTime(java.time.LocalDateTime.now());
        procOpinionRepository.insert(opinion);

        // 更新任务状态
        po.setStatus(2);
        po.setEndTime(java.time.LocalDateTime.now());
        procTaskRepository.updateById(po);

        log.info("完成任务成功: taskId={}", dto.getTaskId());
    }

    /**
     * 获取意见列表
     */
    public List<ProcOpinionVO> getOpinions(String instId, String stepId) {
        log.info("查询意见列表: instId={}, stepId={}", instId, stepId);
        // 旧 ProcOpinionMapper 的投影没有 login_name/content，
        // 无法判断意见作者与步骤，导致协同工作的意见可见性配置对该接口完全失效。
        // 改走已接入脱敏的领域查询；写入侧仍沿用 ProcOpinionMapper，字段保持不变。
        List<Opinion> opinions;
        if (stepId != null && !stepId.isBlank()) {
            opinions = opinionApplicationService.getOpinionsByInstIdAndStepId(instId, stepId);
        } else {
            opinions = opinionApplicationService.getOpinionsByInstId(instId);
        }
        return WorkflowPOConverter.INSTANCE.toProcOpinionVOListFromDomain(opinions);
    }
}
