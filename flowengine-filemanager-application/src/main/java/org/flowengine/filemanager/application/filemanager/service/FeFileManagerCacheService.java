package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.config.FileManagerRedisConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 20260330-文件管理缓存服务
 * 遵循《SpringBoot 大型企业后台高性能架构约束文档》
 */
@Slf4j
@Service
public class FeFileManagerCacheService {

    private final RedisTemplate<String, Object> fileManagerRedisTemplate;

    public FeFileManagerCacheService(
            @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> fileManagerRedisTemplate) {
        this.fileManagerRedisTemplate = fileManagerRedisTemplate;
    }

    private static final String CACHE_KEY_PREFIX = FileManagerRedisConfig.CACHE_PREFIX;

    /**
     * 20260330-缓存文件详情
     */
    public void cacheFileDetail(Long fileId, Object data) {
        String key = CACHE_KEY_PREFIX + "file:detail:" + fileId;
        fileManagerRedisTemplate.opsForValue().set(key, data, 5, TimeUnit.MINUTES);
    }

    /**
     * 20260330-获取缓存文件详情
     */
    public Object getCachedFileDetail(Long fileId) {
        String key = CACHE_KEY_PREFIX + "file:detail:" + fileId;
        return fileManagerRedisTemplate.opsForValue().get(key);
    }

    /**
     * 20260330-删除缓存
     */
    public void evictCache(Long fileId) {
        String key = CACHE_KEY_PREFIX + "file:detail:" + fileId;
        fileManagerRedisTemplate.delete(key);
    }

    /**
     * 20260330-缓存收藏状态
     */
    public void cacheFavoriteStatus(String userId, Long fileId, boolean isFavorited) {
        String key = CACHE_KEY_PREFIX + "favorite:" + userId + ":" + fileId;
        fileManagerRedisTemplate.opsForValue().set(key, isFavorited, 2, TimeUnit.MINUTES);
    }

    /**
     * 20260330-获取收藏状态
     */
    public Boolean getCachedFavoriteStatus(String userId, Long fileId) {
        String key = CACHE_KEY_PREFIX + "favorite:" + userId + ":" + fileId;
        return (Boolean) fileManagerRedisTemplate.opsForValue().get(key);
    }

    /**
     * 20260330-缓存防重复提交Token
     */
    public boolean tryAcquireIdempotentToken(String token, int expireSeconds) {
        String key = CACHE_KEY_PREFIX + "idempotent:" + token;
        Boolean success = fileManagerRedisTemplate.opsForValue().setIfAbsent(key, "1", expireSeconds, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }

    /**
     * 20260330-缓存用户最近访问（滑动窗口防刷）
     */
    public long incrementAndGetAccessCount(String userId, long windowSeconds) {
        String key = CACHE_KEY_PREFIX + "access:count:" + userId;
        Long count = fileManagerRedisTemplate.opsForValue().increment(key);
        if (count != null && count == 1) {
            fileManagerRedisTemplate.expire(key, windowSeconds, TimeUnit.SECONDS);
        }
        return count != null ? count : 0;
    }

    /**
     * 20261005-陈伟华-P1-浏览计数节流（时间窗口内去重）
     * 同一文件在 windowSeconds 窗口内只放行一次浏览计数；key 带 TTL 自动过期，
     * Redis setIfAbsent 原子语义保证多实例并发下也只会有一个请求拿到槽位。
     *
     * @param fileId        文件ID
     * @param windowSeconds 节流窗口（秒）
     * @return true=窗口内首次访问，应执行真实计数；false=窗口内已计数过，应跳过
     */
    public boolean tryAcquireBrowseCountSlot(Long fileId, long windowSeconds) {
        String key = CACHE_KEY_PREFIX + "browse:throttle:" + fileId;
        Boolean success = fileManagerRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", windowSeconds, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }
}
