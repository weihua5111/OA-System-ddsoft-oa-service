package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioTemplateApplicationService;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.application.support.StudioPreviewBundleCache;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Studio REST 兼容入口委派 Action Gateway 的投影验收：
 * 写入口只经 StudioWriteActionPort 走网关、幂等键/确认码来自请求头、失败如实返回并带回执。
 */
@Tag("local")
class StudioRestActionDelegationTest {

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static void bindHeaders(String requestKey, String confirmCode) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (requestKey != null) {
            request.addHeader("X-Request-Key", requestKey);
        }
        if (confirmCode != null) {
            request.addHeader("X-Confirm-Code", confirmCode);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageUpdateDelegatesToGatewayWithHeadersAndNeverBypassesService() {
        bindHeaders("rk-1", "cc-1");
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.page.update"), anyMap(), eq("rk-1"), eq("cc-1")))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("revision", 4)));
        StudioPageController controller = new StudioPageController(pageService, port);

        StudioPage entity = new StudioPage().setId(11L).setRevision(3).setContent("{\"nodes\":[]}");
        R<Integer> response = controller.edit(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(4, response.getData());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.page.update"), args.capture(), eq("rk-1"), eq("cc-1"));
        assertEquals("11", args.getValue().get("pageId"));
        assertEquals(3, args.getValue().get("revision"));
        assertEquals("{\"nodes\":[]}", args.getValue().get("content"));
        verifyNoInteractions(pageService);
    }

    @Test
    void pendingConfirmationFailsWithReceiptAndNeverFakesSuccess() {
        bindHeaders(null, null);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.page.update"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 77L,
                        "confirmCode", "HITL-abc"));
        StudioPageController controller = new StudioPageController(pageService, port);

        R<?> response = controller.edit(new StudioPage().setId(11L).setRevision(3));

        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("77"));
        @SuppressWarnings("unchecked")
        Map<String, Object> receipt = (Map<String, Object>) response.getData();
        assertEquals("PENDING_CONFIRMATION", receipt.get("status"));
        assertEquals(77L, receipt.get("hitlId"));
        assertEquals("HITL-abc", receipt.get("confirmCode"));
        verifyNoInteractions(pageService);
    }

    @Test
    void deniedDelegationFailsWithGatewayMessage() {
        bindHeaders(null, null);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.page.update"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_FORBIDDEN",
                        "message", "无权调用 Action: studio.page.update"));
        StudioPageController controller = new StudioPageController(pageService, port);

        R<?> response = controller.edit(new StudioPage().setId(11L).setRevision(3));

        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("无权调用 Action"));
        verifyNoInteractions(pageService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagePatchMapsJsonNodesIntoGatewayArgs() throws Exception {
        bindHeaders("rk-patch", null);
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.page.patch"), anyMap(), eq("rk-patch"), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("revision", 4)));
        StudioPageController controller = new StudioPageController(pageService, port);

        JsonMapper jackson3 = JsonMapper.builder().build();
        StudioPagePatchRequest body = new StudioPagePatchRequest();
        body.setId("11");
        body.setRevision(3);
        body.setUpserts(List.of(jackson3.readTree("{\"id\":\"n1\",\"name\":\"新节点\"}")));
        body.setDeletes(List.of("n2"));
        body.setView(jackson3.readTree("{\"x\":1,\"y\":2,\"zoom\":1}"));

        R<Integer> response = controller.patch(body);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(4, response.getData());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.page.patch"), args.capture(), eq("rk-patch"), isNull());
        Map<String, Object> captured = args.getValue();
        assertEquals("11", captured.get("pageId"));
        assertEquals(3, captured.get("revision"));
        List<Map<String, Object>> upserts = (List<Map<String, Object>>) captured.get("upserts");
        assertEquals(1, upserts.size());
        assertEquals("n1", upserts.get(0).get("id"));
        assertEquals(List.of("n2"), captured.get("deletes"));
        Map<String, Object> view = (Map<String, Object>) captured.get("view");
        assertEquals(1, ((Number) view.get("x")).intValue());
        assertEquals(1, ((Number) view.get("zoom")).intValue());
        verifyNoInteractions(pageService);
    }

    @Test
    void templateCreateRebuildsSavedTemplateFromGatewayReceipt() {
        bindHeaders(null, null);
        StudioTemplateApplicationService templateService = mock(StudioTemplateApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.template.create"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "templateId", "88", "name", "模板A", "scope", "page")));
        StudioTemplateController controller = new StudioTemplateController(templateService, port);

        StudioTemplate entity = new StudioTemplate().setName("模板A").setScope("page")
                .setContent("{\"nodes\":[]}");
        R<StudioTemplate> response = controller.add(entity);

        assertEquals(R.SUCCESS, response.getCode());
        StudioTemplate saved = response.getData();
        assertNotNull(saved);
        assertEquals(88L, saved.getId());
        assertEquals("模板A", saved.getName());
        assertEquals("page", saved.getScope());
        assertEquals("{\"nodes\":[]}", saved.getContent());
        assertEquals("local", saved.getSource());
        assertEquals("active", saved.getStatus());
        assertEquals("", saved.getItemId());
        assertNotNull(saved.getCreateTime());
        verifyNoInteractions(templateService);
    }

    @Test
    void variableSaveRebuildsEntitiesAndRestoresTempId() {
        bindHeaders(null, null);
        StudioVariableApplicationService variableService = mock(StudioVariableApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.variable.save"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of("items", List.of(Map.of(
                        "variableId", "501", "projectId", "7", "scope", "global", "name", "品牌色",
                        "value", "#fff", "valueType", "color", "sortNo", 0, "revision", 0,
                        "updateTime", "2026-12-27 11:00")))));
        StudioVariableController controller = new StudioVariableController(variableService, port);

        StudioVariableBatchRequest body = new StudioVariableBatchRequest();
        body.setProjectId("7");
        StudioVariableBatchRequest.StudioVariableUpsertItem item =
                new StudioVariableBatchRequest.StudioVariableUpsertItem();
        item.setTempId("t-1");
        item.setScope("global");
        item.setName("品牌色");
        item.setValue("#fff");
        item.setValueType("color");
        item.setSortNo(0);
        body.setUpserts(List.of(item));

        R<List<StudioVariable>> response = controller.batchSave(body);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(1, response.getData().size());
        StudioVariable saved = response.getData().get(0);
        assertEquals(501L, saved.getId());
        assertEquals(7L, saved.getProjectId());
        assertEquals("品牌色", saved.getName());
        assertEquals("t-1", saved.getTempId());
        assertEquals(LocalDateTime.of(2026, 12, 27, 11, 0), saved.getUpdateTime());
        verifyNoInteractions(variableService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageCreateDelegatesLegacyFieldsAndReturnsCanvasId() {
        bindHeaders("rk-page", "cc-page");
        StudioPageApplicationService pageService = mock(StudioPageApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.page.create"), anyMap(), eq("rk-page"), eq("cc-page")))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "pageId", "120", "pageName", "首页", "canvasId", "33", "created", true)));
        StudioPageController controller = new StudioPageController(pageService, port);

        StudioPage entity = new StudioPage().setProjectId(7L).setPageName("首页")
                .setWidth(1440).setHeight(900).setCanvasId(33L).setSortOrder(2)
                .setContent("{\"nodes\":[]}").setBackground("#fff");
        R<String> response = controller.add(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals("120", response.getData());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.page.create"), args.capture(), eq("rk-page"), eq("cc-page"));
        Map<String, Object> captured = args.getValue();
        assertEquals("7", captured.get("projectId"));
        assertEquals("首页", captured.get("pageName"));
        assertEquals(1440, captured.get("width"));
        assertEquals(900, captured.get("height"));
        assertEquals("33", captured.get("canvasId"));
        assertEquals(2, captured.get("sortOrder"));
        assertEquals("{\"nodes\":[]}", captured.get("content"));
        assertEquals("#fff", captured.get("background"));
        verifyNoInteractions(pageService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void versionCreateDelegatesSnapshotModeWithoutPageId() {
        bindHeaders("rk-ver", null);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.version.create"), anyMap(), eq("rk-ver"), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "versionId", "900", "pageId", "", "versionLabel", "v1", "created", true)));
        StudioVersionController controller = new StudioVersionController(versionService, port);

        StudioVersion entity = new StudioVersion().setProjectId(7L).setVersionLabel("v1")
                .setSnapshot("{\"nodes\":[],\"components\":[],\"tokenCollections\":[]}").setNodeCount(3);
        R<String> response = controller.add(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals("900", response.getData());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.version.create"), args.capture(), eq("rk-ver"), isNull());
        Map<String, Object> captured = args.getValue();
        assertEquals("7", captured.get("projectId"));
        assertFalse(captured.containsKey("pageId"), "pageId 缺省时不应传给网关，由契约允许省略");
        assertEquals("v1", captured.get("versionLabel"));
        assertEquals("{\"nodes\":[],\"components\":[],\"tokenCollections\":[]}", captured.get("snapshot"));
        assertEquals(3, captured.get("nodeCount"));
        verifyNoInteractions(versionService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void versionCreatePassesPageIdWhenPresent() {
        bindHeaders(null, null);
        StudioVersionApplicationService versionService = mock(StudioVersionApplicationService.class);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.version.create"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "versionId", "901", "pageId", "55", "versionLabel", "v2", "created", true)));
        StudioVersionController controller = new StudioVersionController(versionService, port);

        R<String> response = controller.add(new StudioVersion().setProjectId(7L).setPageId(55L)
                .setVersionLabel("v2").setSnapshot("{\"nodes\":[]}").setNodeCount(0));

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals("901", response.getData());
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.version.create"), args.capture(), isNull(), isNull());
        assertEquals("55", args.getValue().get("pageId"));
        verifyNoInteractions(versionService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void projectCreateDelegatesLegacyFieldsAndEvictsNewProject() {
        bindHeaders("rk-project", null);
        StudioProjectApplicationService projectService = mock(StudioProjectApplicationService.class);
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);
        StudioPreviewBundleCache bundleCache = new StudioPreviewBundleCache(projectService, cacheManager);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.project.create"), anyMap(), eq("rk-project"), isNull()))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "projectId", "2100402580249108482", "projectName", "新项目",
                        "projectType", "design", "created", true)));
        StudioProjectController controller = new StudioProjectController(projectService, bundleCache, port);

        StudioProject entity = new StudioProject().setProjectName("新项目").setProjectType("design")
                .setDescription("说明").setLibraryJson("{\"assets\":[]}")
                .setCanvasWidth(1920).setCanvasHeight(1080).setStatus("0")
                .setCoverUrl("https://example.com/cover.png").setStarred("1");
        R<String> response = controller.add(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals("2100402580249108482", response.getData());
        verify(cache).evict(2100402580249108482L);
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.project.create"), args.capture(), eq("rk-project"), isNull());
        Map<String, Object> captured = args.getValue();
        assertEquals("新项目", captured.get("projectName"));
        assertEquals("design", captured.get("projectType"));
        assertEquals("说明", captured.get("description"));
        assertEquals("{\"assets\":[]}", captured.get("libraryJson"));
        assertEquals(1920, captured.get("canvasWidth"));
        assertEquals(1080, captured.get("canvasHeight"));
        assertEquals("0", captured.get("status"));
        assertEquals("https://example.com/cover.png", captured.get("coverUrl"));
        assertEquals("1", captured.get("starred"));
        verifyNoInteractions(projectService);
    }

    @Test
    void projectCreatePendingFailsWithReceiptAndDoesNotEvict() {
        bindHeaders(null, null);
        StudioProjectApplicationService projectService = mock(StudioProjectApplicationService.class);
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);
        StudioPreviewBundleCache bundleCache = new StudioPreviewBundleCache(projectService, cacheManager);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.project.create"), anyMap(), isNull(), isNull()))
                .thenReturn(Map.of("status", "PENDING_CONFIRMATION", "hitlId", 88L,
                        "confirmCode", "HITL-xyz"));
        StudioProjectController controller = new StudioProjectController(projectService, bundleCache, port);

        R<String> response = controller.add(new StudioProject().setProjectName("待确认项目"));

        assertEquals(R.FAIL, response.getCode());
        assertTrue(response.getMsg().contains("88"));
        verify(cache, never()).evict(anyLong());
        verifyNoInteractions(projectService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void projectEditDelegatesWithHeadersAndEvictsOnSuccess() {
        bindHeaders("rk-edit", "cc-edit");
        StudioProjectApplicationService projectService = mock(StudioProjectApplicationService.class);
        Cache cache = mock(Cache.class);
        CacheManager cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(StudioCacheConfig.PREVIEW_BUNDLE_CACHE)).thenReturn(cache);
        StudioPreviewBundleCache bundleCache = new StudioPreviewBundleCache(projectService, cacheManager);
        StudioWriteActionPort port = mock(StudioWriteActionPort.class);
        when(port.invoke(eq("studio.project.update"), anyMap(), eq("rk-edit"), eq("cc-edit")))
                .thenReturn(Map.of("status", "SUCCESS", "result", Map.of(
                        "projectId", "2100402580249108482", "revision", 5, "updated", true)));
        StudioProjectController controller = new StudioProjectController(projectService, bundleCache, port);

        StudioProject entity = new StudioProject().setId(2100402580249108482L).setRevision(4)
                .setProjectName("改名").setLibraryJson("{\"assets\":[]}")
                .setCanvasWidth(1440).setCanvasHeight(900).setStatus("0");
        R<Integer> response = controller.edit(entity);

        assertEquals(R.SUCCESS, response.getCode());
        assertEquals(5, response.getData());
        verify(cache).evict(2100402580249108482L);
        ArgumentCaptor<Map<String, Object>> args = ArgumentCaptor.forClass(Map.class);
        verify(port).invoke(eq("studio.project.update"), args.capture(), eq("rk-edit"), eq("cc-edit"));
        Map<String, Object> captured = args.getValue();
        assertEquals("2100402580249108482", captured.get("projectId"));
        assertEquals(4, captured.get("revision"));
        assertEquals("改名", captured.get("projectName"));
        assertEquals("{\"assets\":[]}", captured.get("libraryJson"));
        assertEquals(1440, captured.get("canvasWidth"));
        assertEquals(900, captured.get("canvasHeight"));
        assertEquals("0", captured.get("status"));
        verifyNoInteractions(projectService);
    }
}
