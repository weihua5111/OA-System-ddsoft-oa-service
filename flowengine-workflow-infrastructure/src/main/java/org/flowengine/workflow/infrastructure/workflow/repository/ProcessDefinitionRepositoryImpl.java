package org.flowengine.workflow.infrastructure.workflow.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 流程定义仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProcessDefinitionRepositoryImpl implements ProcessDefinitionRepository {

    private final ProcessDefinitionMapper processDefinitionMapper;

    @Override
    public Optional<ProcessDefinition> findByKey(String key) {
        ProcessDefinitionPO po = processDefinitionMapper.selectLatestByKey(key);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public Optional<ProcessDefinition> findByKeyAndVersion(String key, Integer version) {
        ProcessDefinitionPO po = processDefinitionMapper.selectByKeyAndVersion(key, version);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public Optional<ProcessDefinition> findById(String id) {
        ProcessDefinitionPO po = processDefinitionMapper.selectById(id);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public ProcessDefinition save(ProcessDefinition definition) {
        ProcessDefinitionPO po = convertToPO(definition);
        processDefinitionMapper.insert(po);
        return definition;
    }

    @Override
    public ProcessDefinition update(ProcessDefinition definition) {
        ProcessDefinitionPO po = convertToPO(definition);
        processDefinitionMapper.updateById(po);
        return definition;
    }

    @Override
    public List<ProcessDefinition> findByCategory(String categoryId) {
        List<ProcessDefinitionPO> list = processDefinitionMapper.selectByCategoryId(categoryId);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public Optional<ProcessDefinition> findLatestByKey(String key) {
        ProcessDefinitionPO po = processDefinitionMapper.selectLatestByKey(key);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public boolean existsByKey(String key) {
        ProcessDefinitionPO po = processDefinitionMapper.selectLatestByKey(key);
        return po != null;
    }

    private ProcessDefinition convertToModel(ProcessDefinitionPO po) {
        if (po == null) return null;
        return ProcessDefinition.builder()
                .id(po.getDefinitionId())
                .key(po.getDefinitionKey())
                .name(po.getName())
                .version(po.getVersion())
                .categoryId(po.getCategoryId())
                .description(po.getDescription())
                .deploymentId(po.getDeploymentId())
                .bpmnResourceName(po.getBpmnResourceName())
                .diagramResourceName(po.getDiagramResourceName())
                .formKey(po.getFormKey())
                .formType(po.getFormType())
                .isSuspended(po.getSuspensionState() != null && po.getSuspensionState() == 2)
                .isStartableInTaskList(po.getStartableInTaskList() != null && po.getStartableInTaskList() == 1)
                .deploymentTime(po.getDeploymentTime())
                .tenantId(po.getTenantId())
                .build();
    }

    private ProcessDefinitionPO convertToPO(ProcessDefinition definition) {
        ProcessDefinitionPO po = new ProcessDefinitionPO();
        po.setDefinitionId(definition.getId());
        po.setDefinitionKey(definition.getKey());
        po.setName(definition.getName());
        po.setVersion(definition.getVersion());
        po.setCategoryId(definition.getCategoryId());
        po.setDescription(definition.getDescription());
        po.setDeploymentId(definition.getDeploymentId());
        po.setBpmnResourceName(definition.getBpmnResourceName());
        po.setDiagramResourceName(definition.getDiagramResourceName());
        po.setFormKey(definition.getFormKey());
        po.setFormType(definition.getFormType());
        po.setSuspensionState(definition.isSuspended() ? 2 : 1);
        po.setStartableInTaskList(definition.isStartableInTaskList() ? 1 : 0);
        po.setTenantId(definition.getTenantId());
        return po;
    }
}
