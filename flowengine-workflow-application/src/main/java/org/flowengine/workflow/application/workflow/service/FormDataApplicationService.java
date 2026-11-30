package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.FlowLedgerColumn;
import org.flowengine.workflow.domain.repository.FlowLedgerColumnRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessInstanceDraftMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstanceDraftPO;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 表单数据应用服务
 * 对应oa-jees…系统 ProcessStepUtil.zhuanhaunata() 及表单数据处理逻辑
 *
 * 功能覆盖:
 * - 表单字段值获取
 * - 表单字段类型转换
 * - 表单列定义获取
 * - 表单数据验证
 */
@Service
@RequiredArgsConstructor
public class FormDataApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDataApplicationService.class);

    // ==================== 常量定义 ====================

    /**
     * 字段类型映射
     */
    public static final String FIELD_TYPE_TEXT = "text";
    public static final String FIELD_TYPE_NUMBER = "number";
    public static final String FIELD_TYPE_DATE = "date";
    public static final String FIELD_TYPE_DATETIME = "datetime";
    public static final String FIELD_TYPE_SELECT = "select";
    public static final String FIELD_TYPE_MULTI_SELECT = "multiSelect";
    public static final String FIELD_TYPE_USER = "user";
    public static final String FIELD_TYPE_DEPT = "dept";
    public static final String FIELD_TYPE_FILE = "file";
    public static final String FIELD_TYPE_IMAGE = "image";

    // ==================== 依赖注入 ====================

    private final InstStepQueryRepository instStepQueryRepository;
    /** 表单值真实落点：fe_wf_instance_draft（business_key=instId，form_data 为扁平 fieldId→value） */
    private final ProcessInstanceDraftMapper processInstanceDraftMapper;
    private final FlowLedgerColumnRepository flowLedgerColumnRepository;
    private final StepFormDataSourceService stepFormDataSourceService;
    private final ObjectMapper objectMapper;

    // ==================== 核心方法 ====================

    /**
     * 获取表单字段值
     *
     * @param instId  流程实例ID
     * @param stepId  步骤ID
     * @param formId  表单ID
     * @param fieldId 字段ID
     * @return 字段值
     */
    public Object getFormFieldValue(String instId, String stepId, String formId, String fieldId) {
        log.debug("获取表单字段值: instId={}, stepId={}, formId={}, fieldId={}",
                instId, stepId, formId, fieldId);

        if (instId == null || fieldId == null) {
            log.warn("获取表单字段值失败: 参数为空");
            return null;
        }

        // 库内实证确认 fe_wf_inst_step 没有 form_data 列，
        // 原 selectByInstIdAndStepId 引用不存在的列，查询恒失败并被吞掉，导致
        // 「指定表单字段」「表单部门」「条件用户表单条件」全部取不到值。
        // 表单值真实落点为 fe_wf_instance_draft（business_key=instId，每表单一行，
        // form_data 为扁平 fieldId→value）；该表无步骤维度，stepId 仅保留契约参数。
        try {
            List<ProcessInstanceDraftPO> rows = TenantHelper.ignore(() ->
                    processInstanceDraftMapper.selectList(
                            new QueryWrapper<ProcessInstanceDraftPO>().eq("business_key", instId)));
            if (rows == null || rows.isEmpty()) {
                return null;
            }
            for (ProcessInstanceDraftPO row : rows) {
                String formDataStr = row.getFormData();
                if (formDataStr == null || formDataStr.isBlank()) {
                    continue;
                }
                JsonNode node = objectMapper.readTree(formDataStr);
                if (node == null || !node.isObject()) {
                    continue;
                }
                JsonNode value = node.get(fieldId);
                if (value != null && !value.isNull() && !value.isMissingNode()) {
                    return objectMapper.convertValue(value, Object.class);
                }
            }
            return null;
        } catch (Exception e) {
            log.error("解析表单数据失败: instId={}", instId, e);
            return null;
        }
    }

    /**
     * 获取表单字段值（字符串形式）
     *
     * @param instId  流程实例ID
     * @param stepId  步骤ID
     * @param formId  表单ID
     * @param fieldId 字段ID
     * @return 字段值字符串
     */
    public String getFormFieldValueAsString(String instId, String stepId, String formId, String fieldId) {
        Object value = getFormFieldValue(instId, stepId, formId, fieldId);
        return convertToString(value);
    }

    /**
     * 批量获取表单字段值
     *
     * @param instId  流程实例ID
     * @param stepId  步骤ID
     * @param formId  表单ID
     * @param fieldIds 字段ID列表
     * @return 字段值映射
     */
    public Map<String, Object> getFormFieldValues(String instId, String stepId, String formId,
                                                  List<String> fieldIds) {
        log.debug("批量获取表单字段值: instId={}, stepId={}, fieldCount={}",
                instId, stepId, fieldIds != null ? fieldIds.size() : 0);

        if (fieldIds == null || fieldIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, Object> result = new HashMap<>();
        for (String fieldId : fieldIds) {
            result.put(fieldId, getFormFieldValue(instId, stepId, formId, fieldId));
        }

        return result;
    }

    // ==================== 字段类型转换 ====================

    /**
     * 转换字段值
     *
     * @param value     原始值
     * @param fieldType 字段类型
     * @return 转换后的值
     */
    public String convertFieldValue(Object value, String fieldType) {
        if (value == null) {
            return "";
        }

        if (fieldType == null) {
            return convertToString(value);
        }

        switch (fieldType.toLowerCase()) {
            case FIELD_TYPE_TEXT:
            case FIELD_TYPE_NUMBER:
                return convertToString(value);

            case FIELD_TYPE_DATE:
                return formatDate(value);

            case FIELD_TYPE_DATETIME:
                return formatDateTime(value);

            case FIELD_TYPE_SELECT:
            case FIELD_TYPE_MULTI_SELECT:
                return formatSelectValue(value);

            case FIELD_TYPE_USER:
                return formatUserValue(value);

            case FIELD_TYPE_DEPT:
                return formatDeptValue(value);

            case FIELD_TYPE_FILE:
            case FIELD_TYPE_IMAGE:
                return formatFileValue(value);

            default:
                return convertToString(value);
        }
    }

    /**
     * 转换值为字符串
     */
    private String convertToString(Object value) {
        if (value == null) {
            return "";
        }

        if (value instanceof String) {
            return (String) value;
        }

        if (value instanceof Collection) {
            return ((Collection<?>) value).stream()
                    .map(this::convertToString)
                    .collect(Collectors.joining(","));
        }

        return String.valueOf(value);
    }

    /**
     * 格式化日期
     */
    private String formatDate(Object value) {
        if (value == null) {
            return "";
        }

        String strValue = convertToString(value);

        // 如果已经是日期格式，直接返回
        if (strValue.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return strValue;
        }

        return strValue;
    }

    /**
     * 格式化日期时间
     */
    private String formatDateTime(Object value) {
        if (value == null) {
            return "";
        }

        String strValue = convertToString(value);

        // 如果已经是日期时间格式，直接返回
        if (strValue.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")) {
            return strValue;
        }

        return strValue;
    }

    /**
     * 格式化选择值
     */
    private String formatSelectValue(Object value) {
        if (value == null) {
            return "";
        }

        if (value instanceof Collection) {
            return ((Collection<?>) value).stream()
                    .map(this::convertToString)
                    .collect(Collectors.joining(","));
        }

        return convertToString(value);
    }

    /**
     * 格式化用户值
     */
    private String formatUserValue(Object value) {
        if (value == null) {
            return "";
        }

        // value 可能是用户ID、用户JSON对象、用户ID列表
        if (value instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> userJson = (Map<String, Object>) value;
            return userJson.get("userName") != null ? String.valueOf(userJson.get("userName")) : "";
        }

        if (value instanceof List) {
            List<?> userList = (List<?>) value;
            return userList.stream()
                    .map(item -> {
                        if (item instanceof Map) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> userJson = (Map<String, Object>) item;
                            return userJson.get("userName") != null ? String.valueOf(userJson.get("userName")) : "";
                        }
                        return convertToString(item);
                    })
                    .collect(Collectors.joining(","));
        }

        return convertToString(value);
    }

    /**
     * 格式化部门值
     */
    private String formatDeptValue(Object value) {
        if (value == null) {
            return "";
        }

        // value 可能是部门ID、部门JSON对象、部门ID列表
        if (value instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> deptJson = (Map<String, Object>) value;
            return deptJson.get("deptName") != null ? String.valueOf(deptJson.get("deptName")) : "";
        }

        if (value instanceof List) {
            List<?> deptList = (List<?>) value;
            return deptList.stream()
                    .map(item -> {
                        if (item instanceof Map) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> deptJson = (Map<String, Object>) item;
                            return deptJson.get("deptName") != null ? String.valueOf(deptJson.get("deptName")) : "";
                        }
                        return convertToString(item);
                    })
                    .collect(Collectors.joining(","));
        }

        return convertToString(value);
    }

    /**
     * 格式化文件值
     */
    private String formatFileValue(Object value) {
        if (value == null) {
            return "";
        }

        // value 可能是文件JSON对象列表
        if (value instanceof List) {
            List<?> fileList = (List<?>) value;
            return fileList.stream()
                    .map(item -> {
                        if (item instanceof Map) {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> fileJson = (Map<String, Object>) item;
                            return fileJson.get("fileName") != null ? String.valueOf(fileJson.get("fileName")) : "";
                        }
                        return convertToString(item);
                    })
                    .collect(Collectors.joining(","));
        }

        return convertToString(value);
    }

    // ==================== 表单列定义 ====================

    /**
     * 获取表单列定义
     *
     * @param formId 表单ID
     * @return 列定义列表
     */
    public List<FlowLedgerColumn> getFormColumns(String formId) {
        log.debug("获取表单列定义: formId={}", formId);

        if (formId == null || formId.isEmpty()) {
            return Collections.emptyList();
        }

        return flowLedgerColumnRepository.findByFormId(formId);
    }

    /**
     * 获取表单列定义（指定版本）
     *
     * @param formId    表单ID
     * @param version   版本号
     * @return 列定义列表
     */
    public List<FlowLedgerColumn> getFormColumns(String formId, String version) {
        log.debug("获取表单列定义: formId={}, version={}", formId, version);

        if (formId == null || formId.isEmpty()) {
            return Collections.emptyList();
        }

        if (version == null || version.isEmpty()) {
            return getFormColumns(formId);
        }

        return flowLedgerColumnRepository.findByFormIdAndVersion(formId, version);
    }

    /**
     * 获取表单列定义Map
     *
     * @param formId 表单ID
     * @return 列定义Map，key为字段ID
     */
    public Map<String, FlowLedgerColumn> getFormColumnMap(String formId) {
        List<FlowLedgerColumn> columns = getFormColumns(formId);
        if (columns == null || columns.isEmpty()) {
            return Collections.emptyMap();
        }

        return columns.stream()
                .filter(col -> col.getColumnId() != null)
                .collect(Collectors.toMap(
                        FlowLedgerColumn::getColumnId,
                        col -> col,
                        (v1, v2) -> v1
                ));
    }

    // ==================== 数据验证 ====================

    /**
     * 验证表单数据
     *
     * @param formId  表单ID
     * @param formData 表单数据
     * @return 验证结果
     */
    public ValidationResult validateFormData(String formId, Map<String, Object> formData) {
        log.debug("验证表单数据: formId={}", formId);

        if (formData == null || formData.isEmpty()) {
            return ValidationResult.fail("表单数据为空");
        }

        List<FlowLedgerColumn> columns = getFormColumns(formId);
        if (columns == null || columns.isEmpty()) {
            return ValidationResult.success();
        }

        List<String> errors = new ArrayList<>();

        for (FlowLedgerColumn column : columns) {
            String columnId = column.getColumnId();
            boolean required = "1".equals(column.getIsRequired());

            Object value = formData.get(columnId);

            // 验证必填
            if (required && isEmpty(value)) {
                errors.add("字段[" + (column.getColumnName() != null ? column.getColumnName() : columnId) + "]为必填项");
                continue;
            }

            // 验证数据类型
            if (!isEmpty(value)) {
                String validationError = validateFieldType(value, column);
                if (validationError != null) {
                    errors.add(validationError);
                }
            }
        }

        if (errors.isEmpty()) {
            return ValidationResult.success();
        }

        return ValidationResult.fail(String.join("; ", errors));
    }

    /**
     * 验证字段类型
     */
    private String validateFieldType(Object value, FlowLedgerColumn column) {
        String columnId = column.getColumnId();
        String columnName = column.getColumnName() != null ? column.getColumnName() : columnId;
        String fieldType = column.getColumnType();

        try {
            switch (fieldType != null ? fieldType.toLowerCase() : "") {
                case FIELD_TYPE_NUMBER:
                    if (!isNumeric(value)) {
                        return "字段[" + columnName + "]必须为数字";
                    }
                    break;

                case FIELD_TYPE_DATE:
                    if (!isValidDate(value)) {
                        return "字段[" + columnName + "]必须为有效日期";
                    }
                    break;

                case FIELD_TYPE_DATETIME:
                    if (!isValidDateTime(value)) {
                        return "字段[" + columnName + "]必须为有效日期时间";
                    }
                    break;

                case FIELD_TYPE_USER:
                    // 用户类型验证
                    break;

                case FIELD_TYPE_DEPT:
                    // 部门类型验证
                    break;
            }
        } catch (Exception e) {
            log.warn("字段验证异常: columnId={}", columnId, e);
            return "字段[" + columnName + "]验证失败";
        }

        return null;
    }

    /**
     * 判断值是否为空
     */
    private boolean isEmpty(Object value) {
        if (value == null) {
            return true;
        }

        if (value instanceof String) {
            return ((String) value).trim().isEmpty();
        }

        if (value instanceof Collection) {
            return ((Collection<?>) value).isEmpty();
        }

        return false;
    }

    /**
     * 判断值是否为数字
     */
    private boolean isNumeric(Object value) {
        if (value instanceof Number) {
            return true;
        }

        try {
            Double.parseDouble(convertToString(value));
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 判断值是否为有效日期
     */
    private boolean isValidDate(Object value) {
        String strValue = convertToString(value);
        return strValue.matches("\\d{4}-\\d{2}-\\d{2}");
    }

    /**
     * 判断值是否为有效日期时间
     */
    private boolean isValidDateTime(Object value) {
        String strValue = convertToString(value);
        return strValue.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}");
    }

    // ==================== 数据转换 ====================

    /**
     * 转换表单数据为流程变量
     *
     * @param formData 表单数据
     * @param formId   表单ID
     * @return 流程变量Map
     */
    public Map<String, Object> convertToProcessVariables(Map<String, Object> formData, String formId) {
        log.debug("转换表单数据为流程变量: formId={}", formId);

        if (formData == null || formData.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, FlowLedgerColumn> columnMap = getFormColumnMap(formId);
        Map<String, Object> variables = new HashMap<>();

        for (Map.Entry<String, Object> entry : formData.entrySet()) {
            String fieldId = entry.getKey();
            Object value = entry.getValue();

            FlowLedgerColumn column = columnMap.get(fieldId);
            if (column != null) {
                // 根据列定义进行类型转换
                String convertedValue = convertFieldValue(value, column.getColumnType());
                variables.put(fieldId, convertedValue);
            } else {
                variables.put(fieldId, value);
            }
        }

        return variables;
    }

    // ==================== 内部类 ====================

    /**
     * 表单数据验证结果
     */
    @lombok.Data
    @lombok.Builder
    public static class ValidationResult {
        private boolean valid;
        private String message;

        public static ValidationResult success() {
            return ValidationResult.builder()
                    .valid(true)
                    .message("验证通过")
                    .build();
        }

        public static ValidationResult fail(String message) {
            return ValidationResult.builder()
                    .valid(false)
                    .message(message)
                    .build();
        }
    }
}
