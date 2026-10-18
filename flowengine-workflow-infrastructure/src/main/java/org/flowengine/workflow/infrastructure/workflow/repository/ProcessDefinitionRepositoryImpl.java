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
    public List<ProcessDefinition> findByCategory(Long categoryId) {
        // 20261017-chenweihua：领域模型的 categoryId 已随 fe_wf_model.category_id 迁移为 Long，
        // 但本类映射的 fe_wf_process_definition.category_id 列仍是 varchar，
        // 因此在 mapper 边界做一次 Long -> String 转换（只序列化不解析，恒不抛异常）。
        List<ProcessDefinitionPO> list = processDefinitionMapper.selectByCategoryId(
                categoryId == null ? null : String.valueOf(categoryId));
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
                .categoryId(parseCategoryId(po.getCategoryId()))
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
        po.setCategoryId(definition.getCategoryId() == null ? null : String.valueOf(definition.getCategoryId()));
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

    /**
     * fe_wf_process_definition.category_id 仍是 varchar，领域模型已改为 Long。
     * 遇到非纯数字的脏值返回 null 而不是抛异常——快照行的分类信息只用于展示，
     * 不值得让整个流程定义查询失败。
     */
    private Long parseCategoryId(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(categoryId.trim());
        } catch (NumberFormatException e) {
            log.warn("fe_wf_process_definition.category_id 不是数字，按未分类处理: {}", categoryId);
            return null;
        }
    }
}
