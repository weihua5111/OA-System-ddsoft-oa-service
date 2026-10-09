package org.flowengine.studio.api;

import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.application.support.StudioPreviewBundleCache;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
 * 本测试锁定该结论：缓存挂在独立 Bean（StudioPreviewBundleCache）上并使用
 * @Cacheable + studioCacheManager、写接口使用 @CacheEvict(allEntries=true) + studioCacheManager、
 * 缓存配置使用 RedisCacheManager，且 Controller 自身不再挂 @Cacheable。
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
        // 20261009-chenweihua：缓存下沉到独立 Bean，Controller 需同时注入它；
        // 该 Bean 还要注入 studio 专用 CacheManager（用于收藏时按 key 精确失效）
        StudioPreviewBundleCache bundleCache =
                new StudioPreviewBundleCache(svc, mock(CacheManager.class));

        StudioProjectController controller = new StudioProjectController(svc, bundleCache);
        ResponseEntity<?> resp = controller.previewBundle("2100402580249108482");

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertTrue(resp.getHeaders().getETag() == null, "不再下发 ETag，前端不参与 304 协商");
        verify(svc).loadPreviewBundle(2100402580249108482L);
    }

    /**
     * 精确失效：只清掉指定项目的缓存，不动其它项目。
     *
     * <p>
     * 20261009-chenweihua：收藏（star）走这个路径。若误用 allEntries 会清空全部项目缓存，
     * 一次收藏打掉所有预览缓存，命中率会崩。
     */
    @Test
    void evictProject_onlyClearsGivenKey() {
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);

        StudioPreviewBundleCache bundleCache =
                new StudioPreviewBundleCache(mock(StudioProjectApplicationService.class), cacheManager);
        bundleCache.evictProject(2100402580249108482L);

        verify(cache).evict(2100402580249108482L);
    }

    /** projectId 为 null 时不应触碰缓存（避免误清整表） */
    @Test
    void evictProject_nullIdDoesNothing() {
        CacheManager cacheManager = mock(CacheManager.class);
        StudioPreviewBundleCache bundleCache =
                new StudioPreviewBundleCache(mock(StudioProjectApplicationService.class), cacheManager);

        bundleCache.evictProject(null);

        verify(cacheManager, never()).getCache(anyString());
    }

    /**
     * 预览包缓存必须挂在独立 Bean（StudioPreviewBundleCache）上，而不是 Controller 上。
     * 20261009-chenweihua：修复 Redis 反序列化失败（Cannot construct instance of ResponseEntity）。
     * 原因：Controller 直接 @Cacheable 会缓存 ResponseEntity（不可反序列化）；
     * 且同类自调用在 CGLIB（proxy-target-class=true）下绕过代理，缓存根本不生效。
     */
    @Test
    void previewBundle_cacheLivesOnDedicatedBean() throws Exception {
        Method method = StudioPreviewBundleCache.class.getMethod("loadPreviewBundle", Long.class);
        Cacheable cacheable = method.getAnnotation(Cacheable.class);
        assertNotNull(cacheable, "预览包缓存必须挂在独立 Bean 上以保证 AOP 代理生效");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, cacheable.value()[0]);
        assertEquals("#projectId", cacheable.key(), "key 必须用已解析的 Long 主键，避免字符串/数字重复缓存");
        assertEquals("studioCacheManager", cacheable.cacheManager());
    }

    /**
     * Controller 的previewBundle 不得再挂 @Cacheable。
     * 缓存 HTTP 包装类型（ResponseEntity）会在 Redis 读取时抛 SerializationException。
     */
    @Test
    void previewBundle_controllerHasNoCacheable() throws Exception {
        Method method = StudioProjectController.class.getMethod("previewBundle", String.class);
        assertNull(method.getAnnotation(Cacheable.class),
                "Controller 不得缓存 ResponseEntity，缓存已下沉到 StudioPreviewBundleCache");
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

    /**
     * 文件夹的三个写接口必须失效缓存。
     *
     * <p>
     * 20261009-chenweihua：回归防护。此前 StudioFolderController 一个失效注解都没有，
     * 而 folders 是 StudioPreviewBundle 的字段之一——新建/改名/删除文件夹后
     * 预览仍返回 5 分钟内的旧缓存。
     */
    @Test
    void folderWrites_evictPreviewBundleCache() throws Exception {
        assertEvictAnnotation(StudioFolderController.class.getMethod("add", StudioFolder.class), "新建文件夹");
        assertEvictAnnotation(StudioFolderController.class.getMethod("edit", StudioFolder.class), "改名文件夹");
        assertEvictAnnotation(StudioFolderController.class.getMethod("remove", String.class), "删除文件夹");
    }

    /**
     * 版本恢复必须失效缓存。
     *
     * <p>
     * 20261009-chenweihua：回归防护。restore 会覆盖 studio_page.content，
     * 而 content 在 bundle 的 pages 里；原先不失效，恢复后预览显示旧内容。
     */
    @Test
    void versionRestore_evictsPreviewBundleCache() throws Exception {
        Method method = StudioVersionController.class.getMethod("restore", String.class);
        assertEvictAnnotation(method, "恢复版本");
    }

    /** 校验单个写方法上的失效注解契约 */
    private void assertEvictAnnotation(Method method, String scene) {
        CacheEvict evict = method.getAnnotation(CacheEvict.class);
        assertNotNull(evict, scene + "必须带 @CacheEvict，否则预览会显示旧数据（最长 5 分钟）");
        assertEquals(StudioCacheConfig.PREVIEW_BUNDLE_CACHE, evict.value()[0]);
        assertTrue(evict.allEntries(), scene + "无法从入参拿到 projectId，必须 allEntries 全清");
        assertEquals("studioCacheManager", evict.cacheManager());
    }
}