package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 流程定义应用服务
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 */
@Service
@RequiredArgsConstructor
public class DefinitionApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DefinitionApplicationService.class);

    private final ProcessDefinitionRepository processDefinitionRepository;
    private final StepSettingRepository stepSettingRepository;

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
        Long catId = parseCategoryId(categoryId);
        return processDefinitionRepository.findByCategory(catId);
    }

    /**
     * 兼容入口传来的字符串分类ID（可能来自 URL query 或历史 JSON）。
     * 非纯数字视为"未按分类过滤"，返回 null，而不是抛异常——
     * 分类过滤是可选条件，为它让整个列表接口 400 不划算。
     */
    private Long parseCategoryId(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(categoryId.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 获取流程定义最新版本
     */
    public ProcessDefinition getLatestDefinition(String definitionKey) {
        return processDefinitionRepository.findLatestByKey(definitionKey)
                .orElseThrow(() -> new WorkflowBusinessException("流程定义不存在: " + definitionKey));
    }

    /**
     * 获取流程步骤定义（从 StepSetting 映射）
     */
    public List<StepDefinition> getStepDefinitions(String definitionKey) {
        ProcessDefinition definition = getLatestDefinition(definitionKey);
        String modelId = definition.getId() != null ? definition.getId() : definitionKey;
        List<StepSetting> settings = stepSettingRepository.listActive(modelId);
        if (settings == null || settings.isEmpty()) {
            return List.of();
        }
        List<StepDefinition> result = new ArrayList<>(settings.size());
        for (StepSetting setting : settings) {
            result.add(StepDefinition.builder()
                    .id(setting.getId())
                    .stepId(setting.getStepId())
                    .definitionId(modelId)
                    .stepKey(setting.getStepId())
                    .stepName(setting.getStepId())
                    .formKey(setting.getDefaultForm())
                    .build());
        }
        return result;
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
