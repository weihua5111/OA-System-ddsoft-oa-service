package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiNodeType;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Studio AI 生成治理链（草稿 → 预览 → 应用 → 回退）领域服务验收。 */
@Tag("local")
class StudioAiDraftApplicationServiceTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;
    private static final ObjectMapper JSON = new ObjectMapper();

    private StudioAiDraftRepository draftRepository;
    private StudioPageApplicationService pageService;
    private StudioVersionApplicationService versionService;
    private StudioAccessGuard accessGuard;
    private StudioAiDraftApplicationService service;

    @BeforeEach
    void setUp() {
        draftRepository = mock(StudioAiDraftRepository.class);
        pageService = mock(StudioPageApplicationService.class);
        versionService = mock(StudioVersionApplicationService.class);
        accessGuard = mock(StudioAccessGuard.class);
        service = new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
    }

    @Test
    void createDraftInPageModePreviewsReplaceWithDeletesAndChangeCounts() throws Exception {
        StudioPage page = page(10L, 5L, 3, "{\"nodes\":[" + nodeJson("keep", "旧标题") + "," + nodeJson("gone", "旧") + "]}");
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);

        StudioAiDraft draft = service.createDraft(TENANT, USER, false, 10L, "p1", request(3, "新提示"),
                result(AiUiGenerationMode.PAGE, node("keep", "新标题", 2), node("new1", "新增", 1)));

        ArgumentCaptor<StudioAiDraft> captor = ArgumentCaptor.forClass(StudioAiDraft.class);
        verify(draftRepository).insert(captor.capture());
        assertEquals("DRAFT", draft.getStatus());
        assertEquals(3, draft.getBaseRevision());
        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        assertEquals("replace", preview.get("mode").asText());
        assertEquals(1, preview.get("added").asInt());
        assertEquals(1, preview.get("updated").asInt());
        assertEquals(1, preview.get("removed").asInt());
        assertEquals(2, preview.get("upserts").size());
        JsonNode firstUpsert = preview.get("upserts").get(0);
        assertEquals("text", firstUpsert.get("type").asText(), "画布节点类型必须与前端 ComponentType 一致（小写）");
        assertEquals("新标题", firstUpsert.get("props").get("text").asText());
        assertEquals(0, firstUpsert.get("zIndex").asInt());
        assertEquals(0, firstUpsert.get("radius").asInt());
        assertEquals(1, firstUpsert.get("opacity").asDouble());
        assertTrue(firstUpsert.get("style").isObject());
        assertEquals("gone", preview.get("deletes").get(0).asText());
        assertEquals(3, preview.get("changes").size());
        List<String> kinds = new java.util.ArrayList<>();
        preview.get("changes").forEach(c -> kinds.add(c.get("kind").asText()));
        assertTrue(kinds.contains("added") && kinds.contains("updated") && kinds.contains("removed"));
    }

    @Test
    void createDraftNormalizesAiStyleIntoCanvasPaintSchema() throws Exception {
        StudioPage page = page(10L, 5L, 1, null);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        // 模型常把 fill/stroke 写成裸颜色字符串；画布只认结构化 Paint，不归一会让节点透明不可见
        AiGeneratedNode card = new AiGeneratedNode("ai_card", AiNodeType.RECT, null, "AI卡片", 100, 100, 280, 140, 0,
                Map.of("fill", "#bbf7d0",
                        "stroke", "#0f172a",
                        "color", "#111827",
                        "fontSize", 14,
                        "shadow", List.of(Map.of("x", 0, "y", 2, "blur", 8, "spread", 0, "color", "#00000022")),
                        "script", "<script>alert(1)</script>"),
                Map.of("radius", 12, "opacity", 0.9));
        AiGeneratedNode gradient = new AiGeneratedNode("ai_grad", AiNodeType.RECT, null, "渐变", 10, 10, 120, 60, 0,
                Map.of("fill", Map.of("type", "linear", "angle", 90,
                                "stops", List.of(Map.of("pos", 0, "color", "#ffffff"), Map.of("pos", 1, "color", "#000000"))),
                        "stroke", Map.of("color", "#333333", "width", 2)),
                Map.of());
        AiGeneratedNode unsafeImage = new AiGeneratedNode("ai_img", AiNodeType.IMAGE, null, "图", 10, 10, 120, 60, 0,
                Map.of("fill", Map.of("type", "image", "url", "javascript:alert(1)", "fit", "cover")), Map.of());

        StudioAiDraft draft = service.createDraft(TENANT, USER, false, 10L, "p1", request(1, "绿色卡片"),
                result(AiUiGenerationMode.PAGE, card, gradient, unsafeImage));

        JsonNode upserts = JSON.readTree(draft.getPreviewJson()).get("upserts");
        JsonNode style = upserts.get(0).get("style");
        assertEquals("solid", style.get("fill").get("type").asText());
        assertEquals("#bbf7d0", style.get("fill").get("color").asText());
        assertEquals(1d, style.get("fill").get("opacity").asDouble());
        assertEquals("#0f172a", style.get("stroke").get("color").asText());
        assertEquals(1d, style.get("stroke").get("width").asDouble());
        assertEquals(14, style.get("fontSize").asInt());
        assertEquals(1, style.get("shadow").size());
        assertEquals(false, style.has("script"), "契约外样式键必须被丢弃");

        JsonNode gradStyle = upserts.get(1).get("style");
        assertEquals("linear", gradStyle.get("fill").get("type").asText());
        assertEquals(2, gradStyle.get("fill").get("stops").size());
        assertEquals(2d, gradStyle.get("stroke").get("width").asDouble());

        JsonNode imgStyle = upserts.get(2).get("style");
        assertEquals(false, imgStyle.has("fill"), "javascript: 图片地址必须被拒绝");
    }

    @Test
    void createDraftInLayoutModeOnlyMergesWithoutDeletes() throws Exception {
        StudioPage page = page(10L, 5L, 8, "{\"nodes\":[" + nodeJson("old", "保留") + "]}");
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);

        StudioAiDraft draft = service.createDraft(TENANT, USER, false, 10L, "p1", request(8, "局部调整"),
                result(AiUiGenerationMode.LAYOUT, node("new1", "新增", 1)));
        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        assertEquals("merge", preview.get("mode").asText());
        assertEquals(0, preview.get("deletes").size());
        assertEquals(0, preview.get("removed").asInt());
        assertEquals(1, preview.get("added").asInt());
    }

    @Test
    void createDraftClipsOverlongPromptAndRequiresUiTask() {
        StudioPage page = page(10L, 5L, 1, null);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        String longPrompt = "长".repeat(9000);
        service.createDraft(TENANT, USER, false, 10L, "p1", request(1, longPrompt),
                result(AiUiGenerationMode.PAGE, node("n1", "x", 1)));
        ArgumentCaptor<StudioAiDraft> captor = ArgumentCaptor.forClass(StudioAiDraft.class);
        verify(draftRepository).insert(captor.capture());
        assertEquals(8000, captor.getValue().getPrompt().length());

        AiGenerationResult copy = new AiGenerationResult(AiTaskType.COPYWRITING, null, List.of(),
                List.of(new org.flowengine.studio.domain.ai.AiCopyCandidate("标题", "正文")));
        assertThrows(ServiceException.class, () -> service.createDraft(TENANT, USER, false, 10L, "p1",
                request(1, "文案"), copy));
    }

    @Test
    void applyDraftTakesBeforeAndAfterSnapshotsAndPatchesPage() throws Exception {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 3, "{\"nodes\":[]}"));
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "应用前快照 · 首页改版")).thenReturn(101L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "首页改版")).thenReturn(102L);
        when(draftRepository.markApplied(21L, 2, 4, 101L, 102L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 21L, 3, "首页改版");

        assertEquals("APPLIED", out.get("status"));
        assertEquals(4, out.get("revision"));
        assertEquals("101", out.get("rollbackVersionId"));
        assertEquals("102", out.get("appliedVersionId"));
        verify(pageService).patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null));
    }

    @Test
    void applyRejectsStaleRevisionAndNeverWritesPage() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 4, "{\"nodes\":[]}"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 21L, null, null));
        assertTrue(ex.getMessage().contains("重新生成预览"));
        verify(pageService, never()).patchOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(), any());
        verify(versionService, never()).createSnapshotOwned(any(), any(), anyBoolean(), anyLong(), anyLong(), any());
    }

    @Test
    void applyRejectsExpectedRevisionMismatch() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 3, "{\"nodes\":[]}"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 21L, 2, null));
        assertTrue(ex.getMessage().contains("其他会话修改"));
        verify(pageService, never()).patchOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(), any());
    }

    @Test
    void applyRejectsWhenCasLosesAndTransactionRollsBack() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 3, "{\"nodes\":[]}"));
        when(versionService.createSnapshotOwned(any(), any(), anyBoolean(), anyLong(), anyLong(), any()))
                .thenReturn(101L, 102L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(draftRepository.markApplied(21L, 2, 4, 101L, 102L)).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 21L, null, "首页改版"));
        assertTrue(ex.getMessage().contains("其他会话处理"));
    }

    @Test
    void applyRejectsAlreadyProcessedDraft() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        draft.setStatus("APPLIED");
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);

        assertThrows(ServiceException.class, () -> service.applyOwned(TENANT, USER, false, 21L, null, null));
    }

    @Test
    void rollbackRestoresBeforeSnapshotAndMarksReverted() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        draft.setStatus("APPLIED").setRollbackVersionId(101L);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(versionService.restoreOwned(TENANT, USER, false, 101L)).thenReturn(5);
        when(draftRepository.markReverted(21L, 2, 5)).thenReturn(1);

        Map<String, Object> out = service.rollbackOwned(TENANT, USER, false, 21L);
        assertEquals("REVERTED", out.get("status"));
        assertEquals(5, out.get("revision"));
        verify(versionService).restoreOwned(TENANT, USER, false, 101L);
    }

    @Test
    void rollbackRequiresAppliedStatusAndSnapshot() {
        StudioAiDraft draft = appliedReadyDraft(21L, 10L, 5L, 3, 2);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);

        assertThrows(ServiceException.class, () -> service.rollbackOwned(TENANT, USER, false, 21L));

        draft.setStatus("APPLIED").setRollbackVersionId(null);
        assertThrows(ServiceException.class, () -> service.rollbackOwned(TENANT, USER, false, 21L));
    }

    @Test
    void getOwnedRejectsMissingDraft() {
        when(draftRepository.selectById(99L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.getOwned(TENANT, USER, false, 99L));
        verify(accessGuard, never()).assertAccessibleOwned(any(), any(), anyBoolean());
    }

    @Test
    void listOwnedClampsLimitAndValidatesPageOwnership() {
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 1, null));
        when(draftRepository.selectListByPage(5L, 10L, 50)).thenReturn(List.of());
        service.listOwned(TENANT, USER, false, 10L, 500);
        verify(draftRepository).selectListByPage(5L, 10L, 50);
    }

    private static StudioPage page(Long id, Long projectId, int revision, String content) {
        return new StudioPage().setId(id).setProjectId(projectId).setRevision(revision).setContent(content);
    }

    private static AiGenerationRequest request(int revision, String prompt) {
        return new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, prompt, "{}", "{}", 1024);
    }

    private static AiGenerationResult result(AiUiGenerationMode mode, AiGeneratedNode... nodes) {
        return new AiGenerationResult(AiTaskType.UI_GENERATION, mode, List.of(nodes), List.of());
    }

    private static AiGeneratedNode node(String id, String text, int left) {
        return new AiGeneratedNode(id, AiNodeType.TEXT, null, "节点" + id, left, 10, 120, 32, 0,
                Map.of(), Map.of("text", text));
    }

    private static String nodeJson(String id, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"TEXT\",\"parentId\":null,\"name\":\"旧节点\",\"left\":0,"
                + "\"top\":0,\"width\":100,\"height\":32,\"rotate\":0,\"props\":{\"text\":\"" + text + "\"}}";
    }

    private static StudioAiDraft appliedReadyDraft(Long id, Long pageId, Long projectId, int baseRevision, int version) {
        return new StudioAiDraft()
                .setId(id)
                .setPageId(pageId)
                .setProjectId(projectId)
                .setTaskType("UI_GENERATION")
                .setUiMode("PAGE")
                .setPrompt("首页改版")
                .setBaseRevision(baseRevision)
                .setStatus("DRAFT")
                .setPreviewJson("{\"mode\":\"replace\",\"upserts\":[{\"id\":\"n1\",\"name\":\"新按钮\"}],"
                        + "\"deletes\":[\"old\"]}")
                .setResultJson("{\"taskType\":\"UI_GENERATION\"}")
                .setVersion(version)
                .setCreatedBy(String.valueOf(USER));
    }
}