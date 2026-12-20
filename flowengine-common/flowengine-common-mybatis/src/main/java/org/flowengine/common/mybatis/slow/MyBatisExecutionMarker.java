package org.flowengine.common.mybatis.slow;

/**
 * 20261219-chenweihua：标记「当前线程正处在 MyBatis Executor 调用内部」。
 *
 * <p>存在的唯一原因：开启裸 JDBC 采集（{@code flowengine.slow-log.jdbc.enabled=true}）后，
 * 同一条 SQL 会同时经过两条链——
 * <ul>
 *   <li>MyBatis Executor 层的 {@link SlowSqlInterceptor}（带 mapper 语句 id 与结果行数）；</li>
 *   <li>DataSource 层的 {@link SlowSqlJdbcDataSourceProxy}（只有裸 SQL 文本）。</li>
 * </ul>
 * 不做区分的话，同一条 SQL 会被上报两次：请求记录的 sql_count 翻倍、sql_ms 翻倍，
 * 还会多出一条 mapperId 为 {@code jdbc:SELECT} 的重复记录。
 *
 * <p>因此由 {@code SlowSqlInterceptor} 在 {@code proceed()} 前后打点，
 * JDBC 代理看到标记就放行不采集——MyBatis 路径已经提供了更精确的信息。
 *
 * <p>用深度计数而不是布尔值：嵌套 Executor 调用（子查询、拦截器链重入）不能被提前清除。
 */
public final class MyBatisExecutionMarker {

    private static final ThreadLocal<Integer> DEPTH = new ThreadLocal<>();

    private MyBatisExecutionMarker() {
    }

    /** 进入 MyBatis 执行区间（可重入）。 */
    public static void enter() {
        Integer current = DEPTH.get();
        DEPTH.set(current == null ? 1 : current + 1);
    }

    /** 退出 MyBatis 执行区间；计数归零时摘掉 ThreadLocal，避免线程池复用残留。 */
    public static void exit() {
        Integer current = DEPTH.get();
        if (current == null) {
            return;
        }
        if (current <= 1) {
            DEPTH.remove();
        } else {
            DEPTH.set(current - 1);
        }
    }

    /** 当前线程是否处在 MyBatis 执行区间内。 */
    public static boolean isInside() {
        Integer current = DEPTH.get();
        return current != null && current > 0;
    }
}
