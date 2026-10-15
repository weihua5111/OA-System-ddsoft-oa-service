package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ReportValueRequestDTO;
import org.flowengine.workflow.application.workflow.util.JsEvaluator;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.DataRange;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.ValueTimeRange;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.ValueType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 报表控件计算服务
 * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.thread.CalReportValueThread
 */
@Service
public class ReportValueService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ReportValueService.class);

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    /**
     * 计算报表控件值
     *
     * @param request 请求参数
     * @param userId 用户ID
     * @return 计算结果
     */
    public String calculateReportValue(ReportValueRequestDTO request, String userId) {
        log.info("计算报表控件值: flowInstId={}, dataMethod={}, userId={}",
                request.getFlowInstId(), request.getDataMethod(), userId);

        if (request == null || request.getDataMethod() == null || request.getSqlData() == null) {
            return "";
        }

        try {
            // 获取流程ID映射
            Map<String, List<Integer>> newFlowIdMap = getNewFlowIdMap(request.getFlowInstId());

            List<ReportValueRequestDTO.SqlDataItem> sqlDataList = request.getSqlData();
            Map<String, Object> resultValueMap = new HashMap<>();

            // 有序、逐项执行数据库查询，避免每个请求子项都创建原生线程并无界放大数据库并发。
            for (ReportValueRequestDTO.SqlDataItem sqlData : sqlDataList) {
                try {
                    calculateSqlValue(sqlData, resultValueMap, request.getFlowInstId(), newFlowIdMap);
                } catch (DataAccessException e) {
                    log.error("计算SQL值失败(数据库访问): {}", e.getMessage(), e);
                } catch (RuntimeException e) {
                    log.error("计算SQL值失败(子项): index={}", sqlData == null ? null : sqlData.getIndex(), e);
                }
            }

            // 替换公式中的变量并计算
            String dataMethod = request.getDataMethod();
            for (String key : resultValueMap.keySet()) {
                Object value = resultValueMap.get(key);
                dataMethod = dataMethod.replace(key, String.valueOf(value));
            }

            // 执行公式计算
            if (sqlDataList.size() > 1) {
                Object result = JsEvaluator.eval(dataMethod);
                return result != null ? result.toString() : "";
            } else {
                return dataMethod;
            }
        } catch (DataAccessException e) {
            log.error("计算报表控件值失败(数据库访问): {}", e.getMessage(), e);
            return "";
        } catch (Exception e) {
            log.error("计算报表控件值失败(未知错误): {}", e.getMessage(), e);
            return "";
        }
    }

    /**
     * 根据流程实例ID获取流程ID映射
     */
    private Map<String, List<Integer>> getNewFlowIdMap(String flowInstId) {
        Map<String, List<Integer>> newFlowIdMap = new HashMap<>();

        if (flowInstId == null || flowInstId.isEmpty()) {
            return newFlowIdMap;
        }

        try {
            // 获取流程ID
            String flowId = getBusFlowId(flowInstId);
            if (flowId == null || flowId.isEmpty()) {
                return newFlowIdMap;
            }

            // 获取流程阶段转换映射列表
            String sql = """
                SELECT original_flow_id, flow_id
                FROM form_data_flow_id_conversion
                WHERE flow_id = ?
                """;

            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, flowId);
            if (list != null && !list.isEmpty()) {
                for (Map<String, Object> map : list) {
                    String originalFlowId = String.valueOf(map.get("original_flow_id"));
                    Integer newFlowId = ((Number) map.get("flow_id")).intValue();

                    if (newFlowIdMap.containsKey(originalFlowId)) {
                        newFlowIdMap.get(originalFlowId).add(newFlowId);
                    } else {
                        List<Integer> idList = new ArrayList<>();
                        idList.add(newFlowId);
                        newFlowIdMap.put(originalFlowId, idList);
                    }
                }
            }
        } catch (DataAccessException e) {
            log.warn("获取流程ID映射失败(数据库访问): {}", e.getMessage());
        }

        return newFlowIdMap;
    }

    /**
     * 获取业务表关联的流程ID
     */
    private String getBusFlowId(String flowInstId) {
        try {
            String sql = """
                SELECT proc_id
                FROM oa_inst_info
                WHERE inst_id = ?
                """;
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, flowInstId);
            if (list != null && !list.isEmpty()) {
                return String.valueOf(list.get(0).get("proc_id"));
            }
        } catch (DataAccessException e) {
            log.warn("获取流程ID失败(数据库访问): instId={}, error={}", flowInstId, e.getMessage());
        }
        return null;
    }

    /**
     * 计算单个SQL项的值
     */
    private void calculateSqlValue(ReportValueRequestDTO.SqlDataItem sqlData,
                                   Map<String, Object> resultValueMap,
                                   String flowInstId,
                                   Map<String, List<Integer>> newFlowIdMap) {
        String index = sqlData.getIndex();
        String flowId = sqlData.getFlowId();
        String flowStepId = sqlData.getFlowStepId();
        String stepFormId = sqlData.getStepFormId();
        String formField = sqlData.getFormField();
        String dataRange = sqlData.getDataRange();
        Object dataRangeValue = sqlData.getDataRangeValue();
        String valueType = sqlData.getValueType();
        String valueTimeRange = sqlData.getValueTimeRange();

        // stepFormId 由请求传入，缺失或格式异常时直接跳过，避免空指针中断整个计算
        if (stepFormId == null || !stepFormId.contains("_")) {
            log.warn("[Security] 报表子项缺少合法的 stepFormId，跳过该子项");
            return;
        }
        // 分解表单的ID和版本；两段都必须是普通 SQL 标识符片段，禁止把请求内容拼成 SQL 结构。
        String[] stepFrom = stepFormId.split("_", -1);
        if (stepFrom.length != 2 || !isSafeSqlIdentifier(stepFrom[0]) || !isSafeSqlIdentifier(stepFrom[1])) {
            log.warn("[Security] 报表子项 stepFormId 格式异常，跳过该子项");
            return;
        }

        // 设置返回值
        String key = formField + "_" + index;
        resultValueMap.put(key, 0);

        // 获取取值范围
        dataRangeValue = getDataRangeValue(dataRangeValue);

        // 构建SQL
        StringBuilder sql = new StringBuilder();
        ValueType vt = ValueType.SUM;
        try {
            if (valueType != null) {
                vt = ValueType.valueOf(valueType.toUpperCase());
            }
        } catch (Exception e) {
            vt = ValueType.SUM;
        }
        sql.append("select ").append(ReportConstUtils.getValueTypeStr(vt, formField)).append(" resultvalue from ");
        sql.append("[tableName]").append(" where 1=1 ");

        // 数据范围
        DataRange dr = DataRange.ALL;
        try {
            if (dataRange != null) {
                dr = DataRange.valueOf(dataRange.toUpperCase());
            }
        } catch (Exception e) {
            dr = DataRange.ALL;
        }
        String dataRangeStr = dataRangeValue != null ? String.valueOf(dataRangeValue) : "";
        // 安全加固：formField 会拼进 SELECT 列表，dataRangeValue 会拼进 IN 条件，二者都来自请求体。
        // 先做白名单校验再拼接，否则等同于把 SQL 拼装权交给调用方；
        // 校验不通过时直接跳过该项，resultValueMap 中已预置 0，不影响其他子项计算。
        if (!isSafeFieldName(formField) || !isSafeInListValue(dataRangeStr)) {
            log.warn("[Security] 报表计算参数未通过校验，跳过该子项: formField={}, dataRange={}", formField, dataRange);
            return;
        }
        sql.append(ReportConstUtils.getDataRangeStr(dr, dataRangeStr));

        // 时间范围
        ValueTimeRange vtr = null;
        try {
            if (valueTimeRange != null) {
                vtr = ValueTimeRange.valueOf(valueTimeRange.toUpperCase());
            }
        } catch (Exception e) {
            // 忽略
        }
        if (vtr != null) {
            sql.append(ReportConstUtils.getValueTimeRangeStr(vtr));
        }

        // 如果流程实例存在，并且实例涉及的所有流程ID包含当前计算字段的流程ID
        if (flowInstId != null && !flowInstId.isEmpty()
                && newFlowIdMap != null && !newFlowIdMap.isEmpty()
                && newFlowIdMap.containsKey(flowId)) {
            List<Integer> newFlowIds = newFlowIdMap.get(flowId);
            for (Integer newFlowId : newFlowIds) {
                List<String> tableList = getFlowAllTable(newFlowId);
                boolean found = getFieldValue(tableList, sql.toString(), flowInstId, key, resultValueMap);
                if (found) {
                    break;
                }
            }
        } else if ("mnew".equalsIgnoreCase(valueType)) {
            // 不存在实例，获取最新值
        } else {
            // 表名只能由经过校验的请求片段与服务端流程映射组成。
            String tableName = getTableName(flowId, flowStepId, stepFrom);
            if (!isSafeSqlIdentifier(tableName)) {
                log.warn("[Security] 报表计算生成了不安全的表名，跳过该子项");
                return;
            }
            setValue(sql.toString().replace("[tableName]", tableName), key, resultValueMap);
        }
    }

    /**
     * 获取与流程相关的所有表
     */
    private List<String> getFlowAllTable(Integer newFlowId) {
        List<String> tableList = new ArrayList<>();
        try {
            String sql = """
                SELECT TABLE_NAME
                FROM information_schema.tables
                WHERE table_name LIKE ?
                """;
            String pattern = ReportConstUtils.FORM_DATA_TABLE_PREFIX + newFlowId + "_%";
            List<Map<String, Object>> listMap = jdbcTemplate.queryForList(sql, pattern);
            if (listMap != null && !listMap.isEmpty()) {
                for (Map<String, Object> map : listMap) {
                    Object name = map.get("TABLE_NAME");
                    if (name != null) {
                        tableList.add(name.toString());
                    }
                }
            }
        } catch (DataAccessException e) {
            log.warn("获取流程表列表失败(数据库访问): newFlowId={}, error={}", newFlowId, e.getMessage());
        }
        return tableList;
    }

    /**
     * 获取字段值
     */
    private boolean getFieldValue(List<String> tableList, String sql, String flowInstId,
                                  String key, Map<String, Object> resultValueMap) {
        for (String tableName : tableList) {
            if (!isSafeSqlIdentifier(tableName)) {
                log.warn("[Security] 元数据返回了不安全的表名，跳过: tableName={}", tableName);
                continue;
            }
            String doSql = sql.replace("[tableName]", tableName);
            boolean flag = setValue(doSql, flowInstId, key, resultValueMap);
            if (flag) {
                return true;
            }
        }
        return false;
    }

    /**
     * 设置结果（无条件）
     */
    private void setValue(String sql, String key, Map<String, Object> resultValueMap) {
        try {
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql);
            if (list != null && !list.isEmpty()) {
                Map<String, Object> map = list.get(0);
                Object obj = map.get("resultvalue");
                if (obj != null && !String.valueOf(obj).isEmpty()) {
                    resultValueMap.put(key, obj);
                }
            }
        } catch (DataAccessException e) {
            log.debug("查询结果为空(数据库访问): sql={}, error={}", sql, e.getMessage());
        }
    }

    /**
     * 设置结果（带流程实例ID条件）
     */
    private boolean setValue(String sql, String flowInstId, String key, Map<String, Object> resultValueMap) {
        String doSql = sql + " and " + ReportConstUtils.FLOW_INST_ID + " = ?";
        try {
            List<Map<String, Object>> list = jdbcTemplate.queryForList(doSql, flowInstId);
            if (list != null && !list.isEmpty()) {
                Map<String, Object> map = list.get(0);
                Object obj = map.get("resultvalue");
                if (obj != null && !String.valueOf(obj).isEmpty()) {
                    resultValueMap.put(key, obj);
                    return true;
                }
            }
        } catch (DataAccessException e) {
            log.debug("查询结果为空(数据库访问): sql={}, error={}", doSql, e.getMessage());
        }
        return false;
    }

    /**
     * 报表字段名白名单：只允许常规标识符，用于阻断把任意 SQL 片段拼进 SELECT 列表。
     */
    private static final Pattern SAFE_FIELD_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{0,63}$");
    private static final Pattern SAFE_SQL_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{0,63}$");

    /**
     * 纯数字 ID 列表，如 1,2,3
     */
    private static final Pattern SAFE_NUMBER_LIST = Pattern.compile("^[0-9]+(\\s*,\\s*[0-9]+)*$");

    /**
     * 单引号包裹的字面量列表，如 'a','b'
     */
    private static final Pattern SAFE_QUOTED_ITEM = Pattern.compile("^'[^'\\\\;]*'$");

    /**
     * 校验动态表名或标识符片段是否为单个合法 SQL 标识符。
     */
    private static boolean isSafeSqlIdentifier(String identifier) {
        return identifier != null && SAFE_SQL_IDENTIFIER.matcher(identifier).matches();
    }

    /**
     * 校验报表字段名是否可安全拼入 SQL
     */
    private static boolean isSafeFieldName(String fieldName) {
        return fieldName != null && SAFE_FIELD_NAME.matcher(fieldName).matches();
    }

    /**
     * 校验 IN 条件取值是否安全。
     * 该值会被原样拼进 IN (...)，只允许数字列表或不含引号/转义/注释符的字面量列表，
     * 避免调用方通过取值闭合括号后追加任意 SQL。
     */
    private static boolean isSafeInListValue(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String trimmed = value.trim();
        if (SAFE_NUMBER_LIST.matcher(trimmed).matches()) {
            return true;
        }
        for (String item : trimmed.split(",")) {
            String token = item.trim();
            if (!SAFE_QUOTED_ITEM.matcher(token).matches()) {
                return false;
            }
            if (token.contains("--") || token.contains("/*")) {
                return false;
            }
        }
        return true;
    }

    /**
     * 如果值范围存在，则进行解析
     */
    private Object getDataRangeValue(Object dataRangeValue) {
        if (dataRangeValue instanceof List) {
            StringBuilder str = new StringBuilder();
            List<?> dataRangeValues = (List<?>) dataRangeValue;
            for (Object obj : dataRangeValues) {
                if (str.length() > 0) {
                    str.append(",");
                }
                str.append("'").append(obj).append("'");
            }
            dataRangeValue = str.toString();
        }
        return dataRangeValue;
    }

    /**
     * 获取数据库表名
     */
    private String getTableName(String flowId, String flowStepId, String[] stepFroms) {
        // 获取转换的流程ID
        int newFlowId = getNewFlowId(flowId, flowStepId);
        // 表名: form_data_{flowId}_{formId}_{formVersion}
        String tableName = ReportConstUtils.FORM_DATA_TABLE_PREFIX + newFlowId + "_" + stepFroms[0] + "_" + stepFroms[1];
        return tableName;
    }

    /**
     * 获取新流程ID（流程阶段转换）
     */
    private int getNewFlowId(String flowId, String flowStepId) {
        try {
            String sql = """
                SELECT new_flow_id
                FROM form_data_flow_id_conversion
                WHERE flow_id = ? AND flow_step_id = ?
                LIMIT 1
                """;
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, flowId, flowStepId);
            if (list != null && !list.isEmpty()) {
                return ((Number) list.get(0).get("new_flow_id")).intValue();
            }
        } catch (DataAccessException e) {
            log.warn("获取新流程ID失败(数据库访问): flowId={}, flowStepId={}, error={}", flowId, flowStepId, e.getMessage());
        }
        return Integer.parseInt(flowId);
    }
}
