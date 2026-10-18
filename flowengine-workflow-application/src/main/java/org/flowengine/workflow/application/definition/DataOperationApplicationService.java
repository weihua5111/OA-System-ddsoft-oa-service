package org.flowengine.workflow.application.definition;

import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.SsrfGuard;
import org.flowengine.workflow.application.step.dto.DataOperationDTO;
import org.flowengine.workflow.application.step.dto.DataOperationSaveRequest;
import org.flowengine.workflow.domain.model.definition.DataOperation;
import org.flowengine.workflow.domain.repository.DataOperationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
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

    /** CALL_API 响应体进入流程上下文的字节上限 */
    private static final int MAX_API_RESPONSE_BYTES = 1024 * 1024;

    private final DataOperationRepository dataOperationRepository;

    /**
     * 获取流程数据操作配置
     */
    public List<DataOperationDTO> getDataOperationList(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            log.warn("查询数据操作配置失败: definitionId为空");
            return Collections.emptyList();
        }
        List<DataOperation> list = dataOperationRepository.findByDefinitionId(definitionId);
        log.info("查询流程数据操作配置: definitionId={}, count={}", definitionId, list.size());
        return list.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 获取流程定义启动时的数据操作配置
     */
    public List<DataOperation> getStartOperations(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            return Collections.emptyList();
        }
        return dataOperationRepository.findByDefinitionIdAndTriggerTiming(definitionId, TRIGGER_TIMING_START);
    }

    /**
     * 获取流程结束时的数据操作配置
     */
    public List<DataOperation> getEndOperations(String definitionId) {
        if (StrUtil.isBlank(definitionId)) {
            return Collections.emptyList();
        }
        return dataOperationRepository.findByDefinitionIdAndTriggerTiming(definitionId, TRIGGER_TIMING_END);
    }

    /**
     * 按步骤ID查询数据操作列表
     */
    public List<DataOperationDTO> listByStepId(String stepId) {
        if (StrUtil.isBlank(stepId)) {
            log.warn("查询数据操作配置失败: stepId为空");
            return Collections.emptyList();
        }
        List<DataOperation> list = dataOperationRepository.findByStepId(stepId);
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
        int deletedCount = dataOperationRepository.deleteByDefinitionId(definitionId);
        log.debug("删除旧配置: count={}", deletedCount);
        
        // 解析并保存新配置
        List<DataOperationDTO> operations = request.getOperations();
        if (operations != null && !operations.isEmpty()) {
            List<DataOperation> list = new ArrayList<>();
            for (DataOperationDTO dto : operations) {
                DataOperation dataOperation = new DataOperation();
                dataOperation.setDefinitionId(definitionId);
                dataOperation.setStepId(dto.getStepId());
                dataOperation.setOperationName(dto.getOperationName());
                dataOperation.setOperationType(dto.getOperationType());
                dataOperation.setTableName(dto.getTableName());
                dataOperation.setFieldName(dto.getFieldName());
                dataOperation.setOperationValue(dto.getOperationValue());
                dataOperation.setValueType(dto.getValueType());
                dataOperation.setTriggerTiming(dto.getTriggerTiming());
                dataOperation.setConditionExpression(dto.getConditionExpression());
                dataOperation.setSqlContent(dto.getSqlContent());
                dataOperation.setApiEndpoint(dto.getApiEndpoint());
                dataOperation.setApiMethod(dto.getApiMethod());
                dataOperation.setExtraConfig(dto.getExtraConfig());
                dataOperation.setRemark(dto.getRemark());
                dataOperation.setIsEnabled(dto.getIsEnabled() != null ? dto.getIsEnabled() : true);
                dataOperation.setCreateBy(userId);
                dataOperation.setUpdateBy(userId);
                // 20261013-A0-2 时间戳仍在应用层逐次取（两处独立 now()），与整改前逐字一致；不下沉到适配器
                dataOperation.setCreateTime(LocalDateTime.now());
                dataOperation.setUpdateTime(LocalDateTime.now());
                dataOperation.setDelFlag(0);
                list.add(dataOperation);
            }
            if (!list.isEmpty()) {
                for (DataOperation dataOperation : list) {
                    dataOperationRepository.save(dataOperation);
                }
                log.info("保存数据操作配置成功: count={}", list.size());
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
        
        List<DataOperation> operations = dataOperationRepository.findByProcIdAndTriggerTiming(procId, triggerTiming);
        if (operations == null || operations.isEmpty()) {
            log.debug("没有需要执行的数据操作: procId={}, triggerTiming={}", procId, triggerTiming);
            return;
        }

        for (DataOperation operation : operations) {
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
    private void executeSingleOperation(DataOperation operation, Map<String, Object> context) {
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
    private void executeUpdateField(DataOperation operation, Map<String, Object> context) {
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
    private void executeSetVariable(DataOperation operation, Map<String, Object> context) {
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
    private void executeCallApi(DataOperation operation, Map<String, Object> context) {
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

        // 20261018-chenweihua：apiEndpoint 由流程设计者配置、服务端代为发起请求，
        // 不校验就等于允许把请求打到内网服务与云元数据地址。与数据源查询共用同一个守卫。
        SsrfGuard.assertUrlAllowed(endpoint);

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
            HttpResponse<InputStream> response = client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
            int statusCode = response.statusCode();
            if (statusCode < 200 || statusCode >= 300) {
                throw new IllegalStateException("CALL_API响应异常, status=" + statusCode);
            }
            // 20261018-chenweihua：lastApiResponse 会进流程上下文，响应体不设上限等于允许
            // 上游往上下文里塞任意大小数据，有界读取避免把堆打满
            context.put("lastApiResponse", HttpBodyUtils.readLimited(response.body(), MAX_API_RESPONSE_BYTES, StandardCharsets.UTF_8));
            context.put("lastApiStatus", statusCode);
            log.debug("执行CALL_API操作成功: endpoint={}, status={}", endpoint, statusCode);
        } catch (Exception e) {
            throw new IllegalStateException("CALL_API执行失败: " + e.getMessage(), e);
        }
    }

    /**
     * 执行SQL操作
     */
    private void executeSql(DataOperation operation, Map<String, Object> context) {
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

    private Object resolveOperationValue(DataOperation operation, Map<String, Object> context) {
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
    private DataOperationDTO convertToDTO(DataOperation dataOperation) {
        if (dataOperation == null) {
            return null;
        }
        DataOperationDTO dto = new DataOperationDTO();
        dto.setId(dataOperation.getId());
        dto.setDefinitionId(dataOperation.getDefinitionId());
        dto.setOperationName(dataOperation.getOperationName());
        dto.setOperationType(dataOperation.getOperationType());
        dto.setTableName(dataOperation.getTableName());
        dto.setFieldName(dataOperation.getFieldName());
        dto.setOperationValue(dataOperation.getOperationValue());
        dto.setValueType(dataOperation.getValueType());
        dto.setTriggerTiming(dataOperation.getTriggerTiming());
        dto.setConditionExpression(dataOperation.getConditionExpression());
        dto.setSqlContent(dataOperation.getSqlContent());
        dto.setApiEndpoint(dataOperation.getApiEndpoint());
        dto.setApiMethod(dataOperation.getApiMethod());
        dto.setIsEnabled(dataOperation.getIsEnabled());
        dto.setSortOrder(dataOperation.getSortOrder());
        dto.setRemark(dataOperation.getRemark());
        dto.setExtraConfig(dataOperation.getExtraConfig());
        dto.setStepId(dataOperation.getStepId());
        if (dataOperation.getCreateTime() != null) {
            dto.setCreateTime(dataOperation.getCreateTime().toString());
        }
        if (dataOperation.getUpdateTime() != null) {
            dto.setUpdateTime(dataOperation.getUpdateTime().toString());
        }
        return dto;
    }
}
