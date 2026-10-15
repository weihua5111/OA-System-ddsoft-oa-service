package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.WorkflowStepDefinition;
import org.flowengine.workflow.domain.repository.WorkflowStepDefinitionRepository;
import org.flowengine.workflow.application.step.dto.StepDefinitionDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Step definition service
 */
@Service
@RequiredArgsConstructor
public class WorkflowStepDefinitionService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowStepDefinitionService.class);

    /**
     * 20261014-A0-2 第 6 批：数据访问由 WorkflowStepDefinitionMapper 收敛到
     * WorkflowStepDefinitionRepository 端口（fe_workflow_step_definition 表）。
     */
    private final WorkflowStepDefinitionRepository stepDefinitionRepository;

    /**
     * 失效策略（P2-1 整改）：单实体写按主键精确失效，避免整命名空间清空把命中率打到 0；
     * 批量写（updateSort / batchSave）影响的键集合未知，保留 allEntries = true。
     */
    private static final String CACHE_NAME = "workflow:step:definition";

    /**
     * Get step list
     */
    public List<StepDefinitionDTO> list(String procId) {
        List<WorkflowStepDefinition> steps = stepDefinitionRepository.findByProcId(procId);
        return steps.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Get step by ID
     */
    @Cacheable(value = CACHE_NAME, key = "'id:' + #stepId")
    public StepDefinitionDTO getById(Long stepId) {
        WorkflowStepDefinition step = stepDefinitionRepository.findById(stepId);
        return convertToDTO(step);
    }

    /**
     * Save step definition
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #dto.id", condition = "#dto.id != null")
    public Long save(StepDefinitionDTO dto) {
        log.info("Save step definition: procId={}, stepKey={}", dto.getProcId(), dto.getStepKey());

        WorkflowStepDefinition step = new WorkflowStepDefinition();
        step.setProcId(dto.getProcId());
        step.setStepKey(dto.getStepKey());
        step.setStepName(dto.getStepName());
        step.setStepType(dto.getStepType() != null ? dto.getStepType() : "NORMAL");
        step.setStepOrder(dto.getStepOrder() != null ? dto.getStepOrder() : 0);
        step.setAssigneeType(dto.getAssigneeType());
        step.setAssigneeValue(dto.getAssigneeValue());
        step.setFormId(dto.getFormId());
        step.setTimeLimit(dto.getTimeLimit());
        step.setTimeLimitAction(dto.getTimeLimitAction());
        step.setAllowBack(dto.getAllowBack() != null ? dto.getAllowBack() : true);
        step.setAllowTransfer(dto.getAllowTransfer() != null ? dto.getAllowTransfer() : true);
        step.setAllowCc(dto.getAllowCc() != null ? dto.getAllowCc() : true);
        step.setCreateTime(LocalDateTime.now());
        step.setUpdateTime(LocalDateTime.now());

        WorkflowStepDefinition saved = stepDefinitionRepository.save(step);
        return saved.getId();
    }

    /**
     * Batch save steps
     */
    @Transactional(rollbackFor = Exception.class)
    // 批量写：受影响的步骤键集合由入参决定且可能跨多个 procId，保留整命名空间失效
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void batchSave(String procId, List<StepDefinitionDTO> steps) {
        log.info("Batch save steps: procId={}, count={}", procId, steps.size());

        for (int i = 0; i < steps.size(); i++) {
            StepDefinitionDTO dto = steps.get(i);
            dto.setProcId(procId);
            dto.setStepOrder(dto.getStepOrder() != null ? dto.getStepOrder() : i);
            save(dto);
        }
    }

    /**
     * Update step definition
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #stepId")
    public void update(Long stepId, StepDefinitionDTO dto) {
        log.info("Update step definition: stepId={}", stepId);
        WorkflowStepDefinition step = stepDefinitionRepository.findById(stepId);
        if (step == null) {
            throw new WorkflowBusinessException("Step definition not found");
        }

        step.setStepName(dto.getStepName());
        step.setStepType(dto.getStepType());
        step.setStepOrder(dto.getStepOrder());
        step.setAssigneeType(dto.getAssigneeType());
        step.setAssigneeValue(dto.getAssigneeValue());
        step.setFormId(dto.getFormId());
        step.setTimeLimit(dto.getTimeLimit());
        step.setTimeLimitAction(dto.getTimeLimitAction());
        step.setAllowBack(dto.getAllowBack());
        step.setAllowTransfer(dto.getAllowTransfer());
        step.setAllowCc(dto.getAllowCc());
        step.setUpdateTime(LocalDateTime.now());

        stepDefinitionRepository.update(step);
    }

    /**
     * Delete step definition
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #stepId")
    public void delete(Long stepId) {
        log.info("Delete step definition: stepId={}", stepId);
        stepDefinitionRepository.deleteById(stepId);
    }

    /**
     * Update step order
     */
    @Transactional(rollbackFor = Exception.class)
    // 批量写：一次改动 N 个步骤的 stepOrder，保留整命名空间失效
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateSort(String procId, List<Long> stepIds) {
        log.info("Update step order: procId={}, stepIds={}", procId, stepIds);
        for (int i = 0; i < stepIds.size(); i++) {
            stepDefinitionRepository.updateStepOrder(stepIds.get(i), i);
        }
    }

    private StepDefinitionDTO convertToDTO(WorkflowStepDefinition po) {
        if (po == null) {
            return null;
        }
        StepDefinitionDTO dto = new StepDefinitionDTO();
        dto.setId(po.getId());
        dto.setProcId(po.getProcId());
        dto.setStepKey(po.getStepKey());
        dto.setStepName(po.getStepName());
        dto.setStepType(po.getStepType());
        dto.setStepOrder(po.getStepOrder());
        dto.setAssigneeType(po.getAssigneeType());
        dto.setAssigneeValue(po.getAssigneeValue());
        dto.setFormId(po.getFormId());
        dto.setTimeLimit(po.getTimeLimit());
        dto.setTimeLimitAction(po.getTimeLimitAction());
        dto.setAllowBack(po.getAllowBack());
        dto.setAllowTransfer(po.getAllowTransfer());
        dto.setAllowCc(po.getAllowCc());
        return dto;
    }

    // ========== Legacy interface compatibility methods==========

    /**
     * Get step settings (compatible with legacy interface /model/stepsetting)
     */
    public Map<String, Object> getStepSetting(String starter, String procid, String instId, String taskId, String stepId) {
        log.info("Get step settings: starter={}, procid={}, instId={}, taskId={}, stepId={}",
                starter, procid, instId, taskId, stepId);
        Map<String, Object> setting = new HashMap<>();
        setting.put("starter", starter);
        setting.put("procid", procid);
        setting.put("instId", instId);
        setting.put("taskId", taskId);
        setting.put("stepId", stepId);
        setting.put("allowBack", true);
        setting.put("allowTransfer", true);
        setting.put("allowCc", true);
        return setting;
    }

    /**
     * Save step settings (compatible with legacy interface /model/savestepsetting)
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveStepSetting(Map<String, Object> data) {
        log.info("Save step settings: data={}", data);
    }

    /**
     * Get OA step list (compatible with legacy interface /model/oasteps)
     */
    public List<StepDefinitionDTO> getOaSteps(String procId) {
        log.info("Get OA step list: procId={}", procId);
        List<WorkflowStepDefinition> steps = stepDefinitionRepository.findByProcId(procId);
        return steps.stream()
                .filter(s -> "OA".equals(s.getStepType()))
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Save OA step (compatible with legacy interface /model/saveoastep)
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveOaStep(Map<String, Object> data) {
        log.info("Save OA step: data={}", data);
        StepDefinitionDTO dto = new StepDefinitionDTO();
        dto.setProcId((String) data.get("procId"));
        dto.setStepKey((String) data.get("stepKey"));
        dto.setStepName((String) data.get("stepName"));
        dto.setStepType("OA");
        return save(dto);
    }

    /**
     * Get OA view step list (compatible with legacy interface /model/oavsteps)
     */
    public List<Map<String, Object>> getOavSteps(String procId) {
        log.info("Get OA view steps: procId={}", procId);
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> step = new HashMap<>();
        step.put("procId", procId);
        step.put("stepId", "");
        step.put("stepName", "");
        result.add(step);
        return result;
    }

    /**
     * Save OA view step (compatible with legacy interface /model/saveoavstep)
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveOavStep(Map<String, Object> data) {
        log.info("Save OA view step: data={}", data);
        return 0L;
    }

    /**
     * Delete OA view step (compatible with legacy interface /model/deloavstep/{id})
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #stepId")
    public void deleteOavStep(String stepId) {
        log.info("Delete OA view step: stepId={}", stepId);
        delete(Long.parseLong(stepId));
    }

    /**
     * Get process step list (compatible with legacy interface /model/getProcStepList)
     */
    public List<Map<String, Object>> getProcStepList(String modelId, String procid, String instId, String taskId) {
        log.info("Get process step list: modelId={}, procid={}, instId={}, taskId={}", modelId, procid, instId, taskId);
        List<WorkflowStepDefinition> steps = stepDefinitionRepository.findByProcId(procid != null ? procid : modelId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (WorkflowStepDefinition step : steps) {
            Map<String, Object> item = new HashMap<>();
            item.put("stepId", step.getId());
            item.put("stepName", step.getStepName());
            item.put("stepKey", step.getStepKey());
            item.put("stepType", step.getStepType());
            item.put("allowBack", step.getAllowBack());
            item.put("allowTransfer", step.getAllowTransfer());
            item.put("allowCc", step.getAllowCc());
            result.add(item);
        }
        return result;
    }

    /**
     * Get step default form (compatible with legacy interface /model/stepDeFaultForm)
     */
    public Map<String, Object> getStepDefaultForm(String modelId, String stepId, String procId, String instId) {
        log.info("Get step default form: modelId={}, stepId={}", modelId, stepId);
        Map<String, Object> result = new HashMap<>();
        result.put("formId", "");
        result.put("stepId", stepId);
        return result;
    }
}
