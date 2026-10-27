package org.flowengine.studio.application.support;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

/**
 * 预览包缓存失效器：按项目精确失效 {@code studioPreviewBundle}。
 * <p>
 * 20261027-chenweihua：新增。起因是「第二次编辑后打开预览仍是旧内容」——
 * 协作会话期间整页内容只在服务端房间内存里，落库由 {@code StudioCollabApplicationService#doCompact}
 * 直接写 {@code studio_page.content}，走的是 Mapper 而不是带 {@code @CacheEvict} 的 Controller 接口。
 * 于是库已经更新、预览包缓存却还是旧的，直到 5 分钟 TTL 到期才恢复。
 * <p>
 * <b>为什么单独成 Bean，而不是复用 {@link StudioPreviewBundleCache}</b>：
 * 后者依赖 {@code StudioProjectApplicationService}，而项目服务又依赖协作服务（删项目时级联清理协作数据），
 * 协作服务若注入它就会形成构造器循环依赖，Spring 启动直接失败。
 * 本类只依赖 {@link CacheManager}，不牵连任何业务服务，可以被任何写库路径安全复用。
 */
@Slf4j
@Component
public class StudioPreviewCacheInvalidator {

    private final CacheManager studioCacheManager;

    /**
     * 构造器注入限定。
     * <p>
     * 项目里存在多个 CacheManager（各业务模块自建），必须用 {@code @Qualifier} 精确绑定 studio 专用实例，
     * 否则 Spring 会因多个候选抛 {@code NoUniqueBeanDefinitionException}。
     *
     * @param studioCacheManager studio 专用缓存管理器
     */
    public StudioPreviewCacheInvalidator(@Qualifier("studioCacheManager") CacheManager studioCacheManager) {
        this.studioCacheManager = studioCacheManager;
    }

    /**
     * 按字符串项目 ID 失效。路径参数与协作房间里的 projectId 都是字符串雪花 ID，
     * 缓存的 key 却是解析后的 {@code Long}，这里统一转一次，避免 String/Long 两种 key 形态导致失效打空。
     *
     * @param projectIdText 字符串项目 ID，非法或为空时静默跳过
     */
    public void evictProject(String projectIdText) {
        if (projectIdText == null || projectIdText.isBlank()) {
            return;
        }
        try {
            evictProject(Long.valueOf(projectIdText.trim()));
        } catch (NumberFormatException error) {
            log.warn("[StudioPreview] 非法的项目ID，跳过缓存失效: {}", projectIdText);
        }
    }

    /**
     * 按项目主键失效。
     *
     * @param projectId 项目主键
     */
    public void evictProject(Long projectId) {
        if (projectId == null) {
            return;
        }
        Cache cache = studioCacheManager.getCache(StudioPreviewBundleCache.PREVIEW_BUNDLE_CACHE);
        if (cache != null) {
            cache.evict(projectId);
        }
    }
}
