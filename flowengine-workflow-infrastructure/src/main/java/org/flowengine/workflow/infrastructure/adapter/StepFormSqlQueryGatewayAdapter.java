package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.StepFormSqlQueryGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link StepFormSqlQueryGateway} 的 infrastructure 实现。
 *
 * <p><b>搬迁来源</b>：SQL 逐字来自 {@code StepFormDataSourceService} 的
 * {@code querySqlData} 与 {@code queryLocalDictData}（20261015-P1-5b）。
 *
 * <p><b>为什么两个方法的失败都降级为空列表而不抛出</b>：这两条路径的调用方是
 * 前端下拉框取数，原实现即「失败记 error 日志 + 返回空列表」，让页面渲染出空选项
 * 而不是抛 500。本轮搬迁保持该行为不变。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepFormSqlQueryGatewayAdapter implements StepFormSqlQueryGateway {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Map<String, Object>> queryForList(String sql, Object[] args) {
        try {
            return jdbcTemplate.queryForList(sql, args == null ? new Object[0] : args);
        } catch (Exception e) {
            log.error("SQL数据源查询失败: sql={}, error={}", sql, e.getMessage());
            return new ArrayList<>();
        }
    }

    @Override
    public List<Map<String, Object>> queryDictData(String dictType) {
        try {
            String sql = "SELECT dict_value AS value, dict_label AS label, css_class, list_class, dict_sort " +
                    "FROM sys_dict_data WHERE dict_type = ? AND status = '0' ORDER BY dict_sort";
            List<Map<String, Object>> result = jdbcTemplate.queryForList(sql, dictType);
            return result != null ? result : new ArrayList<>();
        } catch (Exception e) {
            log.warn("本地字典查询失败: dictType={}, error={}", dictType, e.getMessage());
            return new ArrayList<>();
        }
    }
}
