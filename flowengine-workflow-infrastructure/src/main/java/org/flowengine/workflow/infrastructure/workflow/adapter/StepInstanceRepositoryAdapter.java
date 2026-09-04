package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.StepInstance;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepInstanceMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepInstancePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 步骤实例仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class StepInstanceRepositoryAdapter implements StepInstanceRepository {

    private final StepInstanceMapper stepInstanceMapper;

    @Override
    public StepInstance save(StepInstance stepInstance) {
        StepInstancePO po = convertToPO(stepInstance);
        stepInstanceMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public StepInstance update(StepInstance stepInstance) {
        StepInstancePO po = convertToPO(stepInstance);
        stepInstanceMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<StepInstance> findById(String id) {
        StepInstancePO po = stepInstanceMapper.selectByStepInstanceId(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<StepInstance> findByProcessInstanceId(String processInstanceId) {
        List<StepInstancePO> pos = stepInstanceMapper.selectByProcessInstanceId(processInstanceId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<StepInstance> findByAssignee(String assignee) {
        // 暂时返回空列表，需要添加对应方法到 StepInstanceMapper
        return List.of();
    }

    @Override
    public List<StepInstance> findByProcessInstanceIdAndStatus(String processInstanceId, String status) {
        // 暂时返回空列表，需要添加对应方法到 StepInstanceMapper
        return List.of();
    }

    @Override
    public void delete(String id) {
        stepInstanceMapper.deleteById(Long.parseLong(id));
    }

    @Override
    public void deleteByProcessInstanceId(String processInstanceId) {
        // 需要添加批量删除方法到 StepInstanceMapper
        // 暂时不实现
    }

    /**
     * PO 转 领域模型
     */
    private StepInstance convertToDomain(StepInstancePO po) {
        if (po == null) {
            return null;
        }
        return StepInstance.builder()
                .id(po.getStepInstanceId())
                .processInstanceId(po.getProcessInstanceId())
                .stepDefinitionId(po.getStepDefinitionId())
                .stepName(po.getStepName())
                .assignee(po.getAssignee())
                .owner(po.getOwner())
                .status(po.getStatus())
                .startTime(po.getStartTime())
                .endTime(po.getEndTime())
                .claimTime(po.getClaimTime())
                .completeTime(po.getCompleteTime())
                .comment(po.getComment())
                .opinion(po.getOpinion())
                .attachment(po.getAttachment())
                .formData(po.getFormData())
                .outcome(po.getOutcome())
                .duration(po.getDuration())
                .tenantId(po.getTenantId())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private StepInstancePO convertToPO(StepInstance stepInstance) {
        if (stepInstance == null) {
            return null;
        }
        StepInstancePO po = new StepInstancePO();
        po.setStepInstanceId(stepInstance.getId());
        po.setProcessInstanceId(stepInstance.getProcessInstanceId());
        po.setStepDefinitionId(stepInstance.getStepDefinitionId());
        po.setStepName(stepInstance.getStepName());
        po.setAssignee(stepInstance.getAssignee());
        po.setOwner(stepInstance.getOwner());
        po.setStatus(stepInstance.getStatus());
        po.setStartTime(stepInstance.getStartTime());
        po.setEndTime(stepInstance.getEndTime());
        po.setClaimTime(stepInstance.getClaimTime());
        po.setCompleteTime(stepInstance.getCompleteTime());
        po.setComment(stepInstance.getComment());
        po.setOpinion(stepInstance.getOpinion());
        po.setAttachment(stepInstance.getAttachment());
        po.setFormData(stepInstance.getFormData());
        po.setOutcome(stepInstance.getOutcome());
        po.setDuration(stepInstance.getDuration());
        po.setTenantId(stepInstance.getTenantId());
        return po;
    }
}
