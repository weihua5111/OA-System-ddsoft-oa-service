package org.flowengine.dynamic.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Dynamic模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：动态表单、动态表格等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@Configuration
public class DynamicCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 动态表单缓存 */
    public static final String CACHE_DYNAMIC_FORM = "dynamic:form:info";

    /** 动态表格缓存 */
    public static final String CACHE_DYNAMIC_TABLE = "dynamic:table:info";

    /** 动态属性缓存 */
    public static final String CACHE_DYNAMIC_ATTRIBUTE = "dynamic:attribute:info";

    /** 动态按钮缓存 */
    public static final String CACHE_DYNAMIC_BUTTON = "dynamic:button:info";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 动态表单本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：动态表单配置
     */
    @Bean("dynamicFormCache")
    public Cache<String, Object> dynamicFormCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 动态表格本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：动态表格配置
     */
    @Bean("dynamicTableCache")
    public Cache<String, Object> dynamicTableCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 动态属性本地缓存（L1）
     * - 容量：10000条
     * - TTL：15分钟
     * - 适用：动态属性配置
     */
    @Bean("dynamicAttributeCache")
    public Cache<String, Object> dynamicAttributeCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 动态按钮本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：动态按钮配置
     */
    @Bean("dynamicButtonCache")
    public Cache<String, Object> dynamicButtonCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
