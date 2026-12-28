package org.flowengine.web.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.ai.session.StudioAiSessionApplicationService;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-10 会话 Action 执行扩展验收：
 * 仅支持 studio.ai.session.{list,detail,reset}；入参解析/非法值明确失败；显式身份（租户/用户/管理员）
 * 透传到会话应用服务；返回视图经 toView 投影（JSONB 字段解析为对象/数组）。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioAiSessionActionExtensionTest {

    private static final String TENANT = "t1";
    private static final Long USER_ID = 1001L;

    private MockedStatic<LoginHelper> login;

    @AfterEach
    void tearDown() {
        if (login != null) {
            login.close();
            login = null;
        }
    }

    @Test
    void supportsOnlySessionActions() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);
        assertTrue(extension.supports("studio.ai.session.list"));
        assertTrue(extension.supports("studio.ai.session.detail"));
        assertTrue(extension.supports("studio.ai.session.reset"));
        assertFalse(extension.supports("studio.ai.generation.run"));
        assertFalse(extension.supports(null));
        verifyNoInteractions(service);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listParsesArgsAndDelegatesWithExplicitIdentity() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        mockAdmin(false);
        StudioAiSession session = session();
        when(service.listOwned(TENANT, USER_ID, false, 7L, 11L, "ACTIVE", 20)).thenReturn(List.of(session));
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);

        Map<String, Object> out = extension.execute("studio.ai.session.list",
                Map.of("projectId", "7", "pageId", "11", "status", "active", "limit", "20"), TENANT, USER_ID);

        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, items.size());
        assertEquals("s-1", items.get(0).get("sessionId"));
        assertEquals("1", items.get(0).get("id"));
        assertEquals("11", items.get(0).get("pageId"));
        assertEquals("7", items.get(0).get("projectId"));
        assertEquals(2, items.get(0).get("turnCount"));
        assertEquals(List.of("n_root"), items.get(0).get("selectedNodeIds"));
        assertEquals(Map.of("nodeIds", List.of("n_root")), items.get(0).get("selection"));
        assertEquals(Map.of(), items.get(0).get("lastPatch"));
        assertEquals(1, ((List<?>) items.get(0).get("history")).size());
        verify(service).listOwned(TENANT, USER_ID, false, 7L, 11L, "ACTIVE", 20);
    }

    @Test
    void listDefaultsAndInvalidArgsFailFast() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        mockAdmin(false);
        when(service.listOwned(eq(TENANT), eq(USER_ID), anyBoolean(), isNull(), isNull(), isNull(), anyInt()))
                .thenReturn(List.of());
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);

        Map<String, Object> out = extension.execute("studio.ai.session.list", null, TENANT, USER_ID);
        assertTrue(((List<?>) out.get("items")).isEmpty());
        verify(service).listOwned(TENANT, USER_ID, false, null, null, null, 20);

        ServiceException badProject = assertThrows(ServiceException.class, () -> extension.execute(
                "studio.ai.session.list", Map.of("projectId", "abc"), TENANT, USER_ID));
        assertTrue(badProject.getMessage().contains("projectId"));
        ServiceException badLimit = assertThrows(ServiceException.class, () -> extension.execute(
                "studio.ai.session.list", Map.of("limit", "many"), TENANT, USER_ID));
        assertTrue(badLimit.getMessage().contains("limit"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void detailDelegatesAndValidatesSessionId() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        mockAdmin(false);
        when(service.getOwned(TENANT, USER_ID, false, "s-1")).thenReturn(session());
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);

        Map<String, Object> view = extension.execute("studio.ai.session.detail", Map.of("sessionId", "s-1"),
                TENANT, USER_ID);

        assertEquals("s-1", view.get("sessionId"));
        assertEquals("ACTIVE", view.get("status"));
        assertEquals(1, ((List<?>) view.get("history")).size());
        verify(service).getOwned(TENANT, USER_ID, false, "s-1");

        ServiceException missing = assertThrows(ServiceException.class, () -> extension.execute(
                "studio.ai.session.detail", Map.of(), TENANT, USER_ID));
        assertTrue(missing.getMessage().contains("sessionId"));
    }

    @Test
    void resetDelegatesAndReturnsResetReceipt() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        mockAdmin(true);
        StudioAiSession reset = session().setHistoryJson("[]").setTurnCount(0).setSelectedNodeIdsJson("[]")
                .setSelectionJson("{}").setLastPatchJson(null);
        when(service.resetOwned(TENANT, USER_ID, true, "s-1")).thenReturn(reset);
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);

        Map<String, Object> out = extension.execute("studio.ai.session.reset", Map.of("sessionId", "s-1"),
                TENANT, USER_ID);

        assertEquals("s-1", out.get("sessionId"));
        assertEquals(true, out.get("reset"));
        assertEquals("ACTIVE", out.get("status"));
        Map<String, Object> sessionView = (Map<String, Object>) out.get("session");
        assertEquals(0, sessionView.get("turnCount"));
        assertEquals(List.of(), sessionView.get("history"));
        verify(service).resetOwned(TENANT, USER_ID, true, "s-1");
    }

    @Test
    void unsupportedActionAndMissingSessionIdFail() {
        StudioAiSessionApplicationService service = mock(StudioAiSessionApplicationService.class);
        mockAdmin(false);
        StudioAiSessionActionExtension extension = new StudioAiSessionActionExtension(service);

        ServiceException unsupported = assertThrows(ServiceException.class,
                () -> extension.execute("studio.ai.session.unknown", Map.of(), TENANT, USER_ID));
        assertTrue(unsupported.getMessage().contains("不支持的会话 Action"));

        ServiceException missing = assertThrows(ServiceException.class,
                () -> extension.execute("studio.ai.session.reset", Map.of(), TENANT, USER_ID));
        assertTrue(missing.getMessage().contains("sessionId"));
        verifyNoInteractions(service);
    }

    private void mockAdmin(boolean admin) {
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isAdmin).thenReturn(admin);
    }

    private static StudioAiSession session() {
        return new StudioAiSession()
                .setId(1L)
                .setSessionId("s-1")
                .setProjectId(7L)
                .setPageId(11L)
                .setUserId("1001")
                .setTitle("会话")
                .setSelectedNodeIdsJson("[\"n_root\"]")
                .setSelectionJson("{\"nodeIds\":[\"n_root\"]}")
                .setBaseRevision(3)
                .setLastDraftId(777L)
                .setLastPatchJson("{}")
                .setHistoryJson("[{\"turn\":1,\"instruction\":\"改\"}]")
                .setTurnCount(2)
                .setStatus("ACTIVE")
                .setCreatedBy("1001")
                .setCreateTime(LocalDateTime.of(2026, 12, 27, 10, 0))
                .setUpdateTime(LocalDateTime.of(2026, 12, 27, 10, 5));
    }
}
