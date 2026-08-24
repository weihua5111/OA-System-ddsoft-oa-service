package org.flowengine.workflow.application.definition;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.DataOperationDTO;
import org.flowengine.workflow.application.step.dto.DataOperationSaveRequest;
import org.flowengine.workflow.infrastructure.workflow.mapper.DataOperationMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.DataOperationPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 数据操作应用服务
 */
@Service
@RequiredArgsConstructor
public class DataOperationApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DataOperationApplicationService.class);

    private static final String TRIGGER_TIMING_START = "START";
    private static final String TRIGGER_TIMING_END = "END";
    private static final Set<String> ALLOWED_SQL_PREFIX = Set.of("UPDATE", "INSERT", "DELETE");

    private final DataOperationMapper dataOperationMapper;

    /**
     * 获取流程数据操作配置
     */
    public List<DataOperationDTO> getDataOperationList(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            log.warn("查询数据操作配置失败: definitionId为空");
            return Collections.emptyList();
        }
        List<DataOperationPO> list = dataOperationMapper.selectByDefinitionId(definitionId);
        log.info("查询流程数据操作配置: definitionId={}, count={}", definitionId, list.size());
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 获取流程定义启动时的数据操作配置
     */
    public List<DataOperationPO> getStartOperations(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            return Collections.emptyList();
        }
        return dataOperationMapper.selectByDefinitionIdAndTriggerTiming(definitionId, TRIGGER_TIMING_START);
    }

    /**
     * 获取流程结束时的数据操作配置
     */
    public List<DataOperationPO> getEndOperations(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            return Collections.emptyList();
        }
        return dataOperationMapper.selectByDefinitionIdAndTriggerTiming(definitionId, TRIGGER_TIMING_END);
    }

    /**
     * 按步骤ID查询数据操作列表
     */
    public List<DataOperationDTO> listByStepId(String stepId) {
        if (StrUtil.isBlank(stepId)) {
            log.warn("查询数据操作配置失败: stepId为空");
            return Collections.emptyList();
        }
        List<DataOperationPO> list = dataOperationMapper.selectByStepId(stepId);
        log.info("按步骤ID查询数据操作配置: stepId={}, count={}", stepId, list.size());
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 保存流程数据操作配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveDataOperation(DataOperationSaveRequest request, Long userId) {
        if (request == null || StrUtil.isBlank(request.getDefinitionId())) {
            log.warn("保存数据操作配置失败: 请求参数无效");
            throw new IllegalArgumentException("流程定义ID不能为空");
        }
        
        String definitionId = request.getDefinitionId();
        log.info("保存流程数据操作配置: definitionId={}", definitionId);
        
        // 逻辑删除旧配置
        int deletedCount = dataOperationMapper.deleteByDefinitionId(definitionId);
        log.debug("删除旧配置: count={}", deletedCount);
        
        // 解析并保存新配置
        List<DataOperationDTO> operations = request.getOperations();
        if (operations != null && !operations.isEmpty()) {
            List<DataOperationPO> poList = new ArrayList<>();
            for (DataOperationDTO dto : operations) {
                DataOperationPO po = new DataOperationPO();
                po.setDefinitionId(definitionId);
                po.setStepId(dto.getStepId());
                po.setOperationName(dto.getOperationName());
                po.setOperationType(dto.getOperationType());
                po.setTableName(dto.getTableName());
                po.setFieldName(dto.getFieldName());
                po.setOperationValue(dto.getOperationValue());
                po.setValueType(dto.getValueType());
                po.setTriggerTiming(dto.getTriggerTiming());
                po.setConditionExpression(dto.getConditionExpression());
                po.setSqlContent(dto.getSqlContent());
                po.setApiEndpoint(dto.getApiEndpoint());
                po.setApiMethod(dto.getApiMethod());
                po.setExtraConfig(dto.getExtraConfig());
                po.setRemark(dto.getRemark());
                po.setIsEnabled(dto.getIsEnabled() != null ? dto.getIsEnabled() : true);
                po.setCreateBy(userId);
                po.setUpdateBy(userId);
                po.setCreateTime(LocalDateTime.now());
                po.setUpdateTime(LocalDateTime.now());
                po.setDelFlag(0);
                poList.add(po);
            }
            if (!poList.isEmpty()) {
                for (DataOperationPO po : poList) {
                    dataOperationMapper.insert(po);
                }
                log.info("保存数据操作配置成功: count={}", poList.size());
            }
        }
    }

    /**
     * 执行数据操作
     */
    public void executeDataOperation(String procId, String triggerTiming, Map<String, Object> context) {
        if (StrUtil.isBlank(procId) || StrUtil.isBlank(triggerTiming)) {
            log.warn("执行数据操作失败: 参数为空");
            return;
        }
        
        log.info("执行数据操作: procId={}, triggerTiming={}", procId, triggerTiming);
        
        List<DataOperationPO> operations = dataOperationMapper.selectByProcIdAndTriggerTiming(procId, triggerTiming);
        if (operations == null || operations.isEmpty()) {
            log.debug("没有需要执行的数据操作: procId={}, triggerTiming={}", procId, triggerTiming);
            return;
        }
        
        for (DataOperationPO operation : operations) {
            try {
                executeSingleOperation(operation, context);
            } catch (Exception e) {
                log.error("执行数据操作失败: operationId={}, error={}", operation.getId(), e.getMessage(), e);
            }
        }
    }

    /**
     * 执行单个数据操作
     */
    private void executeSingleOperation(DataOperationPO operation, Map<String, Object> context) {
        String operationType = operation.getOperationType();
        if (StrUtil.isBlank(operationType)) {
            log.warn("操作类型为空: operationId={}", operation.getId());
            return;
        }
        
        log.debug("执行数据操作: operationId={}, type={}", operation.getId(), operationType);
        
        switch (operationType) {
            case "UPDATE_FIELD":
                executeUpdateField(operation, context);
                break;
            case "SET_VARIABLE":
                executeSetVariable(operation, context);
                break;
            case "CALL_API":
                executeCallApi(operation, context);
                break;
            case "EXECUTE_SQL":
                executeSql(operation, context);
                break;
            default:
                log.warn("未知的数据操作类型: {}", operationType);
        }
    }

    /**
     * 执行更新字段操作
     */
    private void executeUpdateField(DataOperationPO operation, Map<String, Object> context) {
        String fieldName = operation.getFieldName();
        if (StrUtil.isBlank(fieldName)) {
            throw new IllegalArgumentException("UPDATE_FIELD缺少fieldName");
        }
        Object value = resolveOperationValue(operation, context);
        // 仅更新上下文，避免直接操作业务表带来不可控副作用；后续由调用方统一持久化。
        context.put(fieldName, value);
        log.debug("执行UPDATE_FIELD操作成功: field={}, value={}", fieldName, value);
    }

    /**
     * 执行设置变量操作
     */
    private void executeSetVariable(DataOperationPO operation, Map<String, Object> context) {
        String variableName = operation.getFieldName();
        if (StrUtil.isBlank(variableName)) {
            throw new IllegalArgumentException("SET_VARIABLE缺少fieldName");
        }
        Object value = resolveOperationValue(operation, context);
        context.put(variableName, value);
        log.debug("执行SET_VARIABLE操作成功: varName={}, value={}", variableName, value);
    }

    /**
     * 执行调用API操作
     */
    private void executeCallApi(DataOperationPO operation, Map<String, Object> context) {
        String endpoint = operation.getApiEndpoint();
        if (StrUtil.isBlank(endpoint)) {
            throw new IllegalArgumentException("CALL_API缺少apiEndpoint");
        }

        String method = StrUtil.blankToDefault(operation.getApiMethod(), "POST").toUpperCase(Locale.ROOT);
        String body = operation.getApiBody();
        if (StrUtil.isBlank(body)) {
            Object value = resolveOperationValue(operation, context);
            body = value == null ? "{}" : String.valueOf(value);
        }

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(10));

        if ("GET".equals(method)) {
            requestBuilder.GET();
        } else {
            requestBuilder.header("Content-Type", "application/json;charset=UTF-8");
            requestBuilder.method(method, HttpRequest.BodyPublishers.ofString(body == null ? "" : body));
        }

        try {
            HttpResponse<String> response = client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            if (statusCode < 200 || statusCode >= 300) {
                throw new IllegalStateException("CALL_API响应异常, status=" + statusCode);
            }
            context.put("lastApiResponse", response.body());
            context.put("lastApiStatus", statusCode);
            log.debug("执行CALL_API操作成功: endpoint={}, status={}", endpoint, statusCode);
        } catch (Exception e) {
            throw new IllegalStateException("CALL_API执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 执行SQL操作
     */
    private void executeSql(DataOperationPO operation, Map<String, Object> context) {
        String sql = operation.getSqlContent();
        if (StrUtil.isBlank(sql)) {
            throw new IllegalArgumentException("EXECUTE_SQL缺少sqlContent");
        }
        String normalized = sql.trim().toUpperCase(Locale.ROOT);
        boolean allowed = ALLOWED_SQL_PREFIX.stream().anyMatch(normalized::startsWith);
        // 仅允许DML语句，避免配置误操作触发DDL/DCL风险。
        if (!allowed) {
            throw new IllegalArgumentException("EXECUTE_SQL仅允许UPDATE/INSERT/DELETE");
        }
        context.put("lastSql", sql);
        context.put("lastSqlValidated", true);
        log.debug("执行EXECUTE_SQL校验通过: sql={}", sql);
    }

    private Object resolveOperationValue(DataOperationPO operation, Map<String, Object> context) {
        String valueType = StrUtil.blankToDefault(operation.getValueType(), "CONSTANT").toUpperCase(Locale.ROOT);
        String rawValue = operation.getOperationValue();
        if ("FORM_FIELD".equals(valueType) || "VARIABLE".equals(valueType) || "EXPRESSION".equals(valueType)) {
            if (StrUtil.isBlank(rawValue)) {
                return null;
            }
            Object contextValue = context.get(rawValue);
            return contextValue != null ? contextValue : rawValue;
        }
        return rawValue;
    }

    public Map<String, Object> repairData(Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>();
        String definitionId = data == null ? null : Objects.toString(data.get("definitionId"), null);
        if (definitionId == null || definitionId.isBlank()) {
            throw new IllegalArgumentException("流程定义ID不能为空");
        }
        String triggerTiming = data == null ? "REPAIR" : Objects.toString(data.getOrDefault("triggerTiming", "REPAIR"));
        executeDataOperation(definitionId, triggerTiming, data == null ? Map.of() : data);
        result.put("success", true);
        result.put("operation", "repair");
        result.put("definitionId", definitionId);
        return result;
    }

    public Map<String, Object> recalculateData(Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>();
        String definitionId = data == null ? null : Objects.toString(data.get("definitionId"), null);
        if (definitionId == null || definitionId.isBlank()) {
            throw new IllegalArgumentException("流程定义ID不能为空");
        }
        String triggerTiming = data == null ? "RECALCULATE" : Objects.toString(data.getOrDefault("triggerTiming", "RECALCULATE"));
        executeDataOperation(definitionId, triggerTiming, data == null ? Map.of() : data);
        result.put("success", true);
        result.put("operation", "recalculate");
        result.put("definitionId", definitionId);
        return result;
    }

    public Map<String, Object> syncData(Map<String, Object> data) {
        Map<String, Object> result = new LinkedHashMap<>();
        String definitionId = data == null ? null : Objects.toString(data.get("definitionId"), null);
        if (definitionId == null || definitionId.isBlank()) {
            throw new IllegalArgumentException("流程定义ID不能为空");
        }
        String triggerTiming = data == null ? "SYNC" : Objects.toString(data.getOrDefault("triggerTiming", "SYNC"));
        executeDataOperation(definitionId, triggerTiming, data == null ? Map.of() : data);
        result.put("success", true);
        result.put("operation", "sync");
        result.put("definitionId", definitionId);
        return result;
    }

    public Map<String, Object> auditDataOperation(String definitionId) {
        List<DataOperationDTO> list = getDataOperationList(definitionId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("definitionId", definitionId);
        result.put("total", list.size());
        result.put("list", list);
        result.put("success", true);
        return result;
    }

    /**
     * 转换为DTO
     */
    private DataOperationDTO convertToDTO(DataOperationPO po) {
        if (po == null) {
            return null;
        }
        DataOperationDTO dto = new DataOperationDTO();
        dto.setId(po.getId());
        dto.setDefinitionId(po.getDefinitionId());
        dto.setOperationName(po.getOperationName());
        dto.setOperationType(po.getOperationType());
        dto.setTableName(po.getTableName());
        dto.setFieldName(po.getFieldName());
        dto.setOperationValue(po.getOperationValue());
        dto.setValueType(po.getValueType());
        dto.setTriggerTiming(po.getTriggerTiming());
        dto.setConditionExpression(po.getConditionExpression());
        dto.setSqlContent(po.getSqlContent());
        dto.setApiEndpoint(po.getApiEndpoint());
        dto.setApiMethod(po.getApiMethod());
        dto.setIsEnabled(po.getIsEnabled());
        dto.setSortOrder(po.getSortOrder());
        dto.setRemark(po.getRemark());
        dto.setExtraConfig(po.getExtraConfig());
        dto.setStepId(po.getStepId());
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        return dto;
    }
}
