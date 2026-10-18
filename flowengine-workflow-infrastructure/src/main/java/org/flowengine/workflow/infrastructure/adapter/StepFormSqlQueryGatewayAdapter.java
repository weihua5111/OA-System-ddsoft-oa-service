package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.StepFormSqlQueryGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 * <p><b>20261018 安全加固（M-02）</b>：自定义 SQL 数据源的语句在应用层已被
 * {@code SqlSelectGuard} 收敛为单条只读 SELECT，但「慢查询拖死连接池」与
 * 「一次拉全表」属于执行层问题，应用层管不到。故此处直接持有
 * {@link PreparedStatement}，显式设置 {@code queryTimeout} 与 {@code maxRows}：
 * <ul>
 *   <li>超时 10s——原实现继承 {@code JdbcTemplate} 默认的「无限等待」，
 *       一条 {@code SELECT pg_sleep(600)} 就能长期占用连接；</li>
 *   <li>最多 1000 行——与 {@code StepFormDataSourceService.MAX_QUERY_ROWS} 同口径，
 *       作为 LIMIT 被绕过或数据库方言差异时的最后一道闸。</li>
 * </ul>
 * 刻意不改动共享的 {@code JdbcTemplate} Bean 的全局属性（那会影响全应用其它查询），
 * 只在本次语句上生效。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepFormSqlQueryGatewayAdapter implements StepFormSqlQueryGateway {

    /** 单条自定义 SQL 的执行超时（秒）。 */
    private static final int QUERY_TIMEOUT_SECONDS = 10;

    /** 单次查询的最大返回行数。 */
    private static final int MAX_ROWS = 1000;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Map<String, Object>> queryForList(String sql, Object[] args) {
        try {
            return jdbcTemplate.execute(
                    (PreparedStatementCreator) connection -> {
                        PreparedStatement statement = connection.prepareStatement(sql);
                        statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                        statement.setMaxRows(MAX_ROWS);
                        Object[] effectiveArgs = args == null ? new Object[0] : args;
                        for (int i = 0; i < effectiveArgs.length; i++) {
                            statement.setObject(i + 1, effectiveArgs[i]);
                        }
                        return statement;
                    },
                    (PreparedStatementCallback<List<Map<String, Object>>>) StepFormSqlQueryGatewayAdapter::readRows);
        } catch (Exception e) {
            log.error("SQL数据源查询失败: sql={}, error={}", sql, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 逐行读取结果集。用 {@link LinkedHashMap} 保留列顺序，前端下拉框按列名取值，
     * 顺序无关但可读性更好；与 {@code JdbcTemplate.queryForList} 的列名取值语义一致。
     */
    private static List<Map<String, Object>> readRows(PreparedStatement statement) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (ResultSet resultSet = statement.executeQuery()) {
            ResultSetMetaData metaData = resultSet.getMetaData();
            int columnCount = metaData.getColumnCount();
            while (resultSet.next()) {
                Map<String, Object> row = new LinkedHashMap<>(columnCount);
                for (int i = 1; i <= columnCount; i++) {
                    row.put(metaData.getColumnLabel(i), resultSet.getObject(i));
                }
                rows.add(row);
            }
        }
        return rows;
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
