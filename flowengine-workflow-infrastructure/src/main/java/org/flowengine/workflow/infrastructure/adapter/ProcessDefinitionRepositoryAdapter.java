package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程定义仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将流程定义领域模型与流程模型持久化对象互转，通过 WorkflowModelMapper 操作数据库
 */
@Component
@Primary
@RequiredArgsConstructor
public class ProcessDefinitionRepositoryAdapter implements ProcessDefinitionRepository {

    private final WorkflowModelMapper workflowModelMapper;

    @Override
    public Optional<ProcessDefinition> findByKey(String key) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKey(key);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<ProcessDefinition> findByKeyAndVersion(String key, Integer version) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKeyAndVersion(key, version);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<ProcessDefinition> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        try {
            WorkflowModelPO po = workflowModelMapper.selectById(Long.parseLong(id));
            return Optional.ofNullable(toDomain(po));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public ProcessDefinition save(ProcessDefinition definition) {
        WorkflowModelPO po = toPO(definition);
        workflowModelMapper.insert(po);
        definition.setId(String.valueOf(po.getId()));
        return definition;
    }

    @Override
    public ProcessDefinition update(ProcessDefinition definition) {
        WorkflowModelPO po = toPO(definition);
        workflowModelMapper.updateById(po);
        return definition;
    }

    @Override
    public List<ProcessDefinition> findByCategory(String categoryId) {
        List<WorkflowModelPO> list = workflowModelMapper.selectByCategoryId(categoryId);
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<ProcessDefinition> findLatestByKey(String key) {
        WorkflowModelPO po = workflowModelMapper.selectLatestByModelKey(key);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public boolean existsByKey(String key) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKey(key);
        return po != null;
    }

    /**
     * 持久化对象转领域模型
     */
    private ProcessDefinition toDomain(WorkflowModelPO po) {
        if (po == null) {
            return null;
        }
        return ProcessDefinition.builder()
                .id(po.getId() != null ? String.valueOf(po.getId()) : null)
                .key(po.getModelKey())
                .name(po.getModelName())
                .version(po.getProcVersion())
                .categoryId(po.getCategoryId())
                .description(po.getDescription())
                .deploymentId(po.getProcDeploymentId())
                .formType(po.getFormType())
                .tenantId(po.getTenantId() != null ? String.valueOf(po.getTenantId()) : null)
                .build();
    }

    /**
     * 领域模型转持久化对象
     */
    private WorkflowModelPO toPO(ProcessDefinition definition) {
        WorkflowModelPO po = new WorkflowModelPO();
        if (definition.getId() != null && !definition.getId().isBlank()) {
            try {
                po.setId(Long.parseLong(definition.getId()));
            } catch (NumberFormatException ignored) {
            }
        }
        po.setModelKey(definition.getKey());
        po.setModelName(definition.getName());
        po.setProcVersion(definition.getVersion());
        po.setCategoryId(definition.getCategoryId());
        po.setDescription(definition.getDescription());
        po.setProcDeploymentId(definition.getDeploymentId());
        po.setFormType(definition.getFormType());
        if (definition.getTenantId() != null && !definition.getTenantId().isBlank()) {
            try {
                po.setTenantId(Long.parseLong(definition.getTenantId()));
            } catch (NumberFormatException ignored) {
            }
        }
        return po;
    }
}
