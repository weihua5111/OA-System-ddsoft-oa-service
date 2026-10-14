package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.repository.ProcessDefinitionCategoryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程定义按分类查询端口适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：通过 {@link ProcessDefinitionMapper} 操作
 * {@code fe_wf_process_definition} 表，PO 与领域模型 {@link ProcessDefinitionVersion}
 * 之间手写逐字段互转（禁反射/BeanUtils），不吞异常，不加 {@code @Primary}。
 *
 * <p>本仓同时存在 {@code ProcessDefinitionVersionRepositoryAdapter}，
 * 二者同表同模型、注入同一 Mapper，只是端口语义切分不同，故各自独立成类。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ProcessDefinitionCategoryRepositoryAdapter implements ProcessDefinitionCategoryRepository {

    private final ProcessDefinitionMapper processDefinitionMapper;

    @Override
    public List<ProcessDefinitionVersion> findByCategoryId(String categoryId) {
        List<ProcessDefinitionPO> poList = processDefinitionMapper.selectByCategoryId(categoryId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(ProcessDefinitionCategoryRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ProcessDefinitionVersion> findAllWithoutCondition() {
        List<ProcessDefinitionPO> poList = processDefinitionMapper.selectList(null);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(ProcessDefinitionCategoryRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static ProcessDefinitionVersion toDomain(ProcessDefinitionPO po) {
        if (po == null) {
            return null;
        }
        return ProcessDefinitionVersion.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .definitionKey(po.getDefinitionKey())
                .name(po.getName())
                .version(po.getVersion())
                .categoryId(po.getCategoryId())
                .description(po.getDescription())
                .bpmnResourceName(po.getBpmnResourceName())
                .diagramResourceName(po.getDiagramResourceName())
                .formKey(po.getFormKey())
                .formType(po.getFormType())
                .suspensionState(po.getSuspensionState())
                .startableInTaskList(po.getStartableInTaskList())
                .deploymentTime(po.getDeploymentTime())
                .tenantId(po.getTenantId())
                .modelId(po.getModelId())
                .modelKey(po.getModelKey())
                .deploymentId(po.getDeploymentId())
                .bpmnXmlSnapshot(po.getBpmnXmlSnapshot())
                .stepSettingsSnapshot(po.getStepSettingsSnapshot())
                .stepDefinitionsSnapshot(po.getStepDefinitionsSnapshot())
                .formConfigsSnapshot(po.getFormConfigsSnapshot())
                .buttonConfigsSnapshot(po.getButtonConfigsSnapshot())
                .participantRulesSnapshot(po.getParticipantRulesSnapshot())
                .timingRulesSnapshot(po.getTimingRulesSnapshot())
                .guideConfigSnapshot(po.getGuideConfigSnapshot())
                .snapshotHash(po.getSnapshotHash())
                .publishedTime(po.getPublishedTime())
                .publishedBy(po.getPublishedBy())
                .instanceCount(po.getInstanceCount())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .createBy(po.getCreateBy())
                .updateBy(po.getUpdateBy())
                .delFlag(po.getDelFlag())
                .build();
    }
}
