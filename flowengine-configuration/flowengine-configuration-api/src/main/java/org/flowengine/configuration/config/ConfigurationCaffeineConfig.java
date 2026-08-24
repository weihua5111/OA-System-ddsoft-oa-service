package org.flowengine.configuration.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Configuration模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：系统配置、个人配置、应用图标等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@Configuration
public class ConfigurationCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 系统配置缓存 */
    public static final String CACHE_SYSTEM_CONFIG = "configuration:system:config";

    /** 个人配置缓存 */
    public static final String CACHE_PERSONAL_CONFIG = "configuration:personal:config";

    /** 首页设置缓存 */
    public static final String CACHE_INDEX_SETTING = "configuration:index:setting";

    /** 应用图标缓存 */
    public static final String CACHE_APP_ICON = "configuration:app:icon";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 系统配置本地缓存（L1）
     * - 容量：1000条
     * - TTL：30分钟
     * - 适用：系统配置参数
     */
    @Bean("configurationSystemConfigCache")
    public Cache<String, Object> configurationSystemConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 个人配置本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：个人配置数据
     */
    @Bean("configurationPersonalConfigCache")
    public Cache<String, Object> configurationPersonalConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 首页设置本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：首页设置数据
     */
    @Bean("configurationIndexSettingCache")
    public Cache<String, Object> configurationIndexSettingCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 应用图标本地缓存（L1）
     * - 容量：2000条
     * - TTL：30分钟
     * - 适用：应用图标数据
     */
    @Bean("configurationAppIconCache")
    public Cache<String, Object> configurationAppIconCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
