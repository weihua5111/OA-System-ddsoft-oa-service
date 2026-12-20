package org.flowengine.common.mybatis.slow;

import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 20261219-chenweihua 裸 JDBC 慢 SQL 采集代理（JdbcTemplate 直查 / 原生 JDBC）。
 *
 * <p>：挂在 {@link DataSource} 上，逐层代理 Connection / Statement / PreparedStatement，
 * 只拦截 {@code execute*} 计时并上报 {@link SqlTrace#raw(String, long, long, Throwable)}，
 * 其余方法（{@code unwrap}、{@code isWrapperFor}、{@code close}、参数绑定等）全部原样委托。
 *
 * <p><b>零成本短路</b>：与 {@code SlowSqlInterceptor} 同口径——采集实现未注册（holder 为 null）
 * 或 {@code enabled()==false} 时直接调用原方法，不做计时。
 *
 * <p><b>防自采集 / 防递归</b>：
 * <ul>
 *   <li>慢日志落库线程 {@code slow-log-writer} 上执行的 SQL 不采集；</li>
 *   <li>{@code INSERT INTO sys_slow_log} / {@code INSERT INTO sys_slow_page} 开头的写入不采集；</li>
 *   <li>线程级重入保护：一次执行（含其后的 {@code record} 回调）期间再次进入代理时直接放行，
 *       既避免代理嵌套重复计时，也保证记录动作本身不会触发新的 SQL 采集；</li>
 *   <li>{@code SlowLogQueryService} / {@code SystemMetricController} 对外发起的只读查询不在排除范围内，
 *       照常计时上报。</li>
 * </ul>
 */
@Slf4j
public final class SlowSqlJdbcDataSourceProxy {

    /** 慢日志落库线程名（见 SlowLogWriter），该线程执行的 SQL 一律不采集，避免自采集循环 */
    static final String SLOW_LOG_WRITER_THREAD = "slow-log-writer";

    /** 慢日志自身表写入前缀（空白归一化 + 大写后比对） */
    private static final String INSERT_SLOW_LOG_PREFIX = "INSERT INTO SYS_SLOW_LOG";
    private static final String INSERT_SLOW_PAGE_PREFIX = "INSERT INTO SYS_SLOW_PAGE";

    /** 只截 SQL 头部判断是否为监控表写入，避免每次执行都对整条长 SQL 做归一化 */
    private static final int SQL_HEAD_LENGTH = 64;

    /** 线程级重入保护：处于采集窗口（执行+上报）时，后续进入代理的 JDBC 调用不再重复计时/记录 */
    private static final ThreadLocal<Boolean> IN_JDBC_CALL = new ThreadLocal<>();

    private SlowSqlJdbcDataSourceProxy() {
    }

    /** 20261219-chenweihua 判断是否已挂上本代理（避免 BeanPostProcessor 重复包装） */
    public static boolean isWrapped(DataSource dataSource) {
        return dataSource != null
                && Proxy.isProxyClass(dataSource.getClass())
                && Proxy.getInvocationHandler(dataSource) instanceof DataSourceHandler;
    }

    /**
     * 20261219-chenweihua 包装 DataSource；createStatement 无 SQL 文本的语句在 execute(sql) 时取参，
     * prepareStatement / prepareCall 在创建时记下 SQL，execute* 无参重载使用该 SQL。
     */
    public static DataSource wrap(DataSource target) {
        if (target == null || isWrapped(target)) {
            return target;
        }
        ClassLoader classLoader = classLoaderOf(target);
        return (DataSource) Proxy.newProxyInstance(classLoader,
                interfacesOf(target, DataSource.class),
                new DataSourceHandler(target));
    }

    /** 20261219-chenweihua SQL 是否应当被采集（线程名 + 监控表写入过滤） */
    static boolean shouldRecord(String sql) {
        if (SLOW_LOG_WRITER_THREAD.equals(Thread.currentThread().getName())) {
            return false;
        }
        if (sql == null) {
            return true;
        }
        String stripped = sql.stripLeading();
        String head = stripped.substring(0, Math.min(stripped.length(), SQL_HEAD_LENGTH))
                .replaceAll("\\s+", " ")
                .trim()
                .toUpperCase(Locale.ROOT);
        return !head.startsWith(INSERT_SLOW_LOG_PREFIX) && !head.startsWith(INSERT_SLOW_PAGE_PREFIX);
    }

    private static Object wrapConnection(Connection connection) {
        if (connection == null || isConnectionWrapped(connection)) {
            return connection;
        }
        return Proxy.newProxyInstance(classLoaderOf(connection),
                interfacesOf(connection, Connection.class),
                new ConnectionHandler(connection));
    }

    private static Object wrapStatement(Statement statement, String preparedSql) {
        if (statement == null || isStatementWrapped(statement)) {
            return statement;
        }
        return Proxy.newProxyInstance(classLoaderOf(statement),
                interfacesOf(statement, Statement.class),
                new StatementHandler(statement, preparedSql));
    }

    private static boolean isConnectionWrapped(Connection connection) {
        return Proxy.isProxyClass(connection.getClass())
                && Proxy.getInvocationHandler(connection) instanceof ConnectionHandler;
    }

    private static boolean isStatementWrapped(Statement statement) {
        return Proxy.isProxyClass(statement.getClass())
                && Proxy.getInvocationHandler(statement) instanceof StatementHandler;
    }

    private static ClassLoader classLoaderOf(Object target) {
        ClassLoader loader = target.getClass().getClassLoader();
        return loader != null ? loader : SlowSqlJdbcDataSourceProxy.class.getClassLoader();
    }

    /** 收集目标对象的所有公开接口，保留原接口能力（如 PreparedStatement/CallableStatement 判定） */
    private static Class<?>[] interfacesOf(Object target, Class<?> required) {
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        interfaces.add(required);
        Class<?> clazz = target.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Class<?> itf : clazz.getInterfaces()) {
                collectInterface(itf, interfaces);
            }
            clazz = clazz.getSuperclass();
        }
        return interfaces.toArray(new Class<?>[0]);
    }

    private static void collectInterface(Class<?> itf, Set<Class<?>> out) {
        if (!itf.isInterface() || !Modifier.isPublic(itf.getModifiers()) || !out.add(itf)) {
            return;
        }
        for (Class<?> parent : itf.getInterfaces()) {
            collectInterface(parent, out);
        }
    }

    /** 反射调用原对象并拆掉 InvocationTargetException，保持业务侧看到的异常类型不变 */
    private static Object invokeTarget(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause() != null ? e.getCause() : e;
        }
    }

    /** 影响/返回行数：仅 Number 有意义，查询结果集等一律 -1 */
    private static long rowCount(Object result) {
        return result instanceof Number number ? number.longValue() : -1L;
    }

    /** 批处理影响行数：各条更新计数之和；出现 SUCCESS_NO_INFO/EXECUTE_FAILED 等负值时按未知(-1)上报 */
    private static long batchRowCount(Object result) {
        if (result instanceof int[] counts) {
            long sum = 0L;
            for (int count : counts) {
                if (count < 0) {
                    return -1L;
                }
                sum += count;
            }
            return sum;
        }
        if (result instanceof long[] counts) {
            long sum = 0L;
            for (long count : counts) {
                if (count < 0) {
                    return -1L;
                }
                sum += count;
            }
            return sum;
        }
        return -1L;
    }

    /** DataSource 代理：只拦截 getConnection 以包装 Connection，其余原样委托 */
    private static final class DataSourceHandler implements InvocationHandler {

        private final DataSource target;

        private DataSourceHandler(DataSource target) {
            this.target = target;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if ("getConnection".equals(method.getName())
                    && (args == null || args.length == 0 || (args.length == 2 && args[0] instanceof String))) {
                Object result = invokeTarget(target, method, args);
                return result instanceof Connection connection ? wrapConnection(connection) : result;
            }
            return invokeTarget(target, method, args);
        }
    }

    /** Connection 代理：拦截 prepareStatement / prepareCall / createStatement 以包装返回的 Statement */
    private static final class ConnectionHandler implements InvocationHandler {

        private final Connection target;

        private ConnectionHandler(Connection target) {
            this.target = target;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            boolean prepare = "prepareStatement".equals(name) || "prepareCall".equals(name);
            boolean create = "createStatement".equals(name);
            if ((prepare || create) && (args == null || args.length == 0 || args[0] instanceof String)) {
                Object result = invokeTarget(target, method, args);
                if (result instanceof Statement statement) {
                    String sql = prepare && args != null && args.length > 0 && args[0] instanceof String s ? s : null;
                    return wrapStatement(statement, sql);
                }
                return result;
            }
            return invokeTarget(target, method, args);
        }
    }

    /**
     * Statement / PreparedStatement / CallableStatement 公用代理：
     * 只拦截 execute*（含批处理）做计时上报，其余方法（绑定参数、结果读取、close 等）原样委托。
     */
    private static final class StatementHandler implements InvocationHandler {

        private final Statement target;
        private final String preparedSql;
        /** 非 PreparedStatement 场景下 addBatch(String) 记下的最近一条 SQL，供 executeBatch 上报 */
        private String lastBatchSql;

        private StatementHandler(Statement target, String preparedSql) {
            this.target = target;
            this.preparedSql = preparedSql;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if ("addBatch".equals(name) && args != null && args.length == 1 && args[0] instanceof String sql) {
                lastBatchSql = sql;
                return invokeTarget(target, method, args);
            }

            boolean batch = "executeBatch".equals(name) || "executeLargeBatch".equals(name);
            boolean execute = batch
                    || "execute".equals(name)
                    || "executeQuery".equals(name)
                    || "executeUpdate".equals(name)
                    || "executeLargeUpdate".equals(name);
            if (!execute) {
                return invokeTarget(target, method, args);
            }

            String sql;
            if (batch) {
                sql = preparedSql != null ? preparedSql : lastBatchSql;
            } else if (args != null && args.length > 0 && args[0] instanceof String argSql) {
                sql = argSql;
            } else {
                sql = preparedSql;
            }

            SlowSqlRecorder recorder = SlowSqlRecorderHolder.get();
            if (recorder == null || !recorder.enabled()
                    || Boolean.TRUE.equals(IN_JDBC_CALL.get())
                    // 20261219-chenweihua：MyBatis 链已经采过这条 SQL（带 mapper id 与行数，更精确），
                    // 这里放行，避免同一条 SQL 被两条链重复计数。
                    || MyBatisExecutionMarker.isInside()
                    || !shouldRecord(sql)) {
                return invokeTarget(target, method, args);
            }

            IN_JDBC_CALL.set(Boolean.TRUE);
            long startNanos = System.nanoTime();
            Throwable error = null;
            Object result = null;
            try {
                result = invokeTarget(target, method, args);
                return result;
            } catch (Throwable t) {
                error = t;
                throw t;
            } finally {
                try {
                    long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
                    long rows = batch ? batchRowCount(result) : rowCount(result);
                    // 无论快慢都如实上报：是否落库/是否超阈值由 recorder 侧决定
                    recorder.record(SqlTrace.raw(sql, durationMs, rows, error));
                } catch (Throwable recordError) {
                    // 采集属旁路观测，任何异常都不能影响业务 SQL 的返回/异常
                    log.debug("[慢SQL] 裸 JDBC 轨迹上报失败（不影响业务）: {}", recordError.getMessage());
                } finally {
                    IN_JDBC_CALL.remove();
                }
            }
        }
    }
}
