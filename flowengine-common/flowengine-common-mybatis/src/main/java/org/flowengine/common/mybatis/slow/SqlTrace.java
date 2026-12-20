package org.flowengine.common.mybatis.slow;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;

import java.util.Locale;

/**
 * 单次 SQL 执行轨迹（MyBatis 层采集，供上层慢日志模块消费）。
 *
 * <p>：本类只承载"一次 Executor 调用"的客观事实——
 * mapper 语句 id、耗时、影响/返回行数、异常、以及按需解析的 SQL 文本。
 *
 * <p><b>SQL 文本按需解析</b>：{@code getBoundSql} 会做一次参数拼装，代价远高于计时本身，
 * 因此只在确定要落盘（超过慢 SQL 阈值）时调用 {@link #resolveSql()}，
 * 常规请求每条 SQL 只付一次 {@code System.nanoTime()} 的成本。
 *
 * <p>20261219-chenweihua 新增「裸 JDBC」通道：JdbcTemplate / 原生 JDBC 不经过 MyBatis，
 * 没有 {@link MappedStatement}，由 {@link #raw(String, long, long, Throwable)} 直接把 SQL 文本带进轨迹。
 */
@Slf4j
public final class SqlTrace {

    /** SQL 文本落盘上限：超长 SQL 截断，避免一条 union 报表撑爆日志表 */
    private static final int MAX_SQL_LENGTH = 4000;

    /** 裸 JDBC 轨迹的 mapper 标识前缀 */
    private static final String RAW_MAPPER_PREFIX = "jdbc";

    /** 裸 JDBC 轨迹从 SQL 首词截取标识时的最大长度，避免畸形 SQL 拉长 mapperId */
    private static final int MAX_RAW_VERB_LENGTH = 32;

    private final MappedStatement statement;
    private final Object parameter;
    /** 裸 JDBC 的原始 SQL 文本（MyBatis 轨迹为 null） */
    private final String rawSql;
    /** 是否裸 JDBC 轨迹：与「MyBatis 构造器但 statement == null」的既有语义严格区分 */
    private final boolean rawJdbc;
    private final long durationMs;
    private final long rows;
    private final Throwable error;

    public SqlTrace(MappedStatement statement, Object parameter, long durationMs, long rows, Throwable error) {
        this.statement = statement;
        this.parameter = parameter;
        this.rawSql = null;
        this.rawJdbc = false;
        this.durationMs = durationMs;
        this.rows = rows;
        this.error = error;
    }

    private SqlTrace(String rawSql, long durationMs, long rows, Throwable error) {
        this.statement = null;
        this.parameter = null;
        this.rawSql = rawSql;
        this.rawJdbc = true;
        this.durationMs = durationMs;
        this.rows = rows;
        this.error = error;
    }

    /**
     * 20261219-chenweihua 构造一条裸 JDBC（JdbcTemplate / 原生 JDBC）执行轨迹。
     *
     * @param sql        实际执行的 SQL 文本（可能为 null，例如无 SQL 参数的 Statement 批处理）
     * @param durationMs 执行耗时（毫秒）
     * @param rows       影响/返回行数，未知为 -1
     * @param error      执行异常，正常为 null
     */
    public static SqlTrace raw(String sql, long durationMs, long rows, Throwable error) {
        return new SqlTrace(sql, durationMs, rows, error);
    }

    /** mapper 语句 id（namespace.method，如 org.flowengine...Mapper.selectPage）；裸 JDBC 为 jdbc:首词 */
    public String mapperId() {
        if (rawJdbc) {
            return rawMapperId();
        }
        return statement == null ? "unknown" : statement.getId();
    }

    /** 20261219-chenweihua 裸 JDBC 轨迹的可辨识标识：jdbc 或 jdbc:SELECT / jdbc:UPDATE 等 */
    private String rawMapperId() {
        if (rawSql == null) {
            return RAW_MAPPER_PREFIX;
        }
        String normalized = rawSql.replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty()) {
            return RAW_MAPPER_PREFIX;
        }
        int space = normalized.indexOf(' ');
        String verb = space < 0 ? normalized : normalized.substring(0, space);
        if (verb.length() > MAX_RAW_VERB_LENGTH) {
            verb = verb.substring(0, MAX_RAW_VERB_LENGTH);
        }
        return RAW_MAPPER_PREFIX + ":" + verb.toUpperCase(Locale.ROOT);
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
        // 20261219-chenweihua 裸 JDBC 通道：直接返回代理上报的 SQL，沿用同样的归一化与截断规则
        if (rawJdbc) {
            return normalizeSql(rawSql);
        }
        if (statement == null) {
            return null;
        }
        try {
            BoundSql boundSql = statement.getBoundSql(parameter);
            String sql = boundSql == null ? null : boundSql.getSql();
            return normalizeSql(sql);
        } catch (Exception e) {
            log.debug("[慢SQL] 解析 SQL 文本失败: {}", e.getMessage());
            return null;
        }
    }

    /** 20261219-chenweihua 空白归一化 + 超长截断（MyBatis 与裸 JDBC 共用同一口径） */
    private static String normalizeSql(String sql) {
        if (sql == null) {
            return null;
        }
        String normalized = sql.replaceAll("\\s+", " ").trim();
        return normalized.length() > MAX_SQL_LENGTH ? normalized.substring(0, MAX_SQL_LENGTH) + "...[截断]" : normalized;
    }
}
