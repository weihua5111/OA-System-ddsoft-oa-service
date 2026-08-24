package org.flowengine.panel.service;

import org.flowengine.common.redis.utils.RedisUtils;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 面板缓存服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class PanelCacheService {

    private static final String PANEL_CACHE_PREFIX = "panel:config:";
    private static final String PANEL_USER_PREFIX = "panel:user:";
    private static final long CACHE_EXPIRE = 30 * 60; // 30分钟

    private final RedisTemplate<String, Object> redisTemplate;

    public PanelCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 获取用户面板缓存
     *
     * @param userId 用户ID
     * @return 面板配置
     */
    public PanelConfig getUserPanel(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            String key = PANEL_USER_PREFIX + userId;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return convertToPanelConfig(cached);
            }
        } catch (Exception e) {
            log.warn("获取面板缓存失败, userId: {}", userId, e);
        }
        return null;
    }

    /**
     * 设置用户面板缓存
     *
     * @param userId 用户ID
     * @param config 面板配置
     */
    public void setUserPanel(Long userId, PanelConfig config) {
        if (userId == null || config == null) {
            return;
        }
        try {
            String key = PANEL_USER_PREFIX + userId;
            redisTemplate.opsForValue().set(key, config, CACHE_EXPIRE, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("设置面板缓存失败, userId: {}", userId, e);
        }
    }

    /**
     * 清除用户面板缓存
     *
     * @param userId 用户ID
     */
    public void evictUserPanel(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            String key = PANEL_USER_PREFIX + userId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("清除面板缓存失败, userId: {}", userId, e);
        }
    }

    /**
     * 获取面板配置缓存
     *
     * @param configId 配置ID
     * @return 面板配置
     */
    public PanelConfig getPanelConfig(String configId) {
        if (configId == null) {
            return null;
        }
        try {
            String key = PANEL_CACHE_PREFIX + configId;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return convertToPanelConfig(cached);
            }
        } catch (Exception e) {
            log.warn("获取面板配置缓存失败, configId: {}", configId, e);
        }
        return null;
    }

    /**
     * 设置面板配置缓存
     *
     * @param configId 配置ID
     * @param config 面板配置
     */
    public void setPanelConfig(String configId, PanelConfig config) {
        if (configId == null || config == null) {
            return;
        }
        try {
            String key = PANEL_CACHE_PREFIX + configId;
            redisTemplate.opsForValue().set(key, config, CACHE_EXPIRE, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("设置面板配置缓存失败, configId: {}", configId, e);
        }
    }

    /**
     * 清除面板配置缓存
     *
     * @param configId 配置ID
     */
    public void evictPanelConfig(String configId) {
        if (configId == null) {
            return;
        }
        try {
            String key = PANEL_CACHE_PREFIX + configId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("清除面板配置缓存失败, configId: {}", configId, e);
        }
    }

    /**
     * 清除所有面板缓存
     */
    public void clearAllPanelCache() {
        try {
            // 清除用户面板缓存
            var userKeys = redisTemplate.keys(PANEL_USER_PREFIX + "*");
            if (userKeys != null && !userKeys.isEmpty()) {
                redisTemplate.delete(userKeys);
            }
            // 清除面板配置缓存
            var configKeys = redisTemplate.keys(PANEL_CACHE_PREFIX + "*");
            if (configKeys != null && !configKeys.isEmpty()) {
                redisTemplate.delete(configKeys);
            }
            log.info("清除所有面板缓存成功");
        } catch (Exception e) {
            log.error("清除所有面板缓存失败", e);
        }
    }

    private PanelConfig convertToPanelConfig(Object obj) {
        if (obj instanceof PanelConfig) {
            return (PanelConfig) obj;
        }
        // 处理反序列化情况
        if (obj instanceof java.util.LinkedHashMap) {
            PanelConfig config = new PanelConfig();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> map = (java.util.Map<String, Object>) obj;
            org.springframework.beans.BeanUtils.copyProperties(map, config);
            return config;
        }
        return null;
    }
}
