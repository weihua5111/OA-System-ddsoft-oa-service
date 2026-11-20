package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 工作流表单运行态服务：承接j系统 /workflow/workflow/form 的运行态读写语义。
 */
@Service
@RequiredArgsConstructor
public class WorkflowFormRuntimeApplicationService {

    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final ObjectMapper objectMapper;
    /** 20261121-chenweihua：表单保存后补齐工作名称表达式中的表单字段占位符 */
    private final WorkNameEvaluationService workNameEvaluationService;

    public Map<String, Object> buildRuntimePayload(Long formId, String mode, Boolean readonly, String instId, String stepId, String schemaJson) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", formId);
        payload.put("formId", formId);
        payload.put("mode", mode);
        boolean readonlyValue = readonly != null ? readonly : "view".equalsIgnoreCase(mode);
        payload.put("readonly", readonlyValue);
        payload.put("readOnly", readonlyValue);
        payload.put("schema", schemaJson);
        payload.put("formJson", schemaJson);
        payload.put("instId", instId);
        payload.put("stepId", stepId);

        Map<String, Object> formData = loadFormData(instId, stepId);
        payload.put("data", formData);

        // 旧端运行态常从formData中取附件/意见/子表，这里优先回放运行数据里的同名字段，避免再返回固定空数组。
        payload.put("attachments", toList(formData.get("attachments")));
        payload.put("opinions", toList(formData.get("opinions")));
        payload.put("subTables", toList(formData.get("subTables")));
        return payload;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRuntimeData(Map<String, Object> requestData) {
        String instId = firstNonBlank(asString(requestData.get("instId")), asString(requestData.get("instanceId")));
        String stepId = firstNonBlank(asString(requestData.get("stepId")), asString(requestData.get("taskId")));
        String formId = firstNonBlank(asString(requestData.get("formId")), asString(requestData.get("id")));
        if (formId == null || formId.isBlank()) {
            throw new WorkflowBusinessException("表单ID不能为空");
        }
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        // 与j系统一致：办结/删除实例禁止继续提交表单运行态数据。
        if (Objects.equals(instInfo.getDeleteStatus(), 1) || Objects.equals(instInfo.getStatus(), 3)) {
            throw new WorkflowBusinessException("当前流程状态不允许保存表单数据");
        }

        InstStep targetStep = resolveStep(instId, stepId);
        if (targetStep == null) {
            throw new WorkflowBusinessException("流程步骤不存在");
        }

        Object dataRaw = requestData.get("data");
        Map<String, Object> data = toMap(dataRaw);
        normalizeRuntimeCollections(data);
        try {
            targetStep.setFormData(objectMapper.writeValueAsString(data));
        } catch (Exception e) {
            throw new WorkflowBusinessException("表单数据序列化失败");
        }
        instStepQueryRepository.updateById(targetStep);

        // 20261121-chenweihua：表单数据落库后刷新工作名称（未配置表达式的实例内部直接返回）
        workNameEvaluationService.refreshOnFormDataSaved(instId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("formId", formId);
        payload.put("instId", instId);
        payload.put("stepId", targetStep.getStepId());
        payload.put("data", data);
        payload.put("updateTime", LocalDateTime.now().toString());
        return payload;
    }

    public Map<String, Object> loadSchemaPayload(Long id, String json) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("schema", json);
        payload.put("formJson", json);
        payload.put("readonly", false);
        payload.put("readOnly", false);
        return payload;
    }

    private InstStep resolveStep(String instId, String stepId) {
        if (stepId != null && !stepId.isBlank()) {
            return instStepQueryRepository.findOneByInstIdAndStepIdWithFormData(instId, stepId);
        }
        List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
        if (steps == null || steps.isEmpty()) {
            return null;
        }
        return steps.get(steps.size() - 1);
    }

    private Map<String, Object> loadFormData(String instId, String stepId) {
        if (instId == null || instId.isBlank()) {
            return new LinkedHashMap<>();
        }
        InstStep step = resolveStep(instId, stepId);
        if (step == null || step.getFormData() == null || step.getFormData().isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, Object> data = objectMapper.readValue(step.getFormData(), new TypeReference<Map<String, Object>>() {});
            normalizeRuntimeCollections(data);
            return data;
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    private void normalizeRuntimeCollections(Map<String, Object> data) {
        // 兼容策略：旧端把附件/意见/子表视作固定数组类型，若上游传了对象或null会导致前端遍历异常。
        // 这里统一规整成数组，保证接口语义稳定且与旧端消费口径一致。
        data.put("attachments", toList(data.get("attachments")));
        data.put("opinions", toList(data.get("opinions")));
        data.put("subTables", toList(data.get("subTables")));
    }

    private List<Object> toList(Object value) {
        if (value instanceof List<?>) {
            return new ArrayList<>((List<?>) value);
        }
        if (value instanceof String str && !str.isBlank()) {
            try {
                List<Object> parsed = objectMapper.readValue(str, new TypeReference<List<Object>>() {});
                return new ArrayList<>(parsed);
            } catch (Exception ignored) {
                return new ArrayList<>();
            }
        }
        return new ArrayList<>();
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 兼容旧新参数别名：返回首个非空白值。
     */
    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(Object raw) {
        if (raw == null) {
            return new LinkedHashMap<>();
        }
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return result;
        }
        throw new WorkflowBusinessException("表单数据格式错误");
    }
}
