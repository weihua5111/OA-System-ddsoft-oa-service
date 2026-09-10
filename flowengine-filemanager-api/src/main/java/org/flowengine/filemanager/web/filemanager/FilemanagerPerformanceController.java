package org.flowengine.filemanager.web.filemanager;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.config.FilemanagerCacheConsistencyConfig;
import org.flowengine.filemanager.config.FilemanagerHikariConfig;
import org.flowengine.filemanager.config.FilemanagerPerformanceAnalysisConfig;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 文件管理模块性能监控接口
 * <p>
 * 提供性能监控数据查询接口
 *
 * @author 陈伟华
 * @note 20260910-新增：性能监控接口
 */
@RestController
@RequestMapping("/fe/filemanager/performance")
@RequiredArgsConstructor
public class FilemanagerPerformanceController {

    private final FilemanagerHikariConfig.FilemanagerPoolHealthIndicator poolHealthIndicator;
    private final FilemanagerCacheConsistencyConfig.FilemanagerCacheConsistencyManager cacheConsistencyManager;
    private final FilemanagerPerformanceAnalysisConfig.FilemanagerPerformanceMonitor performanceMonitor;

    /**
     * 获取连接池健康状态
     */
    @GetMapping("/pool-health")
    public R<FilemanagerHikariConfig.HealthCheckResult> getPoolHealth() {
        if (poolHealthIndicator == null) {
            return R.fail("连接池监控未启用");
        }
        return R.ok(poolHealthIndicator.checkHealth());
    }

    /**
     * 获取缓存统计信息
     */
    @GetMapping("/cache-stats")
    public R<Map<String, Object>> getCacheStats() {
        if (cacheConsistencyManager == null) {
            return R.fail("缓存一致性管理未启用");
        }
        return R.ok(cacheConsistencyManager.getCacheStats());
    }

    /**
     * 获取SQL性能统计
     */
    @GetMapping("/sql-stats")
    public R<FilemanagerPerformanceAnalysisConfig.FilemanagerPerformanceMonitor.PerformanceStats> getSqlStats() {
        if (performanceMonitor == null) {
            return R.fail("性能分析未启用");
        }
        return R.ok(performanceMonitor.getPerformanceStats());
    }

    /**
     * 获取慢查询列表
     */
    @GetMapping("/slow-queries")
    public R<java.util.List<FilemanagerPerformanceAnalysisConfig.FilemanagerPerformanceMonitor.SqlStats>> getSlowQueries() {
        if (performanceMonitor == null) {
            return R.fail("性能分析未启用");
        }
        return R.ok(performanceMonitor.getSlowQueries());
    }

    /**
     * 重置性能统计
     */
    @GetMapping("/reset-stats")
    public R<String> resetStats() {
        if (performanceMonitor == null) {
            return R.fail("性能分析未启用");
        }
        performanceMonitor.resetStats();
        return R.ok("性能统计已重置");
    }

    /**
     * 获取综合性能报告
     */
    @GetMapping("/report")
    public R<Map<String, Object>> getPerformanceReport() {
        Map<String, Object> report = new java.util.HashMap<>();

        // 连接池状态
        if (poolHealthIndicator != null) {
            report.put("poolHealth", poolHealthIndicator.checkHealth());
        }

        // 缓存状态
        if (cacheConsistencyManager != null) {
            report.put("cacheStats", cacheConsistencyManager.getCacheStats());
        }

        // SQL性能
        if (performanceMonitor != null) {
            report.put("sqlStats", performanceMonitor.getPerformanceStats());
            report.put("slowQueries", performanceMonitor.getSlowQueries());
        }

        report.put("timestamp", System.currentTimeMillis());
        return R.ok(report);
    }
}