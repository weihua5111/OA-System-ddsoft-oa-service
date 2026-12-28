package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Studio 预览包后端缓存单测（Redis 缓存回归保护）。
 * <p>
 * 由 Caffeine 本地缓存改为 Redis 分布式缓存。
 * 原因：Caffeine 的 expireAfterWrite(1分钟) 导致保存后 @CacheEvict 失效存在延迟窗口，
 * 用户反馈"等一会刷新才正常"；改为 Redis 后 @CacheEvict(allEntries=true) 立即删除匹配 key，
 * 保证保存后预览即时刷新，同时保留缓存层降低 DB 压力。
 * <p>
 * 本测试锁定该结论：缓存挂在独立 Bean（StudioPreviewBundleCache）上并使用
 * @Cacheable + studioCacheManager、缓存配置使用 RedisCacheManager，且 Controller 自身不再挂 @Cacheable。
 * <p>
 * 20261214 起写接口的失效口径又收紧一档：页面 / 项目 / 画布 / 文件夹 / 版本恢复
 * 全部改为应用层按 projectId 精准失效，Controller 上不再挂 {@code @CacheEvict(allEntries = true)}。
 * 本类相应断言「Controller 上不得再挂注解」，精准失效本身的可观测断言在应用层单测里。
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
        // 缓存下沉到独立 Bean，Controller 需同时注入它；
        // 该 Bean 还要注入 studio 专用 CacheManager（用于收藏时按 key 精确失效）
        StudioPreviewBundleCache bundleCache =
                new StudioPreviewBundleCache(svc, mock(CacheManager.class));

        StudioProjectController controller = new StudioProjectController(svc, bundleCache,
                mock(StudioWriteActionPort.class));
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
     * 收藏（star）走这个路径。若误用 allEntries 会清空全部项目缓存，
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
     * 修复 Redis 反序列化失败（Cannot construct instance of ResponseEntity）。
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

    /**
     * 项目保存改为「按 projectId 精准失效」（清单 D2），不再 allEntries 全清。
     *
     * <p>
     * 断言口径同步改：Controller 上不再有 @CacheEvict，改为调用
     * {@link StudioPreviewBundleCache#evictProject(Long)}，只清被保存的那一个项目。
     */
    @Test
    @SuppressWarnings("unchecked")
    void projectEdit_evictsOnlyItsOwnProject() throws Exception {
        StudioProjectApplicationService svc = mock(StudioProjectApplicationService.class);
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.project.update"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "projectId", "2100402580249108482", "revision", 4, "updated", true)));
        StudioPreviewBundleCache bundleCache = new StudioPreviewBundleCache(svc, cacheManager);
        StudioProjectController controller = new StudioProjectController(svc, bundleCache, port);

        StudioProject entity = new StudioProject();
        entity.setId(2100402580249108482L);
        entity.setRevision(3);
        entity.setProjectName("保存后的项目");
        entity.setLibraryJson("{\"pages\":[]}");
        entity.setCanvasWidth(1920);
        entity.setCanvasHeight(1080);
        entity.setStatus("0");
        R<Integer> response = controller.edit(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(4, response.getData());
        verify(cache).evict(2100402580249108482L);
        org.mockito.ArgumentCaptor<Map<String, Object>> args =
                org.mockito.ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.project.update"), args.capture(), isNull(), isNull());
        Map<String, Object> captured = args.getValue();
        assertEquals("2100402580249108482", captured.get("projectId"));
        assertEquals(3, captured.get("revision"));
        assertEquals("保存后的项目", captured.get("projectName"));
        assertEquals("{\"pages\":[]}", captured.get("libraryJson"));
        assertEquals(1920, captured.get("canvasWidth"));
        assertEquals(1080, captured.get("canvasHeight"));
        assertEquals("0", captured.get("status"));
        verifyNoInteractions(svc);
        // 精准失效的前提：不再用 allEntries 注解
        Method method = StudioProjectController.class.getMethod("edit", StudioProject.class);
        assertNull(method.getAnnotation(CacheEvict.class), "项目保存已改为精准失效，不得再挂 allEntries 全清");
    }

    /** 网关失败（冲突/未确认/拒绝）时不得清理缓存，也不得伪造成功 */
    @Test
    void projectEdit_failedOutcomeDoesNotEvictCache() {
        StudioProjectApplicationService svc = mock(StudioProjectApplicationService.class);
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.project.update"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_EXECUTION_FAILED",
                        "message", "该项目已被其他会话修改，请刷新后重试"));
        StudioPreviewBundleCache bundleCache = new StudioPreviewBundleCache(svc, cacheManager);
        StudioProjectController controller = new StudioProjectController(svc, bundleCache, port);

        StudioProject entity = new StudioProject();
        entity.setId(2100402580249108482L);
        entity.setRevision(3);
        R<Integer> response = controller.edit(entity);

        assertEquals(R.FAIL, response.getCode());
        assertTrue(response.getMsg().contains("该项目已被其他会话修改"));
        verify(cache, never()).evict(anyLong());
        verifyNoInteractions(svc);
    }

    /** 画布保存改为应用层精准失效（20261214）；入参虽无 projectId，应用层归属校验时已读出该值 */
    @Test
    void canvasEdit_evictionMovedToApplicationLayer() throws Exception {
        Method method = StudioCanvasController.class.getMethod("edit",
                org.flowengine.studio.domain.model.entity.StudioCanvas.class);
        assertNull(method.getAnnotation(CacheEvict.class),
                "画布保存改为应用层按 projectId 精准失效，不得再挂 allEntries 全清");
    }

    /** 画布其余写入口同样不得再挂 allEntries（新建 / 排序 / 恢复 / 软删 / 彻底删 / 移夹） */
    @Test
    void canvasWrites_evictionMovedToApplicationLayer() throws Exception {
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("add",
                org.flowengine.studio.domain.model.entity.StudioCanvas.class), "新建画布");
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("updateOrder", java.util.List.class), "画布排序");
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("restore", String.class), "恢复画布");
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("remove", String.class), "软删画布");
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("purge", String.class), "彻底删除画布");
        assertEvictAnnotationRemoved(StudioCanvasController.class.getMethod("assignFolder", java.util.Map.class), "画布移夹");
    }

    /**
     * 整页保存的缓存失效下沉到应用层（清单 D2），Controller 不再挂注解。
     *
     * <p>
     * 精准失效的可观测断言在 {@code StudioPageApplicationServiceTest#updateEvictsOnlyItsOwnProject}
     * ——那里能直接验证「只失效该页所属项目」。
     */
    @Test
    void pageEdit_evictionMovedToApplicationLayer() throws Exception {
        Method method = StudioPageController.class.getMethod("edit", StudioPage.class);
        assertNull(method.getAnnotation(CacheEvict.class),
                "页面保存改为应用层按 projectId 精准失效，不得再挂 allEntries 全清");
    }

    /** 差分保存（前端自动保存实际走 PUT /studio/page/patch）同样由应用层精准失效 */
    @Test
    void pagePatch_evictionMovedToApplicationLayer() throws Exception {
        Method method = StudioPageController.class.getMethod("patch", StudioPagePatchRequest.class);
        assertNull(method.getAnnotation(CacheEvict.class),
                "差分保存同样改为应用层精准失效，不得再挂 allEntries 全清");
    }

    /**
     * 文件夹的三个写接口必须失效缓存。
     *
     * <p>
     * 回归防护。此前 StudioFolderController 一个失效注解都没有，
     * 而 folders 是 StudioPreviewBundle 的字段之一——新建/改名/删除文件夹后
     * 预览仍返回 5 分钟内的旧缓存。
     */
    @Test
    void folderWrites_evictionMovedToApplicationLayer() throws Exception {
        assertEvictAnnotationRemoved(StudioFolderController.class.getMethod("add", StudioFolder.class), "新建文件夹");
        assertEvictAnnotationRemoved(StudioFolderController.class.getMethod("edit", StudioFolder.class), "改名文件夹");
        assertEvictAnnotationRemoved(StudioFolderController.class.getMethod("remove", String.class), "删除文件夹");
    }

    /**
     * 版本恢复必须失效缓存。
     *
     * <p>
     * 回归防护。restore 会覆盖 studio_page.content，
     * 而 content 在 bundle 的 pages 里；原先不失效，恢复后预览显示旧内容。
     */
    @Test
    void versionRestore_evictionMovedToApplicationLayer() throws Exception {
        Method method = StudioVersionController.class.getMethod("restore", String.class);
        assertNull(method.getAnnotation(CacheEvict.class),
                "版本恢复由页面服务按 projectId 精准失效，不得再挂 allEntries 全清");
    }

    /** 校验单个写方法上的失效注解契约 */
    private void assertEvictAnnotationRemoved(Method method, String scene) {
        assertNull(method.getAnnotation(CacheEvict.class), scene + "不得再挂 allEntries 全清");
    }
}