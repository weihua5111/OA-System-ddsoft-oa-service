package org.flowengine.carousel.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Carousel模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：轮播图、轮播图片等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@Configuration
public class CarouselCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 轮播图缓存 */
    public static final String CACHE_CAROUSEL = "carousel:info";

    /** 轮播图片缓存 */
    public static final String CACHE_CAROUSEL_IMAGE = "carousel:image:info";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 轮播图本地缓存（L1）
     * - 容量：500条
     * - TTL：15分钟
     * - 适用：轮播图配置
     */
    @Bean("carouselCache")
    public Cache<String, Object> carouselCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 轮播图片本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：轮播图片数据
     */
    @Bean("carouselImageCache")
    public Cache<String, Object> carouselImageCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
