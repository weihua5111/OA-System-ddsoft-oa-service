package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.StudioAiApplicationService;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio AI 草稿 HTTP 入口验收：显式身份解析、JSON 解析与治理服务委派。 */
@Tag("local")
class StudioAiControllerDraftTest {

    private static final String TENANT = "t1";

    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private StudioAiDraftApplicationService draftService;
    private StudioAiController controller;

    @BeforeEach
    void setUp() {
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::isAdmin).thenReturn(false);
        draftService = mock(StudioAiDraftApplicationService.class);
        controller = new StudioAiController(mock(StudioAiApplicationService.class), draftService,
                mock(StudioAiConcurrencyGuard.class));
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
    }

    @Test
    void listAndDetailParseIdsAndProjectStructuredJson() {
        StudioAiDraft draft = draft();
        when(draftService.listOwned(TENANT, 1001L, false, 11L, 20)).thenReturn(List.of(draft));
        R<List<Map<String, Object>>> list = controller.drafts("11", 20);
        assertEquals("121", list.getData().get(0).get("draftId"));
        assertEquals(LocalDateTime.of(2026, 12, 25, 12, 0), list.getData().get(0).get("createTime"));

        when(draftService.getOwned(TENANT, 1001L, false, 121L)).thenReturn(draft);
        R<Map<String, Object>> detail = controller.draftDetail("121");
        assertEquals(Map.of("added", 1), detail.getData().get("preview"));
        assertEquals("DRAFT", detail.getData().get("status"));
        verify(draftService).listOwned(TENANT, 1001L, false, 11L, 20);
        verify(draftService).getOwned(TENANT, 1001L, false, 121L);
    }

    @Test
    void applyAndRollbackParseBodyAndDelegateWithApplicantIdentity() {
        when(draftService.applyOwned(TENANT, 1001L, false, 121L, 3, "首页改版"))
                .thenReturn(Map.of("status", "APPLIED", "revision", 4));
        R<Map<String, Object>> applied = controller.applyDraft("121",
                Map.of("revision", "3", "versionLabel", "首页改版"));
        assertEquals("APPLIED", applied.getData().get("status"));

        when(draftService.rollbackOwned(TENANT, 1001L, false, 121L))
                .thenReturn(Map.of("status", "REVERTED", "revision", 5));
        R<Map<String, Object>> reverted = controller.rollbackDraft("121");
        assertEquals("REVERTED", reverted.getData().get("status"));
        verify(draftService).applyOwned(TENANT, 1001L, false, 121L, 3, "首页改版");
        verify(draftService).rollbackOwned(TENANT, 1001L, false, 121L);
    }

    @Test
    void invalidPageIdFailsFast() {
        IllegalArgumentException ex = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> controller.drafts("not-a-number", 20));
        assertTrue(ex.getMessage().contains("pageId"));
    }

    private static StudioAiDraft draft() {
        return new StudioAiDraft()
                .setId(121L)
                .setProjectId(7L)
                .setPageId(11L)
                .setTaskType("UI_GENERATION")
                .setUiMode("PAGE")
                .setProviderId("p1")
                .setPrompt("首页改版")
                .setBaseRevision(3)
                .setStatus("DRAFT")
                .setResultJson("{\"taskType\":\"UI_GENERATION\"}")
                .setPreviewJson("{\"added\":1}")
                .setVersion(1)
                .setCreatedBy("1001")
                .setCreateTime(LocalDateTime.of(2026, 12, 25, 12, 0));
    }
}