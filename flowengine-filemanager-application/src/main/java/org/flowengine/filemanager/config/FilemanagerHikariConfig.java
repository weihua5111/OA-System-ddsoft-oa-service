package org.flowengine.filemanager.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 文件管理模块 - 高性能HikariCP连接池配置
 * <p>
 * 高性能约束（JDK 25 + HikariCP 5.0+）：
 * - 独立连接池：文件管理模块使用专用连接池，避免与其他模块竞争
 * - 动态调整：根据业务负载动态调整连接池大小
 * - 监控指标：提供连接池监控指标，便于性能分析
 * <p>
 * 配置开关：flowengine.filemanager.hikari.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260910-优化：新增动态调整、监控增强功能
 */
@Slf4j
@EnableScheduling
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.filemanager.hikari", name = "enabled", havingValue = "true", matchIfMissing = false)
public class FilemanagerHikariConfig {

    @Value("${flowengine.filemanager.hikari.max-pool-size:200}")
    private int maxPoolSize;

    @Value("${flowengine.filemanager.hikari.min-idle:50}")
    private int minIdle;

    @Value("${flowengine.filemanager.hikari.dynamic-adjustment.enabled:true}")
    private boolean dynamicAdjustmentEnabled;

    @Value("${flowengine.filemanager.hikari.dynamic-adjustment.scale-up-threshold:0.8}")
    private double scaleUpThreshold;

    @Value("${flowengine.filemanager.hikari.dynamic-adjustment.scale-down-threshold:0.3}")
    private double scaleDownThreshold;

    @Value("${flowengine.filemanager.hikari.dynamic-adjustment.adjustment-interval:30000}")
    private long adjustmentInterval;

    private HikariDataSource filemanagerDataSource;
    private final AtomicInteger adjustmentCount = new AtomicInteger(0);

    /**
     * 文件管理模块专用数据源
     * <p>
     * 配置特点：
     * - 连接池大小：基于文件管理业务特点优化（大文件上传、下载较多）
     * - 连接超时：短超时避免线程阻塞
     * - 泄漏检测：检测连接泄漏，及时回收资源
     * - 动态调整：根据负载自动调整连接池大小
     */
    @Bean("filemanagerDataSource")
    @Primary
    public DataSource filemanagerDataSource() {
        HikariConfig config = new HikariConfig();

        // 基础配置
        config.setPoolName("FilemanagerHikariCP");
        config.setConnectionTimeout(5000); // 5秒连接超时
        config.setValidationTimeout(2000); // 2秒校验超时
        config.setIdleTimeout(600000); // 10分钟空闲超时
        config.setMaxLifetime(1800000); // 30分钟最大生命周期
        config.setKeepaliveTime(30000); // 30秒保活
        config.setLeakDetectionThreshold(60000); // 60秒泄漏检测

        // 连接池大小配置（根据文件管理业务特点优化）
        config.setMaximumPoolSize(maxPoolSize); // 最大连接数（大文件上传下载需要更多连接）
        config.setMinimumIdle(minIdle); // 最小空闲连接（预热连接池）

        // 连接测试配置
        config.setConnectionTestQuery("SELECT 1");
        config.setConnectionInitSql("SET TIME ZONE 'UTC'");
        // HikariCP 默认已包含连接测试，无需额外配置setTestOnBorrow等方法

        // 性能优化配置
        config.addDataSourceProperty("cachePrepStmts", "true"); // 缓存PreparedStatement
        config.addDataSourceProperty("prepStmtCacheSize", "250"); // PreparedStatement缓存大小
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048"); // 缓存SQL最大长度
        config.addDataSourceProperty("useServerPrepStmts", "true"); // 使用服务端PreparedStatement
        config.addDataSourceProperty("useLocalSessionState", "true"); // 使用本地会话状态
        config.addDataSourceProperty("rewriteBatchedStatements", "true"); // 重写批量语句
        config.addDataSourceProperty("cacheResultSetMetadata", "true"); // 缓存结果集元数据
        config.addDataSourceProperty("cacheServerConfiguration", "true"); // 缓存服务器配置
        config.addDataSourceProperty("elideSetAutoCommits", "true"); // 自动提交优化
        config.addDataSourceProperty("maintainTimeStats", "false"); // 关闭时间统计（性能优化）

        // 监控配置
        config.setMetricRegistry(null); // 使用默认监控注册中心

        filemanagerDataSource = new HikariDataSource(config);

        log.info("[Filemanager] 文件管理模块专用连接池初始化完成: maxPoolSize={}, minIdle={}, dynamicAdjustment={}",
            config.getMaximumPoolSize(), config.getMinimumIdle(), dynamicAdjustmentEnabled);

        return filemanagerDataSource;
    }

    /**
     * 动态调整连接池大小
     * 每30秒检查一次连接池使用率，自动扩容或缩容
     */
    @Scheduled(fixedDelayString = "${flowengine.filemanager.hikari.dynamic-adjustment.adjustment-interval:30000}")
    public void dynamicAdjustPoolSize() {
        if (!dynamicAdjustmentEnabled || filemanagerDataSource == null) {
            return;
        }

        try {
            HikariPoolMXBean poolBean = filemanagerDataSource.getHikariPoolMXBean();
            if (poolBean == null) {
                log.warn("[Filemanager] 无法获取连接池MXBean，跳过动态调整");
                return;
            }

            int activeConnections = poolBean.getActiveConnections();
            int totalConnections = poolBean.getTotalConnections();
            int maxConnections = poolBean.getTotalConnections(); // HikariCP使用getTotalConnections()获取最大连接数
            int idleConnections = poolBean.getIdleConnections();

            // 从HikariConfig获取配置的最大和最小连接数
            int configuredMax = filemanagerDataSource.getMaximumPoolSize();
            int configuredMin = filemanagerDataSource.getMinimumIdle();

            // 防止除零错误
            if (configuredMax == 0) {
                log.warn("[Filemanager] 连接池最大连接数为0，跳过动态调整");
                return;
            }

            double usageRatio = (double) activeConnections / configuredMax;

            // 扩容判断：使用率超过阈值且未达到最大值
            if (usageRatio > scaleUpThreshold && totalConnections < configuredMax) {
                int newSize = Math.min(totalConnections + 10, configuredMax);
                filemanagerDataSource.setMaximumPoolSize(newSize);
                filemanagerDataSource.setMinimumIdle(Math.max(minIdle, newSize / 4));
                adjustmentCount.incrementAndGet();
                log.info("[Filemanager] 连接池扩容: {} -> {}, 使用率={}", totalConnections, newSize, String.format("%.2f%%", usageRatio * 100));
            }
            // 缩容判断：使用率低于阈值且高于最小值
            else if (usageRatio < scaleDownThreshold && totalConnections > configuredMin) {
                int newSize = Math.max(totalConnections - 5, configuredMin);
                filemanagerDataSource.setMaximumPoolSize(newSize);
                filemanagerDataSource.setMinimumIdle(Math.max(minIdle, newSize / 4));
                adjustmentCount.incrementAndGet();
                log.info("[Filemanager] 连接池缩容: {} -> {}, 使用率={}", totalConnections, newSize, String.format("%.2f%%", usageRatio * 100));
            }

        } catch (Exception e) {
            log.error("[Filemanager] 动态调整连接池大小失败", e);
        }
    }

    /**
     * 文件管理模块连接池监控配置
     * <p>
     * 提供连接池健康检查指标
     */
    @Bean("filemanagerPoolHealthIndicator")
    public FilemanagerPoolHealthIndicator filemanagerPoolHealthIndicator(DataSource dataSource) {
        if (dataSource instanceof HikariDataSource) {
            return new FilemanagerPoolHealthIndicator((HikariDataSource) dataSource);
        }
        return null;
    }

    /**
     * 文件管理模块连接池健康检查指示器
     */
    public static class FilemanagerPoolHealthIndicator {
        private final HikariDataSource dataSource;

        public FilemanagerPoolHealthIndicator(HikariDataSource dataSource) {
            this.dataSource = dataSource;
        }

        public HealthCheckResult checkHealth() {
            HikariPoolMXBean poolBean = dataSource.getHikariPoolMXBean();

            HealthCheckResult result = new HealthCheckResult();
            result.setActiveConnections(poolBean.getActiveConnections());
            result.setIdleConnections(poolBean.getIdleConnections());
            result.setTotalConnections(poolBean.getTotalConnections());
            result.setThreadsAwaitingConnection(poolBean.getThreadsAwaitingConnection());
            result.setMaxConnections(dataSource.getMaximumPoolSize()); // 从DataSource获取配置的最大连接数
            result.setMinConnections(dataSource.getMinimumIdle()); // 从DataSource获取配置的最小连接数

            // 计算健康状态
            double usageRatio = (double) poolBean.getActiveConnections() / dataSource.getMaximumPoolSize();
            if (usageRatio > 0.9) {
                result.setStatus("CRITICAL");
                result.setMessage("连接池使用率过高，建议扩容");
            } else if (usageRatio > 0.8) {
                result.setStatus("WARNING");
                result.setMessage("连接池使用率较高，关注负载");
            } else {
                result.setStatus("HEALTHY");
                result.setMessage("连接池状态正常");
            }

            return result;
        }
    }

    /**
     * 连接池健康检查结果
     */
    public static class HealthCheckResult {
        private int activeConnections;
        private int idleConnections;
        private int totalConnections;
        private int threadsAwaitingConnection;
        private int maxConnections;
        private int minConnections;
        private String status;
        private String message;

        // getters and setters
        public int getActiveConnections() { return activeConnections; }
        public void setActiveConnections(int activeConnections) { this.activeConnections = activeConnections; }

        public int getIdleConnections() { return idleConnections; }
        public void setIdleConnections(int idleConnections) { this.idleConnections = idleConnections; }

        public int getTotalConnections() { return totalConnections; }
        public void setTotalConnections(int totalConnections) { this.totalConnections = totalConnections; }

        public int getThreadsAwaitingConnection() { return threadsAwaitingConnection; }
        public void setThreadsAwaitingConnection(int threadsAwaitingConnection) { this.threadsAwaitingConnection = threadsAwaitingConnection; }

        public int getMaxConnections() { return maxConnections; }
        public void setMaxConnections(int maxConnections) { this.maxConnections = maxConnections; }

        public int getMinConnections() { return minConnections; }
        public void setMinConnections(int minConnections) { this.minConnections = minConnections; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}