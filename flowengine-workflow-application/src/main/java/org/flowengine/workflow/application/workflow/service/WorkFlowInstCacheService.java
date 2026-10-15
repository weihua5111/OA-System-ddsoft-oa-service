package org.flowengine.workflow.application.workflow.service;

import jakarta.annotation.PreDestroy;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/**
 * 流程实例缓存服务 - 二级缓存（Redis + 本地）高性能版本
 * 
 * 架构:
 * L1: ConcurrentHashMap (本地热点缓存，TTL: 5分钟)
 * L2: Redis (分布式缓存，TTL: 30分钟)
 */
@Service
public class WorkFlowInstCacheService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkFlowInstCacheService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    
    private final Map<String, CacheEntry> localCache = new ConcurrentHashMap<>();

    private static final String REDIS_PREFIX = "workflow:inst:";
    private static final Duration REDIS_TTL = Duration.ofMinutes(30);
    private static final Duration LOCAL_TTL = Duration.ofMinutes(5);

    /**
     * 本地缓存清理线程（P2-4 整改）。
     * 原实现是 static 字段：生命周期挂在类上而不是 Spring 容器上，容器关闭/热部署时
     * 既不会被 shutdown，也会因为非守护线程阻止 JVM 退出，每次重启都泄漏一个线程。
     * 改为实例字段后由 {@link #shutdown()} 在 Bean 销毁时回收；线程同时设为守护线程，
     * 避免忘记销毁时卡住进程退出。
     */
    private final ScheduledExecutorService cleanupExecutor =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "wf-inst-cache-cleanup");
                t.setDaemon(true);
                return t;
            });

    public WorkFlowInstCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        cleanupExecutor.scheduleAtFixedRate(() -> {
            localCache.entrySet().removeIf(entry -> entry.getValue().isExpired());
        }, 1, 1, TimeUnit.MINUTES);
    }

    /**
     * 容器关闭时回收清理线程（P2-4）
     */
    @PreDestroy
    public void shutdown() {
        cleanupExecutor.shutdownNow();
    }

    /**
     * 获取表单数据
     */
    public Object getFormData(String flowInstId, String formId) {
        String cacheKey = buildCacheKey(flowInstId, formId);
        
        // 1. 先查本地缓存
        CacheEntry localEntry = localCache.get(cacheKey);
        if (localEntry != null && !localEntry.isExpired()) {
            log.debug("本地缓存命中: {}", cacheKey);
            return localEntry.getValue();
        }
        
        // 2. 查Redis缓存
        Object redisValue = redisTemplate.opsForValue().get(REDIS_PREFIX + cacheKey);
        if (redisValue != null) {
            // 回填本地缓存
            localCache.put(cacheKey, new CacheEntry(redisValue));
            log.debug("Redis缓存命中: {}", cacheKey);
        }
        
        return redisValue;
    }

    /**
     * 设置表单数据
     */
    public void setFormData(String flowInstId, String formId, Object data) {
        String cacheKey = buildCacheKey(flowInstId, formId);
        
        // 1. 设置Redis缓存
        redisTemplate.opsForValue().set(REDIS_PREFIX + cacheKey, data, REDIS_TTL);
        
        // 2. 设置本地缓存
        localCache.put(cacheKey, new CacheEntry(data));
        
        log.debug("缓存设置成功: {}", cacheKey);
    }

    /**
     * 删除表单数据
     */
    public void deleteFormData(String flowInstId, String formId) {
        String cacheKey = buildCacheKey(flowInstId, formId);
        
        // 1. 删除Redis缓存
        redisTemplate.delete(REDIS_PREFIX + cacheKey);
        
        // 2. 删除本地缓存
        localCache.remove(cacheKey);
        
        log.debug("缓存删除成功: {}", cacheKey);
    }

    /**
     * 批量获取表单数据
     */
    public Map<String, Object> batchGetFormData(List<String> flowInstIds, String formId) {
        Map<String, Object> result = new HashMap<>();
        
        if (flowInstIds == null || flowInstIds.isEmpty()) {
            return result;
        }
        
        // 1. 批量查Redis
        List<String> keys = flowInstIds.stream()
                .map(id -> REDIS_PREFIX + buildCacheKey(id, formId))
                .toList();
        
        List<Object> values = redisTemplate.opsForValue().multiGet(keys);
        
        // 2. 组装结果
        for (int i = 0; i < flowInstIds.size(); i++) {
            if (values != null && i < values.size() && values.get(i) != null) {
                result.put(flowInstIds.get(i), values.get(i));
            }
        }
        
        return result;
    }

    /**
     * 批量设置表单数据
     */
    public void batchSetFormData(Map<String, Map<String, Object>> instFormDataMap) {
        if (instFormDataMap == null || instFormDataMap.isEmpty()) {
            return;
        }
        
        Map<String, Object> batchValues = new HashMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : instFormDataMap.entrySet()) {
            String flowInstId = entry.getKey();
            Map<String, Object> formData = entry.getValue();
            for (Map.Entry<String, Object> formEntry : formData.entrySet()) {
                String formId = formEntry.getKey();
                String cacheKey = REDIS_PREFIX + buildCacheKey(flowInstId, formId);
                batchValues.put(cacheKey, formEntry.getValue());
            }
        }
        
        if (!batchValues.isEmpty()) {
            redisTemplate.opsForValue().multiSet(batchValues);
            // 设置过期时间
            for (String key : batchValues.keySet()) {
                redisTemplate.expire(key, REDIS_TTL);
            }
        }
        
        log.debug("批量缓存设置完成: count={}", batchValues.size());
    }

    /**
     * 批量删除表单数据
     */
    public void batchEvictFormData(List<String> flowInstIds, String formId) {
        if (flowInstIds == null || flowInstIds.isEmpty()) {
            return;
        }
        
        List<String> keys = flowInstIds.stream()
                .map(id -> REDIS_PREFIX + buildCacheKey(id, formId))
                .toList();
        
        redisTemplate.delete(keys);
        
        // 清理本地缓存
        for (String instId : flowInstIds) {
            localCache.remove(buildCacheKey(instId, formId));
        }
        
        log.debug("批量缓存删除完成: count={}", flowInstIds.size());
    }

    /**
     * 获取流程实例的所有表单数据
     */
    public Map<String, Object> getFormDataMap(String flowInstId) {
        String pattern = REDIS_PREFIX + flowInstId + ":*";
        // 开发时间：2026-09-11 作者：chenweihua — 使用 SCAN 替代 KEYS
        Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(pattern);
        Map<String, Object> result = new HashMap<>();
        if (keys != null) {
            List<String> keyList = new ArrayList<>(keys);
            List<Object> values = redisTemplate.opsForValue().multiGet(keyList);
            if (values != null) {
                for (int i = 0; i < keyList.size(); i++) {
                    String key = keyList.get(i);
                    Object value = values.get(i);
                    if (value != null) {
                        String formId = key.substring(key.lastIndexOf(":") + 1);
                        result.put(formId, value);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 清除流程实例的所有缓存
     */
    public void evictFormData(String flowInstId, String formId) {
        if (formId == null || formId.isEmpty()) {
            // 清除所有相关缓存（SCAN 模式删除）
            String pattern = REDIS_PREFIX + flowInstId + ":*";
            Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            
            // 清理本地缓存
            localCache.keySet().removeIf(key -> key.startsWith(flowInstId + ":"));
        } else {
            // 清除指定表单缓存
            deleteFormData(flowInstId, formId);
        }
        
        log.debug("流程实例缓存清除完成: flowInstId={}, formId={}", flowInstId, formId);
    }

    /**
     * 构建缓存键
     */
    private String buildCacheKey(String flowInstId, String formId) {
        return flowInstId + ":" + (formId != null ? formId : "default");
    }

    /**
     * 本地缓存条目
     */
    private static class CacheEntry {
        private final Object value;
        private final long expireTime;

        CacheEntry(Object value) {
            this.value = value;
            this.expireTime = System.currentTimeMillis() + LOCAL_TTL.toMillis();
        }

        Object getValue() {
            return value;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expireTime;
        }
    }
}
