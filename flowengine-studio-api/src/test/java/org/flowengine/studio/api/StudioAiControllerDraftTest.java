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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Studio AI 草稿 HTTP 入口验收：显式身份解析、JSON 解析与治理服务委派。 */
@Tag("local")
class StudioAiControllerDraftTest {

    private static final String TENANT = "t1";

    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private StudioAiDraftApplicationService draftService;
    private StudioAiDraftActionPort draftActionPort;
    private StudioAiController controller;

    @BeforeEach
    void setUp() {
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::isAdmin).thenReturn(false);
        draftService = mock(StudioAiDraftApplicationService.class);
        draftActionPort = mock(StudioAiDraftActionPort.class);
        controller = new StudioAiController(mock(StudioAiApplicationService.class), draftService,
                draftActionPort, mock(StudioAiConcurrencyGuard.class));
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
    void applyAndRollbackDelegateToActionGatewayAndProjectReceipt() {
        when(draftActionPort.apply("121", 3, "首页改版", "req-1", null)).thenReturn(Map.of(
                "status", "SUCCESS",
                "invocationId", 91L,
                "eventsPublished", List.of("StudioAiDraftApplied"),
                "result", Map.of("status", "APPLIED", "revision", 4)));
        R<Map<String, Object>> applied = controller.applyDraft("121",
                Map.of("revision", "3", "versionLabel", "首页改版", "requestKey", "req-1"));
        assertEquals(R.SUCCESS, applied.getCode());
        assertEquals("APPLIED", applied.getData().get("status"));
        assertEquals(91L, applied.getData().get("invocationId"));
        assertEquals(List.of("StudioAiDraftApplied"), applied.getData().get("eventsPublished"));

        when(draftActionPort.rollback("121", null, null)).thenReturn(Map.of(
                "status", "SUCCESS",
                "invocationId", 92L,
                "eventsPublished", List.of("StudioAiDraftReverted"),
                "result", Map.of("status", "REVERTED", "revision", 5)));
        R<Map<String, Object>> reverted = controller.rollbackDraft("121", null);
        assertEquals(R.SUCCESS, reverted.getCode());
        assertEquals("REVERTED", reverted.getData().get("status"));
        assertEquals(92L, reverted.getData().get("invocationId"));
        verify(draftActionPort).apply("121", 3, "首页改版", "req-1", null);
        verify(draftActionPort).rollback("121", null, null);
        // 写路径不得绕过 Action Gateway 直连领域服务
        verifyNoInteractions(draftService);
    }

    @Test
    void confirmCodeAndRequestKeyAreForwardedForHitlReplay() {
        when(draftActionPort.apply("121", 0, null, "req-hitl", "code-77")).thenReturn(Map.of(
                "status", "SUCCESS",
                "invocationId", 93L,
                "eventsPublished", List.of("StudioAiDraftApplied"),
                "result", Map.of("status", "APPLIED", "revision", 1)));
        controller.applyDraft("121", Map.of("revision", 0, "requestKey", "req-hitl", "confirmCode", "code-77"));
        verify(draftActionPort).apply("121", 0, null, "req-hitl", "code-77");

        when(draftActionPort.rollback("121", "req-rb", "code-88")).thenReturn(Map.of(
                "status", "SUCCESS",
                "invocationId", 94L,
                "eventsPublished", List.of("StudioAiDraftReverted"),
                "result", Map.of("status", "REVERTED", "revision", 2)));
        controller.rollbackDraft("121", Map.of("requestKey", "req-rb", "confirmCode", "code-88"));
        verify(draftActionPort).rollback("121", "req-rb", "code-88");
    }

    @Test
    void pendingHitlNeverFakesSuccessAndReturnsConfirmationInfo() {
        Map<String, Object> pending = Map.of(
                "status", "PENDING_CONFIRMATION",
                "hitlId", 77L,
                "confirmCode", "code-77");
        when(draftActionPort.apply("121", null, null, null, null)).thenReturn(pending);
        R<Map<String, Object>> response = controller.applyDraft("121", null);
        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("77"));
        assertEquals("PENDING_CONFIRMATION", response.getData().get("status"));
        assertEquals("code-77", response.getData().get("confirmCode"));
    }

    @Test
    void deniedPolicyNeverFakesSuccess() {
        when(draftActionPort.rollback("121", null, null))
                .thenReturn(Map.of("status", "DENIED", "message", "[POLICY_DENIED] 无权限"));
        R<Map<String, Object>> response = controller.rollbackDraft("121", null);
        assertTrue(response.getCode() != R.SUCCESS);
        assertTrue(response.getMsg().contains("POLICY_DENIED"));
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