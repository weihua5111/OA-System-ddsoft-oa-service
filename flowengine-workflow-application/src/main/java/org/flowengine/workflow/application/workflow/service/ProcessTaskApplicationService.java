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
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcOpinionPO;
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

    private final ProcTaskMapper procTaskMapper;
    private final ProcOpinionMapper procOpinionMapper;
    private final OpinionApplicationService opinionApplicationService;
    private final FlowableEngineService flowableEngineService;

    /**
     * 分页查询流程任务
     */
    public List<ProcTaskVO> queryPage(ProcessTaskQueryDTO query) {
        log.info("查询流程任务列表: assignee={}, status={}", query.getAssignee(), query.getStatus());

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcTaskPO>();

        if (query.getAssignee() != null && !query.getAssignee().isBlank()) {
            wrapper.eq(ProcTaskPO::getAssignee, query.getAssignee());
        }
        if (query.getStatus() != null) {
            wrapper.eq(ProcTaskPO::getStatus, query.getStatus());
        }
        if (query.getProcDefKey() != null && !query.getProcDefKey().isBlank()) {
            wrapper.eq(ProcTaskPO::getProcDefKey, query.getProcDefKey());
        }
        if (query.getProcInstId() != null && !query.getProcInstId().isBlank()) {
            wrapper.eq(ProcTaskPO::getProcInstId, query.getProcInstId());
        }
        if (query.getBusinessKey() != null && !query.getBusinessKey().isBlank()) {
            wrapper.eq(ProcTaskPO::getBusinessKey, query.getBusinessKey());
        }

        wrapper.eq(ProcTaskPO::getDelFlag, 0)
                .orderByDesc(ProcTaskPO::getCreateTime);

        int offset = (query.getPageNum() - 1) * query.getPageSize();
        List<ProcTaskPO> poList = procTaskMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(offset / query.getPageSize() + 1, query.getPageSize()),
                wrapper
        ).getRecords();
        return WorkflowPOConverter.INSTANCE.toProcTaskVOList(poList);
    }

    /**
     * 查询待办任务
     */
    public List<ProcTaskVO> getTodoTasks(String assignee) {
        log.info("查询待办任务: assignee={}", assignee);
        List<ProcTaskPO> poList = procTaskMapper.selectTodoByAssignee(assignee);
        return WorkflowPOConverter.INSTANCE.toProcTaskVOList(poList);
    }

    /**
     * 根据任务ID查询
     */
    public ProcTaskVO getByTaskId(String taskId) {
        log.info("查询任务详情: taskId={}", taskId);
        ProcTaskPO po = procTaskMapper.selectByTaskId(taskId);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在 " + taskId);
        }
        return WorkflowPOConverter.INSTANCE.toProcTaskVO(po);
    }

    /**
     * 签收任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void claim(String taskId, String userId) {
        log.info("签收任务: taskId={}, userId={}", taskId, userId);

        ProcTaskPO po = procTaskMapper.selectByTaskId(taskId);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在");
        }

        flowableEngineService.claimTask(taskId, userId);

        po.setAssignee(userId);
        po.setStatus(1);
        procTaskMapper.updateById(po);

        log.info("签收任务成功: taskId={}", taskId);
    }

    /**
     * 完成任务/审批
     */
    @Transactional(rollbackFor = Exception.class)
    public void complete(ProcessTaskActionDTO dto, String userId) {
        log.info("完成任务: taskId={}, action={}", dto.getTaskId(), dto.getActionType());

        ProcTaskPO po = procTaskMapper.selectByTaskId(dto.getTaskId());
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("任务不存在");
        }

        // 根据操作类型处理
        switch (dto.getActionType()) {
            case "approve" -> flowableEngineService.completeTask(dto.getTaskId(), dto.getVariables());
            case "reject" -> flowableEngineService.rejectTask(dto.getTaskId(), dto.getOpinion(), null);
            case "back" -> flowableEngineService.backTask(dto.getTaskId(), dto.getBackToTaskId());
            case "transfer" -> flowableEngineService.transferTask(dto.getTaskId(), dto.getTransferTo());
            case "delegate" -> flowableEngineService.delegateTask(dto.getTaskId(), dto.getDelegateTo());
            default -> throw new WorkflowBusinessException("不支持的操作类型: " + dto.getActionType());
        }

        // 记录审批意见
        ProcOpinionPO opinion = new ProcOpinionPO();
        opinion.setInstId(po.getProcInstId());
        opinion.setTaskId(dto.getTaskId());
        opinion.setApprover(userId);
        opinion.setOpinion(dto.getOpinion());
        opinion.setResult(dto.getActionType());
        opinion.setApproveTime(java.time.LocalDateTime.now());
        opinion.setBusinessKey(po.getBusinessKey());
        opinion.setBusinessType(po.getBusinessType());
        opinion.setCreateTime(java.time.LocalDateTime.now());
        procOpinionMapper.insert(opinion);

        // 更新任务状态
        po.setStatus(2);
        po.setEndTime(java.time.LocalDateTime.now());
        procTaskMapper.updateById(po);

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
