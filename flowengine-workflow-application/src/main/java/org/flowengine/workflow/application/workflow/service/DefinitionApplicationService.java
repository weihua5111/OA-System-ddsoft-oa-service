package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 流程定义应用服务
 */
@Service
@RequiredArgsConstructor
public class DefinitionApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DefinitionApplicationService.class);

    private final ProcessDefinitionRepository processDefinitionRepository;

    /**
     * 获取流程定义
     */
    public ProcessDefinition getDefinition(String definitionKey) {
        return processDefinitionRepository.findByKey(definitionKey)
                .orElseThrow(() -> new WorkflowBusinessException("流程定义不存在: " + definitionKey));
    }

    /**
     * 获取流程定义列表
     */
    public List<ProcessDefinition> getDefinitions(String categoryId) {
        if (categoryId != null && !categoryId.isEmpty()) {
            return processDefinitionRepository.findByCategory(categoryId);
        }
        return processDefinitionRepository.findByCategory(null);
    }

    /**
     * 获取流程定义最新版本
     */
    public ProcessDefinition getLatestDefinition(String definitionKey) {
        return processDefinitionRepository.findLatestByKey(definitionKey)
                .orElseThrow(() -> new WorkflowBusinessException("流程定义不存在: " + definitionKey));
    }

    /**
     * 获取流程步骤定义
     */
    public List<StepDefinition> getStepDefinitions(String definitionKey) {
        return List.of();
    }

    /**
     * 挂起流程定义
     */
    public void suspendDefinition(String definitionKey) {
        log.info("挂起流程定义: {}", definitionKey);
        ProcessDefinition definition = getLatestDefinition(definitionKey);
        definition.setSuspended(true);
        processDefinitionRepository.update(definition);
    }

    /**
     * 激活流程定义
     */
    public void activateDefinition(String definitionKey) {
        log.info("激活流程定义: {}", definitionKey);
        ProcessDefinition definition = getLatestDefinition(definitionKey);
        definition.setSuspended(false);
        processDefinitionRepository.update(definition);
    }
}
