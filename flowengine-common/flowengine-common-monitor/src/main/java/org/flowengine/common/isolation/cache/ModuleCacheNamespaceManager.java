package org.flowengine.common.isolation.cache;

import org.flowengine.common.isolation.config.ModuleIsolationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.context.ApplicationContext;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FlowEngine 模块缓存命名空间管理器
 * <p>
 * 为每个业务模块提供独立的缓存命名空间隔离，确保：
 * <ul>
 *   <li>不同模块的缓存 Key 不冲突</li>
 *   <li>每个模块可以独立配置 TTL 和最大容量</li>
 *   <li>支持模块级缓存开关和配置</li>
 * </ul>
 * <p>
 * 配置开关：flowengine.isolation.cache.enabled（默认true）
 * <p>
 * 使用方式：
 * <pre>
 * // 在业务代码中注入并使用
 * @Autowired
 * private ModuleCacheNamespaceManager cacheManager;
 *
 * // 为特定模块构建缓存 Key
 * String cacheKey = cacheManager.buildCacheKey("im", "user:info", "user_123");
 * // 实际 Key 为: flowengine:im:user:info:user_123
 * </pre>
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.isolation.cache", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ModuleCacheNamespaceManager {

    private static final Logger log = LoggerFactory.getLogger(ModuleCacheNamespaceManager.class);

    private static final String NAMESPACE_SEPARATOR = ":";

    private final ModuleIsolationProperties properties;
    private final ApplicationContext applicationContext;

    @Autowired
    public ModuleCacheNamespaceManager(ModuleIsolationProperties properties, ApplicationContext applicationContext) {
        this.properties = properties;
        this.applicationContext = applicationContext;
        log.info("【ModuleCacheNamespaceManager】模块缓存隔离管理器初始化完成，前缀={}",
                properties.getModulePrefix());
    }

    /**
     * 获取指定模块的缓存 Key 前缀
     *
     * @param moduleName 模块名称（如 "im", "workflow", "notice"）
     * @return 模块级 Key 前缀
     */
    public String getModuleKeyPrefix(String moduleName) {
        return buildNamespace(moduleName) + NAMESPACE_SEPARATOR;
    }

    /**
     * 获取缓存的实际 Key（带命名空间前缀）
     *
     * @param moduleName 模块名称
     * @param cacheName 缓存名称
     * @param originalKey 原始 Key
     * @return 带命名空间的完整 Key
     */
    public String buildCacheKey(String moduleName, String cacheName, String originalKey) {
        return buildNamespace(moduleName) + NAMESPACE_SEPARATOR + cacheName + NAMESPACE_SEPARATOR + originalKey;
    }

    /**
     * 构建模块缓存名称
     *
     * @param moduleName 模块名称
     * @param cacheName 缓存名称
     * @return 完整缓存名称
     */
    public String buildCacheName(String moduleName, String cacheName) {
        return buildNamespace(moduleName) + NAMESPACE_SEPARATOR + cacheName;
    }

    /**
     * 验证缓存 Key 是否属于指定模块
     *
     * @param moduleName 模块名称
     * @param cacheKey 缓存 Key
     * @return true 如果属于该模块
     */
    public boolean isKeyFromModule(String moduleName, String cacheKey) {
        String prefix = getModuleKeyPrefix(moduleName);
        return cacheKey != null && cacheKey.startsWith(prefix);
    }

    /**
     * 获取模块的缓存配置
     *
     * @return 缓存隔离配置
     */
    public ModuleIsolationProperties.CacheIsolation getCacheConfig() {
        return properties.getCache();
    }

    /**
     * 获取默认 TTL（分钟）
     */
    public int getDefaultTtlMinutes() {
        return properties.getCache().getDefaultTtlMinutes();
    }

    /**
     * 获取默认最大容量
     */
    public long getDefaultMaxSize() {
        return properties.getCache().getDefaultMaxSize();
    }

    /**
     * 构建命名空间前缀
     *
     * @param moduleName 模块名称
     * @return 命名空间前缀
     */
    private String buildNamespace(String moduleName) {
        return properties.getModulePrefix() + NAMESPACE_SEPARATOR + moduleName;
    }
}