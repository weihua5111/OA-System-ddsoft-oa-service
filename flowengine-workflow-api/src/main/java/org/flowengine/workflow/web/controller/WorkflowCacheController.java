package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.HighPerformanceCacheService;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 高性能缓存管理控制器
 * 支持高并发(3000+ TPS)的轻量级缓存管理接口
 *
 * 设计原则:
 * 1. 分级缓存 - 本地缓存 + Redis分布式缓存
 * 2. 批量操作 - 支持批量清除和预热
 * 3. 命中率统计 - 实时统计缓存命中率
 * 4. 异步预热 - 后台异步预热缓存
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/cache")
@Tag(name = "缓存管理", description = "高性能缓存管理接口 - 支持3000+TPS")
public class WorkflowCacheController {

    private final HighPerformanceCacheService cacheService;

    /**
     * 获取缓存状态
     * 对应 flowsvc 的 /cache/status
     */
    @GetMapping("/status")
    @Operation(summary = "缓存状态", description = "获取缓存状态和统计信息")
    public R<Map<String, Object>> getCacheStatus() {
        log.debug("获取缓存状态");
        return R.ok(cacheService.getCacheStatus());
    }

    /**
     * 清除缓存
     * 对应 flowsvc 的 /cache/clear
     *
     * @param type 缓存类型: config, definition, category, step, form
     * @param key 可选,指定缓存key,不指定则清除所有该类型缓存
     */
    @PostMapping("/clear")
    @Operation(summary = "清除缓存", description = "清除指定类型的缓存")
    public R<Map<String, Object>> clearCache(
            @Parameter(description = "缓存类型") @RequestParam String type,
            @Parameter(description = "缓存Key") @RequestParam(required = false) String key) {
        // 20261017-R2B(R2-049)：清缓存属运维管理操作，system:cache:manage 未注册，内联管理员守卫
        assertCacheManageAdmin();
        log.info("清除缓存请求: type={}, key={}", type, key);
        return R.ok(cacheService.clearCache(type, key));
    }

    /**
     * 批量清除缓存
     */
    @PostMapping("/clear/batch")
    @Operation(summary = "批量清除缓存", description = "批量清除多种类型的缓存")
    public R<Map<String, Object>> clearBatchCache(
            @Parameter(description = "缓存类型列表") @RequestParam List<String> types) {
        // 20261017-R2B(R2-049)：批量清缓存属运维管理操作，内联管理员守卫
        assertCacheManageAdmin();
        log.info("批量清除缓存请求: types={}", types);

        long totalCleared = 0;
        for (String type : types) {
            Map<String, Object> result = cacheService.clearCache(type, null);
            if (Boolean.TRUE.equals(result.get("success"))) {
                totalCleared += (Long) result.getOrDefault("clearedCount", 0L);
            }
        }

        return R.ok(Map.of(
                "success", true,
                "message", "成功清除 " + totalCleared + " 个缓存项",
                "clearedCount", totalCleared
        ));
    }

    /**
     * 缓存预热(异步)
     * 对应 flowsvc 的 /cache/warmup
     */
    @PostMapping("/warmup")
    @Operation(summary = "缓存预热", description = "异步预热缓存 - 不阻塞HTTP请求")
    public R<CompletableFuture<Map<String, Object>>> warmupCache(
            @Parameter(description = "预热的缓存类型") @RequestParam List<String> types) {
        // 20261017-R2B(R2-049)：缓存预热属运维管理操作，内联管理员守卫
        assertCacheManageAdmin();
        log.info("缓存预热请求: types={}", types);
        return R.ok(cacheService.warmupCache(types));
    }

    /**
     * 重置缓存统计
     */
    @PostMapping("/reset")
    @Operation(summary = "重置统计", description = "重置缓存命中率统计")
    public R<String> resetStats() {
        // 20261017-R2B(R2-049)：重置缓存统计属运维管理操作，内联管理员守卫
        assertCacheManageAdmin();
        log.info("重置缓存统计");
        cacheService.resetStats();
        return new R<>(R.SUCCESS_CODE, "重置成功", "重置成功");
    }

    /**
     * 20261017-R2B(R2-049)：缓存管理运维动作，system:cache:manage 未注册，内联管理员守卫。
     */
    private void assertCacheManageAdmin() {
        if (!SecurityUtils.isAdmin()) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(403, "无权限执行缓存管理操作，请联系管理员");
        }
    }
}
