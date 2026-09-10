package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 文件管理模块查询性能分析配置
 * <p>
 * 高性能约束（JDK 25 + MyBatis Plus）：
 * - SQL监控：实时监控SQL执行性能
 * - 慢查询检测：自动检测和记录慢查询
 * - 性能统计：提供详细的性能统计指标
 * <p>
 * 配置开关：flowengine.filemanager.performance-analysis.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260910-新增：查询性能分析功能
 */
@Slf4j
@EnableScheduling
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.filemanager.performance-analysis", name = "enabled", havingValue = "true", matchIfMissing = false)
public class FilemanagerPerformanceAnalysisConfig {

    @Value("${flowengine.filemanager.performance-analysis.slow-query-threshold:1000}")
    private long slowQueryThreshold;

    @Value("${flowengine.filemanager.performance-analysis.max-sql-length:2000}")
    private int maxSqlLength;

    @Value("${flowengine.filemanager.performance-analysis.record-stack-trace:false}")
    private boolean recordStackTrace;

    @Bean("filemanagerPerformanceMonitor")
    public FilemanagerPerformanceMonitor filemanagerPerformanceMonitor() {
        return new FilemanagerPerformanceMonitor(slowQueryThreshold, maxSqlLength, recordStackTrace);
    }

    /**
     * 文件管理模块性能监控器
     */
    public static class FilemanagerPerformanceMonitor {

        private final long slowQueryThreshold;
        private final int maxSqlLength;
        private final boolean recordStackTrace;

        // 性能统计
        private final ConcurrentHashMap<String, SqlStats> sqlStatsMap = new ConcurrentHashMap<>();
        private final AtomicLong totalQueries = new AtomicLong(0);
        private final AtomicLong totalSlowQueries = new AtomicLong(0);
        private final AtomicLong totalExecutionTime = new AtomicLong(0);

        public FilemanagerPerformanceMonitor(long slowQueryThreshold, int maxSqlLength, boolean recordStackTrace) {
            this.slowQueryThreshold = slowQueryThreshold;
            this.maxSqlLength = maxSqlLength;
            this.recordStackTrace = recordStackTrace;
            log.info("[Filemanager] 性能监控器初始化完成: slowQueryThreshold={}ms, maxSqlLength={}", 
                slowQueryThreshold, maxSqlLength);
        }

        /**
         * 记录SQL执行
         * @param sql SQL语句
         * @param executionTime 执行时间（毫秒）
         * @param rowCount 影响行数
         */
        public void recordSqlExecution(String sql, long executionTime, int rowCount) {
            totalQueries.incrementAndGet();
            totalExecutionTime.addAndGet(executionTime);

            // 生成SQL指纹（去除参数化差异）
            String sqlFingerprint = generateSqlFingerprint(sql);
            
            // 更新SQL统计
            SqlStats stats = sqlStatsMap.computeIfAbsent(sqlFingerprint, k -> new SqlStats(sqlFingerprint));
            stats.recordExecution(executionTime, rowCount);

            // 检测慢查询
            if (executionTime > slowQueryThreshold) {
                totalSlowQueries.incrementAndGet();
                stats.recordSlowQuery(executionTime);
                
                logSlowQuery(sql, executionTime, rowCount);
            }
        }

        /**
         * 生成SQL指纹
         * 去除参数值差异，保留SQL结构
         */
        private String generateSqlFingerprint(String sql) {
            if (sql == null || sql.isEmpty()) {
                return "empty";
            }

            // 简化处理：去除空白字符，统一大小写
            String normalized = sql.replaceAll("\\s+", " ").trim().toLowerCase();
            
            // 截断过长的SQL
            if (normalized.length() > maxSqlLength) {
                normalized = normalized.substring(0, maxSqlLength) + "...";
            }

            return normalized;
        }

        /**
         * 记录慢查询
         */
        private void logSlowQuery(String sql, long executionTime, int rowCount) {
            log.warn("[Filemanager] 慢查询检测: executionTime={}ms, rowCount={}, sql={}", 
                executionTime, rowCount, truncateSql(sql));

            if (recordStackTrace) {
                log.warn("[Filemanager] 慢查询调用栈:", new Exception("慢查询调用栈"));
            }
        }

        /**
         * 截断SQL语句
         */
        private String truncateSql(String sql) {
            if (sql == null) {
                return "null";
            }
            if (sql.length() > maxSqlLength) {
                return sql.substring(0, maxSqlLength) + "...";
            }
            return sql;
        }

        /**
         * 获取性能统计信息
         */
        public PerformanceStats getPerformanceStats() {
            PerformanceStats stats = new PerformanceStats();
            stats.setTotalQueries(totalQueries.get());
            stats.setTotalSlowQueries(totalSlowQueries.get());
            stats.setTotalExecutionTime(totalExecutionTime.get());
            stats.setAverageExecutionTime(totalQueries.get() == 0 ? 0 : 
                (double) totalExecutionTime.get() / totalQueries.get());
            stats.setSlowQueryRate(totalQueries.get() == 0 ? 0 : 
                (double) totalSlowQueries.get() / totalQueries.get());
            stats.setSqlStats(new java.util.ArrayList<>(sqlStatsMap.values()));
            stats.setSlowQueryThreshold(slowQueryThreshold);
            
            return stats;
        }

        /**
         * 获取慢查询列表
         */
        public java.util.List<SqlStats> getSlowQueries() {
            return sqlStatsMap.values().stream()
                .filter(stats -> stats.getAverageExecutionTime() > slowQueryThreshold)
                .sorted((a, b) -> Double.compare(b.getAverageExecutionTime(), a.getAverageExecutionTime()))
                .limit(100)
                .toList();
        }

        /**
         * 重置统计信息
         */
        public void resetStats() {
            totalQueries.set(0);
            totalSlowQueries.set(0);
            totalExecutionTime.set(0);
            sqlStatsMap.clear();
            log.info("[Filemanager] 性能统计信息已重置");
        }

        /**
         * 性能统计信息
         */
        public static class PerformanceStats {
            private long totalQueries;
            private long totalSlowQueries;
            private long totalExecutionTime;
            private double averageExecutionTime;
            private double slowQueryRate;
            private long slowQueryThreshold;
            private java.util.List<SqlStats> sqlStats;

            // getters and setters
            public long getTotalQueries() { return totalQueries; }
            public void setTotalQueries(long totalQueries) { this.totalQueries = totalQueries; }

            public long getTotalSlowQueries() { return totalSlowQueries; }
            public void setTotalSlowQueries(long totalSlowQueries) { this.totalSlowQueries = totalSlowQueries; }

            public long getTotalExecutionTime() { return totalExecutionTime; }
            public void setTotalExecutionTime(long totalExecutionTime) { this.totalExecutionTime = totalExecutionTime; }

            public double getAverageExecutionTime() { return averageExecutionTime; }
            public void setAverageExecutionTime(double averageExecutionTime) { this.averageExecutionTime = averageExecutionTime; }

            public double getSlowQueryRate() { return slowQueryRate; }
            public void setSlowQueryRate(double slowQueryRate) { this.slowQueryRate = slowQueryRate; }

            public long getSlowQueryThreshold() { return slowQueryThreshold; }
            public void setSlowQueryThreshold(long slowQueryThreshold) { this.slowQueryThreshold = slowQueryThreshold; }

            public java.util.List<SqlStats> getSqlStats() { return sqlStats; }
            public void setSqlStats(java.util.List<SqlStats> sqlStats) { this.sqlStats = sqlStats; }
        }

        /**
         * SQL统计信息
         */
        public static class SqlStats {
            private final String sqlFingerprint;
            private final AtomicLong executionCount = new AtomicLong(0);
            private final AtomicLong totalExecutionTime = new AtomicLong(0);
            private final AtomicLong totalRowCount = new AtomicLong(0);
            private final AtomicLong slowQueryCount = new AtomicLong(0);
            private volatile long minExecutionTime = Long.MAX_VALUE;
            private volatile long maxExecutionTime = 0;
            private volatile long lastExecutionTime = 0;

            public SqlStats(String sqlFingerprint) {
                this.sqlFingerprint = sqlFingerprint;
            }

            public void recordExecution(long executionTime, int rowCount) {
                executionCount.incrementAndGet();
                totalExecutionTime.addAndGet(executionTime);
                totalRowCount.addAndGet(rowCount);
                lastExecutionTime = executionTime;
                
                // 更新最小最大执行时间
                if (executionTime < minExecutionTime) {
                    minExecutionTime = executionTime;
                }
                if (executionTime > maxExecutionTime) {
                    maxExecutionTime = executionTime;
                }
            }

            public void recordSlowQuery(long executionTime) {
                slowQueryCount.incrementAndGet();
            }

            public double getAverageExecutionTime() {
                long count = executionCount.get();
                return count == 0 ? 0 : (double) totalExecutionTime.get() / count;
            }

            public double getAverageRowCount() {
                long count = executionCount.get();
                return count == 0 ? 0 : (double) totalRowCount.get() / count;
            }

            // getters
            public String getSqlFingerprint() { return sqlFingerprint; }
            public long getExecutionCount() { return executionCount.get(); }
            public long getTotalExecutionTime() { return totalExecutionTime.get(); }
            public long getTotalRowCount() { return totalRowCount.get(); }
            public long getSlowQueryCount() { return slowQueryCount.get(); }
            public long getMinExecutionTime() { return minExecutionTime == Long.MAX_VALUE ? 0 : minExecutionTime; }
            public long getMaxExecutionTime() { return maxExecutionTime; }
            public long getLastExecutionTime() { return lastExecutionTime; }
        }
    }
}