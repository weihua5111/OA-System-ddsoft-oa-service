package org.flowengine.database.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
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
