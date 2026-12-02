package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ReportValueRequestDTO;
import org.flowengine.workflow.application.workflow.util.FormulaEvaluator;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.DataRange;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.ValueTimeRange;
import org.flowengine.workflow.application.workflow.util.ReportConstUtils.ValueType;
import org.flowengine.workflow.domain.gateway.ReportValueQueryGateway;
import org.springframework.dao.DataAccessException;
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

    /**
     * 报表取数网关（domain 端口）。
     *
     * 5b：原先本服务注入 JdbcTemplate 直查 form_data_flow_id_conversion /
     * oa_inst_info 并执行动态拼装的聚合 SQL，属架构审计 P1-5 点名的应用层持有 JDBC 细节。
     * 现统一走 domain 端口，SQL 与元数据查询全部下移到 infrastructure。
     *
     * <p>与原先的差异：原字段标了 {@code @Autowired(required = false)}（允许为 null），
     * 端口由 Spring 强制注入，不再需要空值判断——本服务现在必然拿到网关。
     */
    private final ReportValueQueryGateway reportValueQueryGateway;

    public ReportValueService(ReportValueQueryGateway reportValueQueryGateway) {
        this.reportValueQueryGateway = reportValueQueryGateway;
    }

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
                // 空值按 0 参与运算，避免 "null" 字面量把整条公式变成不可计算的字符串
                dataMethod = dataMethod.replace(key, value == null ? "0" : String.valueOf(value));
            }

            // 执行公式计算：变量已替换为数字，交给纯算术解析器，不涉及任何脚本引擎
            if (sqlDataList.size() > 1) {
                Object result = FormulaEvaluator.eval(dataMethod);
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
            List<Map<String, Object>> list = reportValueQueryGateway.selectFlowIdConversion(flowId);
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
        return reportValueQueryGateway.selectProcIdByInstId(flowInstId);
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
        String pattern = ReportConstUtils.FORM_DATA_TABLE_PREFIX + newFlowId + "_%";
        return reportValueQueryGateway.selectTableNamesByPattern(pattern);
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
        String value = reportValueQueryGateway.querySingleResultValue(sql);
        if (value != null && !value.isEmpty()) {
            resultValueMap.put(key, value);
        }
    }

    /**
     * 设置结果（带流程实例ID条件）
     */
    private boolean setValue(String sql, String flowInstId, String key, Map<String, Object> resultValueMap) {
        String doSql = sql + " and " + ReportConstUtils.FLOW_INST_ID + " = ?";
        String value = reportValueQueryGateway.querySingleResultValue(doSql, flowInstId);
        if (value != null && !value.isEmpty()) {
            resultValueMap.put(key, value);
            return true;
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
        Integer newFlowId = reportValueQueryGateway.selectNewFlowId(flowId, flowStepId);
        if (newFlowId != null) {
            return newFlowId;
        }
        return Integer.parseInt(flowId);
    }
}
