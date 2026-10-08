package org.flowengine.studio.api;

import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Studio 预览包接口单测（无缓存回归保护）。
 * <p>
 * 20261009-chenweihua：曾实现「浏览器 ETag/304 → 后端 Caffeine 缓存(@Cacheable + 保存 @CacheEvict)」，
 * 实测 Caffeine 1 分钟 TTL 导致保存后刷新预览仍显示旧数据（等缓存过期才更新），
 * 用户要求「立即预览 = 编辑保存的最新数据」。故彻底移除后端缓存，preview-bundle 每次直查库。
 * 本测试锁定该结论：读取接口不挂缓存注解、保存接口不挂失效注解、连续读取每次都重新查库。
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

    /** 读取接口禁止再挂缓存注解：一旦有人给 preview-bundle 加回缓存，此测试即失败 */
    @Test
    void previewBundle_hasNoCacheAnnotation() throws Exception {
        Method method = StudioProjectController.class.getMethod("previewBundle", String.class);
        assertNull(method.getAnnotation(Cacheable.class), "preview-bundle 必须直查库，禁止加回 @Cacheable");
    }

    /** 连续两次读取必须每次都重新走 service 查库，验证「无缓存路径、读取即最新」 */
    @Test
    void previewBundle_everyCallHitsService() {
        StudioProjectApplicationService svc = mock(StudioProjectApplicationService.class);
        when(svc.loadPreviewBundle(2100402580249108482L)).thenReturn(mock(StudioPreviewBundle.class));

        StudioProjectController controller = new StudioProjectController(svc);
        controller.previewBundle("2100402580249108482");
        controller.previewBundle("2100402580249108482");

        verify(svc, times(2)).loadPreviewBundle(2100402580249108482L);
    }

    // ===================== 保存入口禁止缓存失效注解 =====================

    /** 项目保存接口不挂 @CacheEvict（缓存已整体移除，残留注解会导致 import/引用编译期风险） */
    @Test
    void projectEdit_hasNoCacheEvictAnnotation() throws Exception {
        Method method = StudioProjectController.class.getMethod("edit", StudioProject.class);
        assertNull(method.getAnnotation(CacheEvict.class), "缓存已移除，项目保存禁止残留 @CacheEvict");
    }

    /** 画布保存接口不挂 @CacheEvict */
    @Test
    void canvasEdit_hasNoCacheEvictAnnotation() throws Exception {
        Method method = StudioCanvasController.class.getMethod("edit", StudioCanvas.class);
        assertNull(method.getAnnotation(CacheEvict.class), "缓存已移除，画布保存禁止残留 @CacheEvict");
    }

    /** 整页保存接口不挂 @CacheEvict */
    @Test
    void pageEdit_hasNoCacheEvictAnnotation() throws Exception {
        Method method = StudioPageController.class.getMethod("edit", StudioPage.class);
        assertNull(method.getAnnotation(CacheEvict.class), "缓存已移除，页面保存禁止残留 @CacheEvict");
    }

    /** 差分保存接口不挂 @CacheEvict */
    @Test
    void pagePatch_hasNoCacheEvictAnnotation() throws Exception {
        Method method = StudioPageController.class.getMethod("patch",
                StudioPagePatchRequest.class);
        assertNull(method.getAnnotation(CacheEvict.class), "缓存已移除，差分保存禁止残留 @CacheEvict");
    }
}