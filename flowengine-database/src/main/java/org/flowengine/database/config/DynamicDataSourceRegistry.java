package org.flowengine.database.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 动态数据源注册器
 *
 * <p>用于动态创建和管理多个数据库连接的数据源。
 * 每个配置的数据库连接都会有独立的数据源实例。
 *
 * @author 陈伟华
 */
@Slf4j
@Component
public class DynamicDataSourceRegistry {

    /**
     * 数据源缓存
     * Key: 数据源标识 (格式: db_conn_{connectionId})
     */
    private final Map<String, DataSource> dataSourceCache = new ConcurrentHashMap<>();

    /**
     * 获取或创建数据源
     *
     * @param key           数据源标识
     * @param jdbcUrl       JDBC URL
     * @param username      用户名
     * @param password      密码
     * @param driverClassName 驱动类名
     * @param maxPoolSize   最大连接池大小
     * @param connectionTimeout 连接超时时间(毫秒)
     * @param queryTimeout  查询超时时间(毫秒)
     * @return 数据源
     */
    public DataSource getOrCreateDataSource(String key, String jdbcUrl, String username, String password,
                                           String driverClassName, int maxPoolSize,
                                           long connectionTimeout, long queryTimeout) {
        return dataSourceCache.computeIfAbsent(key, k -> {
            log.info("创建新的数据源: {}, URL: {}", key, maskPassword(jdbcUrl));
            return createDataSource(jdbcUrl, username, password, driverClassName,
                    maxPoolSize, connectionTimeout, queryTimeout);
        });
    }

    /**
     * 获取已存在的数据源
     *
     * @param key 数据源标识
     * @return 数据源，不存在返回null
     */
    public DataSource getDataSource(String key) {
        return dataSourceCache.get(key);
    }

    /**
     * 检查数据源是否存在
     *
     * @param key 数据源标识
     * @return 是否存在
     */
    public boolean hasDataSource(String key) {
        return dataSourceCache.containsKey(key);
    }

    /**
     * 移除数据源
     *
     * @param key 数据源标识
     */
    public void removeDataSource(String key) {
        DataSource ds = dataSourceCache.remove(key);
        if (ds instanceof HikariDataSource hikariDs) {
            log.info("关闭数据源: {}", key);
            hikariDs.close();
        }
    }

    /**
     * 20261014-chenweihua: 数据源标识的**唯一**构造入口（FE5.4）。
     *
     * <p>此前 {@code "db_conn_" + connectionId} 这行拼接散落在 5 个类里
     * （SqlEditor / TableObject / TableData / CsvImport / StreamingExport），
     * 而 {@link #removeDataSource(String)} 全项目零调用 ——
     * 「key 怎么拼」没有单一出处，拼接方与移除方各写一遍，就必然出现只拼不删
     * （删连接后旧连接池仍在 ⇒ 连接泄漏 + 改了连接信息不生效）。
     * 这里把格式收口到注册表自己（key 的语义本来就归它管），新增调用点一律走本方法。</p>
     *
     * @param connectionId 连接 ID
     * @return 数据源标识
     */
    public static String keyOf(long connectionId) {
        return "db_conn_" + connectionId;
    }

    /**
     * 关闭并清理所有数据源
     */
    public void closeAll() {
        log.info("关闭所有数据源，当前数量: {}", dataSourceCache.size());
        dataSourceCache.forEach((key, ds) -> {
            if (ds instanceof HikariDataSource hikariDs) {
                hikariDs.close();
            }
        });
        dataSourceCache.clear();
    }

    /**
     * 获取数据源数量
     *
     * @return 数据源数量
     */
    public int getDataSourceCount() {
        return dataSourceCache.size();
    }

    /**
     * 获取所有数据源标识
     *
     * @return 数据源标识列表
     */
    public java.util.Set<String> getAllKeys() {
        return new java.util.HashSet<>(dataSourceCache.keySet());
    }

    /**
     * 20261013-chenweihua: 获取单个连接池的健康指标（F7.4）。
     *
     * <p>数据来源是 {@link com.zaxxer.hikari.HikariDataSource#getHikariPoolMXBean()}，
     * 也就是 Hikari 自己统计的运行时状态 ——
     * 与「查 pg_stat_activity 数连接数」不同，前者能看到<b>连接池是否已经打满</b>
     * （等待队列长度），后者只能看到数据库那边有多少会话，看不到「应用在排队等连接」。</p>
     *
     * @param key 数据源标识（db_conn_{connectionId}）
     * @return 指标 Map；数据源不存在时返回带 error 的 Map
     *（不抛异常 —— 列表页不该因某一个连接失败就整页报错）
     */
    public Map<String, Object> getPoolMetrics(String key) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        DataSource ds = dataSourceCache.get(key);
        if (ds == null) {
            metrics.put("key", key);
            metrics.put("available", false);
            metrics.put("error", "连接池尚未创建（该连接从未被使用过）");
            return metrics;
        }
        metrics.put("key", key);
        metrics.put("available", true);

        if (!(ds instanceof HikariDataSource hikariDs)) {
            metrics.put("driver", ds.getClass().getSimpleName());
            return metrics;
        }

        metrics.put("driver", "HikariCP");
        HikariPoolMXBean mxBean = hikariDs.getHikariPoolMXBean();
        if (mxBean == null) {
            metrics.put("error", "HikariPool 尚未启动（minimumIdle 还没建立连接）");
            return metrics;
        }

        // 🔴 这几个值是 Hikari 的权威口径，直接取，不自己推算
        metrics.put("activeConnections", mxBean.getActiveConnections());
        metrics.put("idleConnections", mxBean.getIdleConnections());
        metrics.put("totalConnections", mxBean.getTotalConnections());
        metrics.put("threadsAwaitingConnection", mxBean.getThreadsAwaitingConnection());
        metrics.put("maxPoolSize", hikariDs.getMaximumPoolSize());
        metrics.put("minimumIdle", hikariDs.getMinimumIdle());

        // 🔴 空闲数为 0 且有人在排队 ⇒ 连接池已打满，后续请求会超时。
        //    这是最值得告警的组合，单独给布尔值方便前端直接标红。
        boolean saturated = mxBean.getThreadsAwaitingConnection() > 0
                && mxBean.getIdleConnections() == 0;
        metrics.put("saturated", saturated);
        if (saturated) {
            log.warn("[连接池告警] {} 已打满：活跃 {}/{}，等待线程 {} 个",
                    key, mxBean.getActiveConnections(), hikariDs.getMaximumPoolSize(),
                    mxBean.getThreadsAwaitingConnection());
        }
        return metrics;
    }

    /**
     * 20261013-chenweihua: 获取全部连接池的健康指标（F7.4 列表页用）。
     *
     * @return 每个连接池一条指标记录
     */
    public List<Map<String, Object>> getAllPoolMetrics() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (String key : dataSourceCache.keySet()) {
            result.add(getPoolMetrics(key));
        }
        return result;
    }

    /**
     * 创建HikariCP数据源
     */
    private DataSource createDataSource(String jdbcUrl, String username, String password,
                                       String driverClassName, int maxPoolSize,
                                       long connectionTimeout, long queryTimeout) {
        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);

        if (driverClassName != null && !driverClassName.isBlank()) {
            config.setDriverClassName(driverClassName);
        }

        // 连接池配置
        config.setMaximumPoolSize(Math.max(1, maxPoolSize));
        config.setMinimumIdle(1);

        // 超时配置
        config.setConnectionTimeout(connectionTimeout > 0 ? connectionTimeout : 30000);
        config.setValidationTimeout(Math.min(queryTimeout > 0 ? queryTimeout : 30000, 10000));

        // 查询超时：通过 connection 属性的 statementTimeout 实现（HikariCP 3.x 已移除 setDefaultCommandTimeout）
        int commandTimeoutSec = (int) (queryTimeout > 0 ? queryTimeout / 1000 : 30);
        config.addDataSourceProperty("statementTimeout", String.valueOf(commandTimeoutSec * 1000));

        // 连接配置
        config.setAutoCommit(true);
        config.setConnectionTestQuery("SELECT 1");
        config.setConnectionInitSql(getInitSql(jdbcUrl));

        // 性能优化
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        config.addDataSourceProperty("useServerPrepStmts", "true");
        config.addDataSourceProperty("useLocalSessionState", "true");
        config.addDataSourceProperty("rewriteBatchedStatements", "true");
        config.addDataSourceProperty("cacheResultSetMetadata", "true");
        config.addDataSourceProperty("cacheServerConfiguration", "true");
        config.addDataSourceProperty("elideSetAutoCommits", "true");
        config.addDataSourceProperty("maintainTimeStats", "false");

        // 空闲超时
        config.setIdleTimeout(600000); // 10分钟

        // 最大生命周期
        config.setMaxLifetime(1800000); // 30分钟

        return new HikariDataSource(config);
    }

    /**
     * 根据数据库类型获取初始化SQL
     */
    private String getInitSql(String jdbcUrl) {
        if (jdbcUrl == null) {
            return null;
        }
        if (jdbcUrl.contains("postgresql") || jdbcUrl.contains("postgres")) {
            return "SELECT 1";
        } else if (jdbcUrl.contains("mysql")) {
            return "SELECT 1";
        } else if (jdbcUrl.contains("oracle")) {
            return "SELECT 1 FROM DUAL";
        } else if (jdbcUrl.contains("sqlserver") || jdbcUrl.contains("jtds")) {
            return "SELECT 1";
        }
        return null;
    }

    /**
     * 隐藏URL中的密码
     */
    private String maskPassword(String url) {
        if (url == null) {
            return null;
        }
        // 简单的密码隐藏处理
        return url.replaceAll("password=[^&]*", "password=***")
                .replaceAll("Password=[^&]*", "Password=***");
    }
}
