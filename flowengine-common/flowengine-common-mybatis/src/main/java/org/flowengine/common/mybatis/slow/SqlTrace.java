package org.flowengine.common.mybatis.slow;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;

/**
 * 单次 SQL 执行轨迹（MyBatis 层采集，供上层慢日志模块消费）。
 *
 * <p>20261117-chenweihua：本类只承载"一次 Executor 调用"的客观事实——
 * mapper 语句 id、耗时、影响/返回行数、异常、以及按需解析的 SQL 文本。
 *
 * <p><b>SQL 文本按需解析</b>：{@code getBoundSql} 会做一次参数拼装，代价远高于计时本身，
 * 因此只在确定要落盘（超过慢 SQL 阈值）时调用 {@link #resolveSql()}，
 * 常规请求每条 SQL 只付一次 {@code System.nanoTime()} 的成本。
 */
@Slf4j
public final class SqlTrace {

    /** SQL 文本落盘上限：超长 SQL 截断，避免一条 union 报表撑爆日志表 */
    private static final int MAX_SQL_LENGTH = 4000;

    private final MappedStatement statement;
    private final Object parameter;
    private final long durationMs;
    private final long rows;
    private final Throwable error;

    public SqlTrace(MappedStatement statement, Object parameter, long durationMs, long rows, Throwable error) {
        this.statement = statement;
        this.parameter = parameter;
        this.durationMs = durationMs;
        this.rows = rows;
        this.error = error;
    }

    /** mapper 语句 id（namespace.method，如 org.flowengine...Mapper.selectPage） */
    public String mapperId() {
        return statement == null ? "unknown" : statement.getId();
    }

    public long durationMs() {
        return durationMs;
    }

    /** 查询返回行数 / 更新影响行数；未知为 -1 */
    public long rows() {
        return rows;
    }

    /** 执行异常（正常为 null） */
    public Throwable error() {
        return error;
    }

    /**
     * 解析带占位符的 SQL 文本（失败返回 null，绝不因为日志采集让业务查询失败）。
     */
    public String resolveSql() {
        if (statement == null) {
            return null;
        }
        try {
            BoundSql boundSql = statement.getBoundSql(parameter);
            String sql = boundSql == null ? null : boundSql.getSql();
            if (sql == null) {
                return null;
            }
            String normalized = sql.replaceAll("\\s+", " ").trim();
            return normalized.length() > MAX_SQL_LENGTH ? normalized.substring(0, MAX_SQL_LENGTH) + "...[截断]" : normalized;
        } catch (Exception e) {
            log.debug("[慢SQL] 解析 SQL 文本失败: {}", e.getMessage());
            return null;
        }
    }
}
