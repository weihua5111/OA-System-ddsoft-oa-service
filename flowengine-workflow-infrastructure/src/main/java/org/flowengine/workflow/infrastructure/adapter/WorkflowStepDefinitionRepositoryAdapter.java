package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WorkflowStepDefinition;
import org.flowengine.workflow.domain.repository.WorkflowStepDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStepDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程步骤定义仓储适配器（DDD Infrastructure 层）
 * 通过 {@link WorkflowStepDefinitionMapper} 操作 {@code fe_workflow_step_definition} 表。
 * <p>
 * 20261014-A0-2 第 6 批：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 口径一字不加不减——
 * {@code del_flag} 过滤、{@code ORDER BY step_order ASC} 等全部留在 Mapper 里。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowStepDefinitionRepositoryAdapter implements WorkflowStepDefinitionRepository {

    private final WorkflowStepDefinitionMapper workflowStepDefinitionMapper;

    @Override
    public List<WorkflowStepDefinition> findByProcId(String procId) {
        return convertToDomainList(workflowStepDefinitionMapper.selectByProcId(procId));
    }

    @Override
    public WorkflowStepDefinition findById(Long id) {
        return convertToDomain(workflowStepDefinitionMapper.selectById(id));
    }

    @Override
    public WorkflowStepDefinition save(WorkflowStepDefinition stepDefinition) {
        WorkflowStepDefinitionPO po = convertToPO(stepDefinition);
        workflowStepDefinitionMapper.insert(po);
        stepDefinition.setId(po.getId());
        return stepDefinition;
    }

    @Override
    public void update(WorkflowStepDefinition stepDefinition) {
        workflowStepDefinitionMapper.updateById(convertToPO(stepDefinition));
    }

    @Override
    public int deleteById(Long id) {
        return workflowStepDefinitionMapper.deleteById(id);
    }

    @Override
    public int updateStepOrder(Long id, Integer stepOrder) {
        return workflowStepDefinitionMapper.updateStepOrder(id, stepOrder);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private WorkflowStepDefinition convertToDomain(WorkflowStepDefinitionPO po) {
        if (po == null) {
            return null;
        }
        WorkflowStepDefinition domain = new WorkflowStepDefinition();
        domain.setId(po.getId());
        domain.setProcId(po.getProcId());
        domain.setStepKey(po.getStepKey());
        domain.setStepName(po.getStepName());
        domain.setStepType(po.getStepType());
        domain.setStepOrder(po.getStepOrder());
        domain.setAssigneeType(po.getAssigneeType());
        domain.setAssigneeValue(po.getAssigneeValue());
        domain.setFormId(po.getFormId());
        domain.setTimeLimit(po.getTimeLimit());
        domain.setTimeLimitAction(po.getTimeLimitAction());
        domain.setAllowBack(po.getAllowBack());
        domain.setAllowTransfer(po.getAllowTransfer());
        domain.setAllowCc(po.getAllowCc());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private WorkflowStepDefinitionPO convertToPO(WorkflowStepDefinition domain) {
        if (domain == null) {
            return null;
        }
        WorkflowStepDefinitionPO po = new WorkflowStepDefinitionPO();
        po.setId(domain.getId());
        po.setProcId(domain.getProcId());
        po.setStepKey(domain.getStepKey());
        po.setStepName(domain.getStepName());
        po.setStepType(domain.getStepType());
        po.setStepOrder(domain.getStepOrder());
        po.setAssigneeType(domain.getAssigneeType());
        po.setAssigneeValue(domain.getAssigneeValue());
        po.setFormId(domain.getFormId());
        po.setTimeLimit(domain.getTimeLimit());
        po.setTimeLimitAction(domain.getTimeLimitAction());
        po.setAllowBack(domain.getAllowBack());
        po.setAllowTransfer(domain.getAllowTransfer());
        po.setAllowCc(domain.getAllowCc());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    private List<WorkflowStepDefinition> convertToDomainList(List<WorkflowStepDefinitionPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
