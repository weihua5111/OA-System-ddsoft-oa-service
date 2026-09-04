package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.repository.StepDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 步骤定义仓储适配器
 * 通过 StepDefinitionMapper 操作 fe_wf_step_definition 表
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class StepDefinitionRepositoryAdapter implements StepDefinitionRepository {

    private final StepDefinitionMapper stepDefinitionMapper;

    @Override
    public List<StepDefinition> findByModelKey(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return List.of();
        }
        List<StepDefinitionPO> list = stepDefinitionMapper.selectByModelKey(modelKey);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * PO 转领域模型
     */
    private StepDefinition toDomain(StepDefinitionPO po) {
        if (po == null) {
            return null;
        }
        return StepDefinition.builder()
                .id(po.getId())
                .stepId(po.getStepId())
                .definitionId(po.getDefinitionId())
                .stepKey(po.getStepKey())
                .stepName(po.getStepName())
                .stepType(po.getStepType())
                .assigneeType(po.getAssigneeType())
                .assigneeExpression(po.getAssigneeExpression())
                .candidateUsers(po.getCandidateUsers())
                .candidateGroups(po.getCandidateGroups())
                .formKey(po.getFormKey())
                .formType(po.getFormType())
                .priority(po.getPriority())
                .timeout(po.getTimeout())
                .notification(po.getNotification())
                .allowBack(po.getAllowBack())
                .allowReject(po.getAllowReject())
                .allowDelegate(po.getAllowDelegate())
                .allowTransfer(po.getAllowTransfer())
                .allowCallback(po.getAllowCallback())
                .autoComplete(po.getAutoComplete())
                .skipExpression(po.getSkipExpression())
                .nextSteps(po.getNextSteps())
                .script(po.getScript())
                .extension(po.getExtension())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}
