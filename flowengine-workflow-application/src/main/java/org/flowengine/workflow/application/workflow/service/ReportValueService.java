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
import java.util.concurrent.ConcurrentHashMap;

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
            Map<String, Object> resultValueMap = new ConcurrentHashMap<>();

            // 多线程并发计算各子项
            Thread[] threads = new Thread[sqlDataList.size()];
            for (int i = 0; i < sqlDataList.size(); i++) {
                final int index = i;
                ReportValueRequestDTO.SqlDataItem sqlData = sqlDataList.get(index);
                threads[i] = new Thread(() -> {
                    try {
                        calculateSqlValue(sqlData, resultValueMap, request.getFlowInstId(), newFlowIdMap);
                    } catch (DataAccessException e) {
                        log.error("计算SQL值失败(数据库访问): {}", e.getMessage(), e);
                    }
                });
                threads[i].start();
            }

            // 等待所有线程完成
            for (Thread thread : threads) {
                thread.join();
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

        // 分解表单的ID和版本
        String[] stepFrom = stepFormId.split("_");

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
            // 表名
            String tableName = getTableName(flowId, flowStepId, stepFrom);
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
