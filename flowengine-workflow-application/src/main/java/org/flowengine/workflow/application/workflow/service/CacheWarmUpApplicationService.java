package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 缓存预热应用服务
 * 委托 HighPerformanceCacheService 执行 Redis key 触摸预热。
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheWarmUpApplicationService {

    private final HighPerformanceCacheService highPerformanceCacheService;

    /**
     * 执行缓存预热
     */
    public Map<String, Object> warmUp() {
        log.info("执行缓存预热");
        try {
            CompletableFuture<Map<String, Object>> future = highPerformanceCacheService.warmupCache(
                    List.of("config", "definition", "category", "step", "form"));
            Map<String, Object> warmed = future.get();
            Map<String, Object> result = new HashMap<>(warmed != null ? warmed : Map.of());
            result.putIfAbsent("success", true);
            result.put("timestamp", System.currentTimeMillis());
            return result;
        } catch (Exception e) {
            log.error("缓存预热失败", e);
            Map<String, Object> result = new HashMap<>(4);
            result.put("success", false);
            result.put("message", e.getMessage());
            result.put("timestamp", System.currentTimeMillis());
            return result;
        }
    }

    /**
     * 刷新指定缓存：先清后计入状态
     */
    public Map<String, Object> refreshCache(String cacheName) {
        log.info("刷新缓存: cacheName={}", cacheName);
        Map<String, Object> clearResult = highPerformanceCacheService.clearCache(cacheName, null);
        Map<String, Object> result = new HashMap<>(clearResult != null ? clearResult : Map.of());
        result.put("cacheName", cacheName);
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    /**
     * 获取缓存状态
     */
    public Map<String, Object> getCacheStatus() {
        Map<String, Object> status = highPerformanceCacheService.getCacheStatus();
        status.put("timestamp", System.currentTimeMillis());
        return status;
    }
}
