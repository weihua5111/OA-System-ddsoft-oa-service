package org.flowengine.workflow.infrastructure.workflow.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessInstanceMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstancePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程实例仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProcessInstanceRepositoryImpl implements ProcessInstanceRepository {

    private final ProcessInstanceMapper processInstanceMapper;
    private final ObjectMapper objectMapper;

    @Override
    public ProcessInstance save(ProcessInstance instance) {
        ProcessInstancePO po = convertToPO(instance);
        processInstanceMapper.insert(po);
        return instance;
    }

    @Override
    public ProcessInstance update(ProcessInstance instance) {
        ProcessInstancePO po = convertToPO(instance);
        processInstanceMapper.updateById(po);
        return instance;
    }

    @Override
    public Optional<ProcessInstance> findById(String id) {
        ProcessInstancePO po = processInstanceMapper.selectByInstanceId(id);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public Optional<ProcessInstance> findByBusinessKey(String businessKey) {
        ProcessInstancePO po = processInstanceMapper.selectByBusinessKey(businessKey);
        return Optional.ofNullable(convertToModel(po));
    }

    @Override
    public Optional<ProcessInstance> findByTaskId(String taskId) {
        // 未被调用，如需使用请补全实现
        return Optional.empty();
    }

    @Override
    public List<ProcessInstance> findByStartUserId(String startUserId) {
        List<ProcessInstancePO> list = processInstanceMapper.selectByStartUserId(startUserId);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public List<ProcessInstance> findByProcessDefinitionKey(String processDefinitionKey) {
        List<ProcessInstancePO> list = processInstanceMapper.selectByDefinitionKey(processDefinitionKey);
        return list.stream().map(this::convertToModel).toList();
    }

    @Override
    public Optional<ProcessInstance> findByProcKey(String procKey) {
        // 未被调用，如需使用请补全实现
        return Optional.empty();
    }

    @Override
    public List<ProcessInstance> findByStarterAndProcKey(String starter, String procKey, int limit) {
        // 未被调用，如需使用请补全实现
        return List.of();
    }

    @Override
    public void delete(String id) {
        processInstanceMapper.deleteById(id);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseVariables(String variablesJson) {
        if (variablesJson == null || variablesJson.isEmpty()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(variablesJson, Map.class);
        } catch (JsonProcessingException e) {
            log.error("解析流程变量失败: {}", variablesJson, e);
            return Map.of();
        }
    }

    private ProcessInstance convertToModel(ProcessInstancePO po) {
        if (po == null) return null;
        return ProcessInstance.builder()
                .id(po.getInstanceId())
                .processDefinitionId(po.getDefinitionId())
                .processDefinitionKey(po.getDefinitionKey())
                .businessKey(po.getBusinessKey())
                .name(po.getName())
                .description(po.getDescription())
                .status(po.getStatus())
                .startUserId(po.getStartUserId())
                .startTime(po.getStartTime())
                .endTime(po.getEndTime())
                .endActivityId(po.getEndActivityId())
                .cancelReason(po.getCancelReason())
                .cancelUserId(po.getCancelUserId())
                .variables(parseVariables(po.getVariables()))
                .tenantId(po.getTenantId())
                .build();
    }

    private ProcessInstancePO convertToPO(ProcessInstance instance) {
        ProcessInstancePO po = new ProcessInstancePO();
        po.setInstanceId(instance.getId());
        po.setDefinitionId(instance.getProcessDefinitionId());
        po.setDefinitionKey(instance.getProcessDefinitionKey());
        po.setBusinessKey(instance.getBusinessKey());
        po.setName(instance.getName());
        po.setDescription(instance.getDescription());
        po.setStatus(instance.getStatus());
        po.setStartUserId(instance.getStartUserId());
        po.setStartTime(instance.getStartTime());
        po.setEndTime(instance.getEndTime());
        po.setEndActivityId(instance.getEndActivityId());
        po.setCancelReason(instance.getCancelReason());
        po.setCancelUserId(instance.getCancelUserId());
        po.setTenantId(instance.getTenantId());
        return po;
    }
}
