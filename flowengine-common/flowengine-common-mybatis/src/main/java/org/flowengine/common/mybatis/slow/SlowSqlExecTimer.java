package org.flowengine.common.mybatis.slow;

/**
 * 当前线程最近一次 JDBC 语句执行的纯耗时（毫秒）。
 *
 * <p>20261118-chenweihua：慢 SQL 原先记的是 MyBatis {@code Executor#query} 的总耗时，
 * 里面混入了「等连接池连接 / 参数绑定 / 线程被调度走」的时间。实测多张只有 0~8 行的表
 * 也能记出 500~1400ms，但同一条 SQL 的 {@code EXPLAIN ANALYZE} 只有 0.5ms——
 * 这种记录会把真正的慢查询淹没，也会误导人去做无意义的加索引。
 *
 * <p>因此由 {@link SlowSqlStatementInterceptor} 在 StatementHandler 层单独计时，
 * {@link SlowSqlInterceptor} 优先取这个值；取不到（例如一级缓存命中、根本没有执行语句）
 * 才回退到 Executor 总耗时。
 */
public final class SlowSqlExecTimer {

    private static final ThreadLocal<Long> LAST_EXEC_MS = new ThreadLocal<>();

    private SlowSqlExecTimer() {
    }

    /** StatementHandler 执行结束时写入；若发生嵌套，保留最内层（真正执行语句的那次） */
    static void record(long execMs) {
        LAST_EXEC_MS.set(execMs);
    }

    /** 取走并清理，避免线程复用把上一次的耗时带给下一次 SQL */
    public static long take() {
        Long value = LAST_EXEC_MS.get();
        LAST_EXEC_MS.remove();
        return value == null ? -1L : value;
    }

    /** 进入 Executor 拦截器时先清掉上一轮残留 */
    public static void clear() {
        LAST_EXEC_MS.remove();
    }
}
