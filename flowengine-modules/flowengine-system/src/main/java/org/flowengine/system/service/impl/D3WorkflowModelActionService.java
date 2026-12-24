package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.mapper.SysD3WorkflowModelMapper;
import org.flowengine.system.service.D3WorkflowModelActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** D3-01-01 Workflow 模型治理：模型 Schema 校验、步骤/变量注册表发现、旧流程渲染兼容与人工发布门禁。 */
@Service
@RequiredArgsConstructor
public class D3WorkflowModelActionService implements D3WorkflowModelActionPort {

    private static final String PERM_QUERY = "workflow:step:query";
    private static final String PERM_EDIT = "workflow:step:edit";
    private static final Pattern MODEL_KEY = Pattern.compile("[A-Za-z0-9_.-]{1,128}");

    private final SysD3WorkflowModelMapper mapper;
    private final D3ActionSupport support;
    private final ObjectMapper objectMapper;

    @Override
    public List<SysD3WorkflowModel> query(String status, String modelKey) {
        String tenantId = support.requirePermission(PERM_QUERY);
        return mapper.selectList(new LambdaQueryWrapper<SysD3WorkflowModel>()
                .eq(SysD3WorkflowModel::getTenantId, tenantId)
                .eq(status != null && !status.isBlank(), SysD3WorkflowModel::getStatus, status)
                .eq(modelKey != null && !modelKey.isBlank(), SysD3WorkflowModel::getModelKey, modelKey)
                .orderByDesc(SysD3WorkflowModel::getUpdatedAt));
    }

    @Override
    public Map<String, Object> validate(String modelJson) {
        support.requirePermission(PERM_QUERY);
        JsonNode node = parse(modelJson);
        List<String> errors = validateModel(node);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("valid", errors.isEmpty());
        out.put("errors", errors);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(String modelJson, String requestKey, boolean aiOriginated) {
        String tenantId = support.requirePermission(PERM_EDIT);
        SysD3WorkflowModel dup = byRequestKey(tenantId, requestKey);
        if (dup != null) {
            return result(dup, true);
        }
        JsonNode node = parse(modelJson);
        List<String> errors = validateModel(node);
        if (!errors.isEmpty()) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_SCHEMA_INVALID] " + String.join("; ", errors));
        }
        SysD3WorkflowModel row = newRow(tenantId, node, requestKey, aiOriginated);
        mapper.insert(row);
        support.appendEvent("D3WorkflowModelSaved", "D3WorkflowModel", String.valueOf(row.getId()), tenantId,
                Map.of("modelKey", row.getModelKey(), "status", row.getStatus(), "origin", row.getOrigin(),
                        "steps", row.getStepsJson(), "variables", row.getVariablesJson()));
        return result(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publish(Long id, boolean aiOriginated) {
        String tenantId = support.requirePermission(PERM_EDIT);
        if (aiOriginated) {
            throw new ServiceException("[D3_WORKFLOW_AI_PUBLISH_FORBIDDEN] AI 只能生成流程草稿，发布需人工确认");
        }
        SysD3WorkflowModel row = requireRow(tenantId, id);
        if ("AI_DRAFT".equals(row.getOrigin())) {
            throw new ServiceException("[D3_WORKFLOW_AI_PUBLISH_FORBIDDEN] AI 草稿需人工复核后发布");
        }
        if (!"DRAFT".equals(row.getStatus())) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_STATE_INVALID] 仅草稿模型可发布");
        }
        List<String> errors = validateModel(parse(row.getModelJson()));
        if (!errors.isEmpty()) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_SCHEMA_INVALID] " + String.join("; ", errors));
        }
        deprecateActive(tenantId, row.getModelKey());
        row.setStatus("ACTIVE");
        row.setVersion(nextVersion(tenantId, row.getModelKey()));
        row.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(row);
        support.appendEvent("D3WorkflowModelPublished", "D3WorkflowModel", String.valueOf(row.getId()), tenantId,
                Map.of("modelKey", row.getModelKey(), "version", row.getVersion(), "status", "ACTIVE"));
        return result(row, false);
    }

    @Override
    public Map<String, Object> registry() {
        String tenantId = support.requirePermission(PERM_QUERY);
        List<Map<String, Object>> steps = new ArrayList<>();
        List<Map<String, Object>> variables = new ArrayList<>();
        Set<String> seenSteps = new HashSet<>();
        Set<String> seenVars = new HashSet<>();
        for (SysD3WorkflowModel row : queryByStatus(tenantId, "ACTIVE")) {
            collect(row.getModelKey(), row.getStepsJson(), "stepKey", steps, seenSteps);
            collect(row.getModelKey(), row.getVariablesJson(), "variableKey", variables, seenVars);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("steps", steps);
        out.put("variables", variables);
        return out;
    }

    @Override
    public Map<String, Object> render(Long id) {
        String tenantId = support.requirePermission(PERM_QUERY);
        SysD3WorkflowModel row = requireRow(tenantId, id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("modelKey", row.getModelKey());
        out.put("formKey", row.getFormKey());
        out.put("status", row.getStatus());
        out.put("origin", row.getOrigin());
        out.put("legacyParity", true);
        out.put("modelEditorJson", row.getModelEditorJson() == null ? "" : row.getModelEditorJson());
        out.put("modelSvgXml", row.getModelSvgXml() == null ? "" : row.getModelSvgXml());
        out.put("formJson", row.getFormJson() == null ? "" : row.getFormJson());
        return out;
    }

    private void collect(String modelKey, String json, String keyField,
                         List<Map<String, Object>> target, Set<String> seen) {
        if (json == null || json.isBlank()) {
            return;
        }
        for (JsonNode item : readArray(json)) {
            String key = text(item, "key");
            if (key.isEmpty() || !seen.add(modelKey + "." + key)) {
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("modelKey", modelKey);
            entry.put(keyField, key);
            entry.put("type", text(item, "type"));
            target.add(entry);
        }
    }

    private List<String> validateModel(JsonNode node) {
        List<String> errors = new ArrayList<>();
        String modelKey = text(node, "modelKey");
        String modelName = text(node, "modelName");
        if (!MODEL_KEY.matcher(modelKey).matches()) {
            errors.add("modelKey 非法");
        }
        if (modelName.isEmpty()) {
            errors.add("modelName 不能为空");
        }
        JsonNode steps = node == null ? null : node.get("steps");
        if (steps == null || !steps.isArray() || steps.isEmpty()) {
            errors.add("steps 不能为空");
            return errors;
        }
        Set<String> stepKeys = new HashSet<>();
        boolean hasStart = false;
        boolean hasEnd = false;
        for (JsonNode step : steps) {
            String key = text(step, "key");
            String type = text(step, "type");
            if (key.isEmpty() || type.isEmpty()) {
                errors.add("step 缺少 key 或 type");
            }
            if (!stepKeys.add(key)) {
                errors.add("step key 重复: " + key);
            }
            hasStart |= "START".equals(type);
            hasEnd |= "END".equals(type);
        }
        if (!hasStart || !hasEnd) {
            errors.add("steps 必须包含 START 与 END");
        }
        Set<String> variableKeys = validateVariables(node, errors);
        validateConditions(node, stepKeys, variableKeys, errors);
        validateFormBinding(node, errors);
        return errors;
    }

    private Set<String> validateVariables(JsonNode node, List<String> errors) {
        Set<String> keys = new HashSet<>();
        JsonNode variables = node == null ? null : node.get("variables");
        if (variables == null) {
            return keys;
        }
        if (!variables.isArray()) {
            errors.add("variables 必须为数组");
            return keys;
        }
        for (JsonNode variable : variables) {
            String key = text(variable, "key");
            String type = text(variable, "type");
            if (key.isEmpty() || type.isEmpty()) {
                errors.add("variable 缺少 key 或 type");
            }
            if (!keys.add(key)) {
                errors.add("variable key 重复: " + key);
            }
        }
        return keys;
    }

    private void validateConditions(JsonNode node, Set<String> stepKeys, Set<String> variableKeys, List<String> errors) {
        JsonNode conditions = node == null ? null : node.get("conditions");
        if (conditions == null) {
            return;
        }
        if (!conditions.isArray()) {
            errors.add("conditions 必须为数组");
            return;
        }
        for (JsonNode cond : conditions) {
            String stepKey = text(cond, "stepKey");
            String variableKey = text(cond, "variableKey");
            if (!stepKeys.contains(stepKey)) {
                errors.add("condition 引用未知步骤: " + stepKey);
            }
            if (!variableKey.isEmpty() && !variableKeys.contains(variableKey)) {
                errors.add("condition 引用未知变量: " + variableKey);
            }
        }
    }

    private void validateFormBinding(JsonNode node, List<String> errors) {
        if (text(node, "formKey").isEmpty() && (node == null || !node.hasNonNull("formJson"))) {
            errors.add("必须绑定 formKey 或 formJson");
        }
    }

    private SysD3WorkflowModel newRow(String tenantId, JsonNode node, String requestKey, boolean aiOriginated) {
        SysD3WorkflowModel row = new SysD3WorkflowModel();
        row.setTenantId(tenantId);
        row.setModelKey(text(node, "modelKey"));
        row.setModelName(text(node, "modelName"));
        row.setVersion(1);
        row.setStatus("DRAFT");
        row.setOrigin(aiOriginated ? "AI_DRAFT" : "HUMAN");
        row.setFormKey(text(node, "formKey"));
        row.setModelJson(writeJson(node));
        row.setStepsJson(writeJson(node.get("steps")));
        row.setVariablesJson(node.has("variables") ? writeJson(node.get("variables")) : "[]");
        row.setModelEditorJson(text(node, "modelEditorJson"));
        row.setModelSvgXml(text(node, "modelSvgXml"));
        row.setFormJson(node.has("formJson") ? writeJson(node.get("formJson")) : null);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(LocalDateTime.now());
        row.setUpdatedAt(row.getCreatedAt());
        return row;
    }

    private void deprecateActive(String tenantId, String modelKey) {
        for (SysD3WorkflowModel active : queryByStatus(tenantId, "ACTIVE")) {
            if (modelKey.equals(active.getModelKey())) {
                active.setStatus("DEPRECATED");
                active.setUpdatedAt(LocalDateTime.now());
                mapper.updateById(active);
            }
        }
    }

    private int nextVersion(String tenantId, String modelKey) {
        int max = 0;
        for (SysD3WorkflowModel row : queryByModelKey(tenantId, modelKey)) {
            if (row.getVersion() != null && row.getVersion() > max) {
                max = row.getVersion();
            }
        }
        return max + 1;
    }

    private List<SysD3WorkflowModel> queryByStatus(String tenantId, String status) {
        return mapper.selectList(new LambdaQueryWrapper<SysD3WorkflowModel>()
                .eq(SysD3WorkflowModel::getTenantId, tenantId)
                .eq(SysD3WorkflowModel::getStatus, status));
    }

    private List<SysD3WorkflowModel> queryByModelKey(String tenantId, String modelKey) {
        return mapper.selectList(new LambdaQueryWrapper<SysD3WorkflowModel>()
                .eq(SysD3WorkflowModel::getTenantId, tenantId)
                .eq(SysD3WorkflowModel::getModelKey, modelKey));
    }

    private SysD3WorkflowModel byRequestKey(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return mapper.selectOne(new LambdaQueryWrapper<SysD3WorkflowModel>()
                .eq(SysD3WorkflowModel::getTenantId, tenantId)
                .eq(SysD3WorkflowModel::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    private SysD3WorkflowModel requireRow(String tenantId, Long id) {
        if (id == null) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_ID_REQUIRED] 模型 ID 不能为空");
        }
        SysD3WorkflowModel row = mapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_NOT_FOUND] 流程模型不存在或跨租户");
        }
        return row;
    }

    private JsonNode parse(String modelJson) {
        try {
            JsonNode node = objectMapper.readTree(modelJson == null ? "{}" : modelJson);
            return node == null || !node.isObject() ? objectMapper.createObjectNode() : node;
        } catch (Exception e) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_JSON_INVALID] 模型 JSON 解析失败");
        }
    }

    private List<JsonNode> readArray(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            List<JsonNode> items = new ArrayList<>();
            if (node != null && node.isArray()) {
                node.forEach(items::add);
            }
            return items;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String writeJson(JsonNode node) {
        try {
            return objectMapper.writeValueAsString(node == null ? objectMapper.createArrayNode() : node);
        } catch (Exception e) {
            throw new ServiceException("[D3_WORKFLOW_MODEL_SERIALIZE_FAILED] 模型片段序列化失败");
        }
    }

    private String text(JsonNode node, String field) {
        if (node == null) {
            return "";
        }
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText().trim();
    }

    private Map<String, Object> result(SysD3WorkflowModel row, boolean idempotent) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("id", row.getId());
        out.put("modelKey", row.getModelKey());
        out.put("status", row.getStatus());
        out.put("origin", row.getOrigin());
        out.put("aiLabel", "AI_DRAFT".equals(row.getOrigin()) ? "AI 草稿待人工校验发布" : "");
        out.put("version", row.getVersion());
        out.put("idempotent", idempotent);
        return out;
    }
}
