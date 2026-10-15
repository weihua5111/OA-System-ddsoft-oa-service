package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.ReportValueQueryGateway;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link ReportValueQueryGateway} 的 infrastructure 实现。
 *
 * <p><b>搬迁来源</b>：SQL 逐字来自 {@code ReportValueService} 的
 * {@code getNewFlowIdMap / getBusFlowId / getFlowAllTable / getNewFlowId / setValue}
 * 五处（20261015-P1-5b）。
 *
 * <p><b>异常策略保持原样</b>：这几处原实现统一「捕获 {@code DataAccessException} →
 * 记 warn/debug → 返回空」——因为报表控件是页面上的一块展示区，取不到值应显示为 0
 * 而不是让整个表单打不开。本适配器逐条保留该降级行为，但把日志文案中的方法名
 * 保留为原样（便于线上按老关键字检索日志）。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportValueQueryGatewayAdapter implements ReportValueQueryGateway {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Map<String, Object>> selectFlowIdConversion(String flowId) {
        try {
            String sql = """
                SELECT original_flow_id, flow_id
                FROM form_data_flow_id_conversion
                WHERE flow_id = ?
                """;
            List<Map<String, Object>> list = jdbcTemplate.queryForList(sql, flowId);
            return list != null ? list : new ArrayList<>();
        } catch (DataAccessException e) {
            log.warn("获取流程ID映射失败(数据库访问): {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    @Override
    public String selectProcIdByInstId(String flowInstId) {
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

    @Override
    public List<String> selectTableNamesByPattern(String pattern) {
        List<String> tableList = new ArrayList<>();
        try {
            String sql = """
                SELECT TABLE_NAME
                FROM information_schema.tables
                WHERE table_name LIKE ?
                """;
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
            log.warn("获取流程表列表失败(数据库访问): pattern={}, error={}", pattern, e.getMessage());
        }
        return tableList;
    }

    @Override
    public Integer selectNewFlowId(String flowId, String flowStepId) {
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
        return null;
    }

    @Override
    public String querySingleResultValue(String sql, Object... args) {
        try {
            List<Map<String, Object>> list = (args == null || args.length == 0)
                    ? jdbcTemplate.queryForList(sql)
                    : jdbcTemplate.queryForList(sql, args);
            if (list != null && !list.isEmpty()) {
                Object obj = list.get(0).get("resultvalue");
                if (obj != null && !String.valueOf(obj).isEmpty()) {
                    return String.valueOf(obj);
                }
            }
        } catch (DataAccessException e) {
            log.debug("查询结果为空(数据库访问): sql={}, error={}", sql, e.getMessage());
        }
        return null;
    }
}
