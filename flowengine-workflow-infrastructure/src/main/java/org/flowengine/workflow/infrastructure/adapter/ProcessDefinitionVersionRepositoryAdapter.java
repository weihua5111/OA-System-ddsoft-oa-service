package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程定义版本快照仓储适配器
 * 通过 ProcessDefinitionMapper 操作 fe_wf_process_definition 表
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class ProcessDefinitionVersionRepositoryAdapter implements ProcessDefinitionVersionRepository {

    private final ProcessDefinitionMapper processDefinitionMapper;

    @Override
    public Optional<ProcessDefinitionVersion> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(processDefinitionMapper.selectById(id)));
    }

    @Override
    public ProcessDefinitionVersion save(ProcessDefinitionVersion version) {
        ProcessDefinitionPO po = toPO(version);
        processDefinitionMapper.insert(po);
        version.setId(po.getId());
        return version;
    }

    @Override
    public Integer findMaxVersionByKey(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return null;
        }
        return processDefinitionMapper.selectMaxVersionByKey(modelKey);
    }

    @Override
    public long countActiveInstancesByVersion(String modelKey, Integer version) {
        if (modelKey == null || version == null) {
            return 0;
        }
        return processDefinitionMapper.countActiveInstancesByVersion(modelKey, version);
    }

    @Override
    public List<ProcessDefinitionVersion> findAllVersionsByKey(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return List.of();
        }
        return processDefinitionMapper.selectAllVersionsByKey(modelKey).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<ProcessDefinitionVersion> findByKeyAndVersion(String modelKey, Integer version) {
        if (modelKey == null || version == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(
                processDefinitionMapper.selectByKeyAndVersion(modelKey, version)));
    }

    /**
     * PO 转领域模型
     */
    private ProcessDefinitionVersion toDomain(ProcessDefinitionPO po) {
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

    /**
     * 领域模型转 PO
     */
    private ProcessDefinitionPO toPO(ProcessDefinitionVersion v) {
        ProcessDefinitionPO po = new ProcessDefinitionPO();
        po.setId(v.getId());
        po.setDefinitionId(v.getDefinitionId());
        po.setDefinitionKey(v.getDefinitionKey());
        po.setName(v.getName());
        po.setVersion(v.getVersion());
        po.setCategoryId(v.getCategoryId());
        po.setDescription(v.getDescription());
        po.setBpmnResourceName(v.getBpmnResourceName());
        po.setDiagramResourceName(v.getDiagramResourceName());
        po.setFormKey(v.getFormKey());
        po.setFormType(v.getFormType());
        po.setSuspensionState(v.getSuspensionState());
        po.setStartableInTaskList(v.getStartableInTaskList());
        po.setDeploymentTime(v.getDeploymentTime());
        po.setTenantId(v.getTenantId());
        po.setModelId(v.getModelId());
        po.setModelKey(v.getModelKey());
        po.setDeploymentId(v.getDeploymentId());
        po.setBpmnXmlSnapshot(v.getBpmnXmlSnapshot());
        po.setStepSettingsSnapshot(v.getStepSettingsSnapshot());
        po.setStepDefinitionsSnapshot(v.getStepDefinitionsSnapshot());
        po.setFormConfigsSnapshot(v.getFormConfigsSnapshot());
        po.setButtonConfigsSnapshot(v.getButtonConfigsSnapshot());
        po.setParticipantRulesSnapshot(v.getParticipantRulesSnapshot());
        po.setTimingRulesSnapshot(v.getTimingRulesSnapshot());
        po.setGuideConfigSnapshot(v.getGuideConfigSnapshot());
        po.setSnapshotHash(v.getSnapshotHash());
        po.setPublishedTime(v.getPublishedTime());
        po.setPublishedBy(v.getPublishedBy());
        po.setInstanceCount(v.getInstanceCount());
        po.setCreateTime(v.getCreateTime());
        po.setUpdateTime(v.getUpdateTime());
        po.setCreateBy(v.getCreateBy());
        po.setUpdateBy(v.getUpdateBy());
        po.setDelFlag(v.getDelFlag());
        return po;
    }
}
