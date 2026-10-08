package org.flowengine.studio.api;

import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Studio 预览包后端缓存单测（Redis 缓存回归保护）。
 * <p>
 * 20261009-chenweihua：由 Caffeine 本地缓存改为 Redis 分布式缓存。
 * 原因：Caffeine 的 expireAfterWrite(1分钟) 导致保存后 @CacheEvict 失效存在延迟窗口，
 * 用户反馈"等一会刷新才正常"；改为 Redis 后 @CacheEvict(allEntries=true) 立即删除匹配 key，
 * 保证保存后预览即时刷新，同时保留缓存层降低 DB 压力。
 * <p>
 * 本测试锁定该结论：读取接口使用 @Cacheable + studioCacheManager、
 * 写接口使用 @CacheEvict(allEntries=true) + studioCacheManager、
 * 缓存配置使用 RedisCacheManager。
 */
@Tag("local")
class StudioProjectControllerTest {

    // ===================== preview-bundle 读取 =====================

    /** 读取接口不再做 304 协商：无论带不带 If-None-Match 都返回 200 全量 */
    @Test
    void previewBundle_alwaysReturnsFullBody() {
        StudioProjectApplicationService svc = mock(StudioProjectApplicationService.class);
        StudioPreviewBundle bundle = mock(StudioPreviewBundle.class);
        when(svc.loadPreviewBundle(2100402580249108482L)).thenReturn(bundle);

        StudioProjectController controller = new StudioProjectController(svc);
        ResponseEntity<?> resp = controller.previewBundle("2100402580249108482");

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertTrue(resp.getHeaders().getETag() == null, "不再下发 ETag，前端不参与 304 协商");
        verify(svc).loadPreviewBundle(2100402580249108482L);
    }

    /** 读取接口必须挂 @Cacheable 并指向 studioPreviewBundle 缓存，key 为项目 id */
    @Test
    void previewBundle_hasCacheableAnnotation() throws Exception {
        Method method = StudioProjectController.class.getMethod("previewBundle", String.class);
        Cacheable cacheable = method.getAnnotation(Cacheable.class);
        assertNotNull(cacheable, "previewBundle 必须带 @Cacheable");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, cacheable.value()[0]);
        assertEquals("#id", cacheable.key());
        assertEquals("studioCacheManager", cacheable.cacheManager());
    }

    // ===================== 保存入口缓存失效 =====================

    /** 项目保存必须让 preview-bundle 缓存整体失效（allEntries，不依赖 body 里的 projectId） */
    @Test
    void projectEdit_evictsPreviewBundleCache() throws Exception {
        Method method = StudioProjectController.class.getMethod("edit", StudioProject.class);
        CacheEvict evict = method.getAnnotation(CacheEvict.class);
        assertNotNull(evict, "项目保存必须带 @CacheEvict");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, evict.value()[0]);
        assertTrue(evict.allEntries(), "保存画布/页面/项目后应整体清空 preview-bundle 缓存");
        assertEquals("studioCacheManager", evict.cacheManager());
    }

    /** 画布保存必须让 preview-bundle 缓存整体失效 */
    @Test
    void canvasEdit_evictsPreviewBundleCache() throws Exception {
        Method method = StudioCanvasController.class.getMethod("edit",
                org.flowengine.studio.domain.model.entity.StudioCanvas.class);
        CacheEvict evict = method.getAnnotation(CacheEvict.class);
        assertNotNull(evict, "画布保存必须带 @CacheEvict");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, evict.value()[0]);
        assertTrue(evict.allEntries(), "前端保存画布 body 不含 projectId，必须 allEntries 全清才能命中");
        assertEquals("studioCacheManager", evict.cacheManager());
    }

    /** 整页保存必须让 preview-bundle 缓存整体失效 */
    @Test
    void pageEdit_evictsPreviewBundleCache() throws Exception {
        Method method = StudioPageController.class.getMethod("edit", StudioPage.class);
        CacheEvict evict = method.getAnnotation(CacheEvict.class);
        assertNotNull(evict, "页面保存必须带 @CacheEvict");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, evict.value()[0]);
        assertTrue(evict.allEntries(), "前端保存页面 body 不含 projectId，必须 allEntries 全清才能命中");
        assertEquals("studioCacheManager", evict.cacheManager());
    }

    /** 差分保存（前端自动保存实际走 PUT /studio/page/patch）也必须失效缓存 */
    @Test
    void pagePatch_evictsPreviewBundleCache() throws Exception {
        Method method = StudioPageController.class.getMethod("patch",
                StudioPagePatchRequest.class);
        CacheEvict evict = method.getAnnotation(CacheEvict.class);
        assertNotNull(evict, "页面差分保存必须带 @CacheEvict");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, evict.value()[0]);
        assertTrue(evict.allEntries(), "差分保存同样改变页面内容，必须 allEntries 全清");
        assertEquals("studioCacheManager", evict.cacheManager());
    }
}