package org.flowengine.admin.application.service;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.SsrfGuard;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 菜单微标服务 - 高性能异步实现
 *
 * <p>
 * 优化策略:
 * <ul>
 *   <li>使用虚拟线程处理HTTP请求</li>
 *   <li>批量请求合并</li>
 *   <li>Redis缓存预热</li>
 *   <li>异步刷新</li>
 *   <li>熔断降级</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuBadgeService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final HttpClient httpClient;
    
    private static final String BADGE_CACHE_PREFIX = "menu:badge:";
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(3);
    private static final int BATCH_SIZE = 100;

    /**
     * 微标响应体的读取上限。
     *
     * <p>20261018-chenweihua：只需要从 JSON 里取一个 count 数字，
     * 用 {@code BodyHandlers.ofString()} 会把整个响应体读进堆；
     * 微标地址由管理员配置，配一个返回超大 body 的地址即可打满堆。</p>
     */
    private static final int MAX_BADGE_RESPONSE_BYTES = 4096;
    
    /**
     * 批量获取微标数量 - 高性能接口
     *
     * <p>
     * 优化:
     * <ol>
     *   <li>先从Redis批量获取缓存</li>
     *   <li>未命中时使用虚拟线程并行请求</li>
     *   <li>请求完成后回填缓存</li>
     *   <li>支持批量合并</li>
     * </ol>
     *
     * @param menuIds 菜单ID列表
     * @param badgeUrls 菜单ID -> 微标URL映射
     * @return 菜单ID -> 微标数量
     */
    public Map<Long, Integer> batchGetBadgeCount(List<Long> menuIds, Map<Long, String> badgeUrls) {
        Map<Long, Integer> result = new ConcurrentHashMap<>();
        
        if (menuIds == null || menuIds.isEmpty()) {
            return result;
        }
        
        // 1. 批量获取缓存
        List<String> cacheKeys = menuIds.stream().map(id -> BADGE_CACHE_PREFIX + id).toList();
        List<Object> cached = redisTemplate.opsForValue().multiGet(cacheKeys);
        
        List<Long> missIds = new CopyOnWriteArrayList<>();
        for (int i = 0; i < menuIds.size(); i++) {
            Long menuId = menuIds.get(i);
            Object value = cached != null && i < cached.size() ? cached.get(i) : null;
            if (value != null) {
                result.put(menuId, (Integer) value);
            } else {
                missIds.add(menuId);
            }
        }
        
        if (missIds.isEmpty()) {
            log.debug("微标批量查询全部命中缓存, menuIds={}", menuIds.size());
            return result;
        }
        
        log.debug("微标批量查询缓存未命中, missCount={}, totalCount={}", missIds.size(), menuIds.size());
        
        // 2. 未命中时使用虚拟线程并行请求
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<Void>> futures = missIds.stream()
                    .map(menuId -> CompletableFuture.runAsync(() -> {
                        try {
                            Integer count = fetchBadgeCountAsync(menuId, badgeUrls.get(menuId));
                            result.put(menuId, count != null ? count : 0);
                        } catch (Exception e) {
                            log.warn("获取微标数量失败, menuId={}", menuId, e);
                            result.put(menuId, 0);
                        }
                    }, executor))
                    .toList();
            
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("批量获取微标失败", e);
        }
        
        return result;
    }
    
    /**
     * 异步获取微标数量
     */
    private Integer fetchBadgeCountAsync(Long menuId, String url) {
        if (url == null || url.isEmpty()) {
            return 0;
        }
        
        try {
            // 20261018-chenweihua：url 来自菜单上的微标配置、由服务端代为发起请求，
            // 不校验就等于允许把请求打到内网与云元数据地址
            SsrfGuard.assertUrlAllowed(url);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(DEFAULT_TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() == 200) {
                String body = HttpBodyUtils.readLimited(response.body(), MAX_BADGE_RESPONSE_BYTES, StandardCharsets.UTF_8);
                // 解析JSON获取数量
                Integer count = parseBadgeCount(body);

                if (count != null) {
                    redisTemplate.opsForValue().set(BADGE_CACHE_PREFIX + menuId, count, Duration.ofMinutes(5));
                }

                return count;
            }
        } catch (Exception e) {
            log.warn("微标接口请求失败, menuId={}, url={}", menuId, url, e);
        }
        
        return 0;
    }
    
    /**
     * 解析微标数量
     */
    private Integer parseBadgeCount(String body) {
        try {
            // 假设返回格式为 {"count": 5} 或 {"data": {"count": 5}}
            if (body.contains("\"count\":")) {
                int index = body.indexOf("\"count\":");
                String numStr = body.substring(index + 8).replaceAll("[^0-9]", "");
                return Integer.parseInt(numStr);
            }
        } catch (Exception e) {
            log.warn("解析微标数量失败", e);
        }
        return 0;
    }
    
    /**
     * 异步刷新微标
     */
    public void asyncRefreshBadge(Long menuId, String url) {
        try {
            Integer count = fetchBadgeCountAsync(menuId, url);
            if (count != null && count > 0) {
                redisTemplate.opsForValue().set(BADGE_CACHE_PREFIX + menuId, count, Duration.ofMinutes(5));
            }
        } catch (Exception e) {
            log.error("异步刷新微标失败, menuId={}", menuId, e);
        }
    }
    
    /**
     * 批量刷新微标
     */
    public void batchRefreshBadge(Map<Long, String> menuBadgeUrls) {
        if (menuBadgeUrls == null || menuBadgeUrls.isEmpty()) {
            return;
        }
        
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<Void>> futures = menuBadgeUrls.entrySet().stream()
                    .map(entry -> CompletableFuture.runAsync(
                            () -> asyncRefreshBadge(entry.getKey(), entry.getValue()), executor))
                    .toList();
            
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } catch (Exception e) {
            log.error("批量刷新微标失败", e);
        }
    }
    
    /**
     * 清除微标缓存
     */
    public void clearBadgeCache(Long menuId) {
        String cacheKey = BADGE_CACHE_PREFIX + menuId;
        redisTemplate.delete(cacheKey);
    }
    
    /**
     * 清除所有微标缓存
     */
    public void clearAllBadgeCache() {
        String pattern = BADGE_CACHE_PREFIX + "*";
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("清除所有微标缓存, keys={}", keys.size());
        }
    }
}
