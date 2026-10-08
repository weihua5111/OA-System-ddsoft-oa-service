package org.flowengine.studio.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Studio 模块 Caffeine 缓存配置。
 * <p>
 * 20261008-chenweihua：preview-bundle 原用浏览器 ETag/304 协商缓存，缓存在前端浏览器侧，
 * 画布/页面/项目保存后浏览器仍可能复用旧缓存导致预览不一致。
 * 改由后端 Caffeine 统一缓存 preview-bundle，保存时主动失效，前端始终拿到最新数据。
 *
 * @author chenweihua
 */
@Slf4j
@Configuration
@EnableCaching
public class StudioCacheConfig {

    public static final String PREVIEW_BUNDLE_CACHE = "studioPreviewBundle";

    /**
     * Studio 预览包缓存：按项目 ID 缓存完整 preview-bundle，
     * 写入后 1 分钟过期（预览请求频率高、数据变化需即时感知）。
     */
    @Bean("studioCacheManager")
    public CacheManager studioCacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(PREVIEW_BUNDLE_CACHE);
        manager.setCaffeine(Caffeine.newBuilder()
                .initialCapacity(100)
                .maximumSize(1000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
        );
        log.info("[StudioCache] Caffeine 缓存初始化完成，cache={}, maxSize=1000, ttl=1m", PREVIEW_BUNDLE_CACHE);
        return manager;
    }
}