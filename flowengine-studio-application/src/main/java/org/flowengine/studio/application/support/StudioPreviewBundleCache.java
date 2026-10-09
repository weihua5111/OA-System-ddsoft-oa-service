package org.flowengine.studio.application.support;

import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * Studio 预览包缓存组件。
 * <p>
 * 20261009-chenweihua：新增。用于把 preview-bundle 的缓存逻辑从 Controller 下沉到独立 Bean。
 * <p>
 * <b>为什么必须独立成 Bean（而非 Controller 内的public 方法）</b>：
 * {@code @Cacheable} 依赖 Spring AOP 代理拦截。项目开启 {@code spring.aop.proxy-target-class=true}
 * （CGLIB），而 <b>CGLIB 不支持同类内部自调用绕过代理</b>——若把 {@code @Cacheable} 方法与调用方
 * 放在同一个 Controller 里自调用，缓存切面根本不会生效，缓存形同虚设（每次仍会查库）。
 * 跨 Bean 调用才会经过代理，缓存才会真正生效。
 * <p>
 * <b>为什么缓存对象是 StudioPreviewBundle 而非 ResponseEntity</b>：
 * {@code ResponseEntity} 是 Spring 的 HTTP 包装类，没有无参构造器且无法被 Jackson 反序列化，
 * 写入 Redis 后读取必然抛 {@code SerializationException: Could not read JSON:
 * Cannot construct instance of ResponseEntity}。本组件只缓存纯业务对象，
 * HTTP 包装与 R 响应契约由 Controller 外层负责，缓存层不耦合传输层类型。
 *
 * @author chenweihua
 */
@Component
public class StudioPreviewBundleCache {

    /** 缓存名称，与 {@code StudioCacheConfig.PREVIEW_BUNDLE_CACHE} 保持一致（该常量在 api 模块，此处无法直接引用） */
    public static final String PREVIEW_BUNDLE_CACHE = "studioPreviewBundle";

    /** 缓存管理器名，与 api 模块 {@code StudioCacheConfig#studioCacheManager} 的 bean 名保持一致 */
    private static final String CACHE_MANAGER = "studioCacheManager";

    private final StudioProjectApplicationService studioProjectService;

    private final CacheManager studioCacheManager;

    /**
     * 构造器注入限定。
     *
     * <p>
     * 20261009-chenweihua：项目存在多个 CacheManager（各模块自建），必须用
     * {@code @Qualifier} 精确绑定 studio 专用实例，否则 Spring 会因存在多个候选而报
     * {@code NoUniqueBeanDefinitionException}。此处不能用 Lombok 生成的构造器，
     * 故显式写出。
     *
     * @param studioProjectService 预览包业务服务
     * @param studioCacheManager  studio 专用缓存管理器
     */
    public StudioPreviewBundleCache(StudioProjectApplicationService studioProjectService,
                                    @Qualifier(CACHE_MANAGER) CacheManager studioCacheManager) {
        this.studioProjectService = studioProjectService;
        this.studioCacheManager = studioCacheManager;
    }

    /**
     * 精确失效单个项目的预览包缓存。
     *
     * <p>
     * 20261009-chenweihua：用于「收藏」这类只改动单个项目、却发生在列表页的高频轻操作。
     * 若用 {@code @CacheEvict(allEntries = true)} 会连带清空所有项目的预览包——
     * 代价与收益不成比例（一次收藏把全部项目缓存都打掉）。
     *
     * @param projectId 项目主键
     */
    public void evictProject(Long projectId) {
        if (projectId == null) {
            return;
        }
        Cache cache = studioCacheManager.getCache(PREVIEW_BUNDLE_CACHE);
        if (cache != null) {
            cache.evict(projectId);
        }
    }

    /**
     * 按项目主键读取预览包（命中缓存则不查库）。
     * <p>
     * 缓存 key 使用已解析的 longId：路径参数是字符串雪花 ID，而主键是 Long，
     * 若直接用字符串做 key 会与其它入口产生重复缓存。
     *
     * @param projectId 已解析的项目主键
     * @return 预览包
     */
    @Cacheable(value = PREVIEW_BUNDLE_CACHE, key = "#projectId", cacheManager = CACHE_MANAGER)
    public StudioPreviewBundle loadPreviewBundle(Long projectId) {
        return studioProjectService.loadPreviewBundle(projectId);
    }
}