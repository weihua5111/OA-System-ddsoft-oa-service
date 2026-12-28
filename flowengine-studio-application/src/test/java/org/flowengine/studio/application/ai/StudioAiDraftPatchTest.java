package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.ai.patch.PatchDraftPayload;
import org.flowengine.studio.application.ai.patch.RevisionConflictException;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-10 多轮补丁草稿落库验收（草稿层，不动页面）：
 * ① preview.mode=patch 且仅含 upserts/deletes/changes/patches 与变更统计，style 按画布白名单归一；
 * ② expectedBaseRevision 与页面当前 revision 不一致抛 RevisionConflictException 且不建草稿；
 * ③ 载荷校验（缺少/重复节点 id、空白删除 id、空载荷）明确拒绝。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Tag("local")
class StudioAiDraftPatchTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;
    private static final Long PAGE_ID = 10L;
    private static final Long PROJECT_ID = 5L;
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
    void createPatchDraftPersistsPatchPreviewAndNormalizesStyle() throws Exception {
        when(pageService.selectOwned(TENANT, USER, false, PAGE_ID))
                .thenReturn(new StudioPage().setId(PAGE_ID).setProjectId(PROJECT_ID).setRevision(3)
                        .setContent("{\"nodes\":[{\"id\":\"n_old\"},{\"id\":\"n_del\"}]}"));
        doNothing().when(accessGuard).assertAccessibleOwned(PROJECT_ID, USER, false);

        Map<String, Object> style = new LinkedHashMap<>();
        style.put("color", "#2563eb");
        style.put("fontSize", 18);
        style.put("bogusStyleKey", "hack");
        Map<String, Object> upsert = new LinkedHashMap<>();
        upsert.put("id", "n_old");
        upsert.put("type", "text");
        upsert.put("left", 10);
        upsert.put("top", 20);
        upsert.put("width", 100);
        upsert.put("height", 30);
        upsert.put("style", style);
        upsert.put("props", Map.of("text", "新文案"));
        List<Map<String, Object>> changes = List.of(
                Map.of("nodeId", "n_old", "kind", "updated", "fields", List.of("style", "props")),
                Map.of("nodeId", "n_del", "kind", "removed", "fields", List.of()));
        PatchDraftPayload payload = new PatchDraftPayload(List.of(upsert), List.of("n_del", "n_del"), changes,
                List.of("style:n_old", "props:n_old", "remove:n_del"), 0, 1, 1, 2);

        StudioAiDraft draft = service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, "mock:model-a",
                "把文字改一下", payload);

        ArgumentCaptor<StudioAiDraft> captor = ArgumentCaptor.forClass(StudioAiDraft.class);
        verify(draftRepository).insert(captor.capture());
        StudioAiDraft saved = captor.getValue();
        assertEquals("DRAFT", saved.getStatus());
        assertEquals("PAGE_PATCH", saved.getTargetType());
        assertEquals("UI_GENERATION", saved.getTaskType());
        assertEquals("PAGE", saved.getUiMode());
        assertEquals(PAGE_ID, saved.getPageId());
        assertEquals(PROJECT_ID, saved.getProjectId());
        assertEquals(3, saved.getBaseRevision().intValue());
        assertEquals("mock:model-a", saved.getProviderId());
        assertEquals("把文字改一下", saved.getPrompt());
        assertEquals("1001", saved.getCreatedBy());
        assertEquals(1, saved.getVersion().intValue());
        assertEquals(draft.getId(), saved.getId());

        JsonNode preview = JSON.readTree(saved.getPreviewJson());
        assertEquals("patch", preview.get("mode").asText());
        assertEquals(PAGE_ID.intValue(), preview.get("pageId").asLong());
        assertEquals(PROJECT_ID.intValue(), preview.get("projectId").asLong());
        assertEquals(3, preview.get("baseRevision").asInt());
        assertEquals(0, preview.get("added").asInt());
        assertEquals(1, preview.get("updated").asInt());
        assertEquals(1, preview.get("removed").asInt());
        assertEquals(2, preview.get("nodeCount").asInt());
        assertEquals(1, preview.get("upserts").size());
        JsonNode upsertNode = preview.get("upserts").get(0);
        assertEquals("n_old", upsertNode.get("id").asText());
        assertEquals("新文案", upsertNode.get("props").get("text").asText());
        JsonNode previewStyle = upsertNode.get("style");
        assertEquals("#2563eb", previewStyle.get("color").asText());
        assertEquals(18, previewStyle.get("fontSize").asInt());
        assertFalse(previewStyle.has("bogusStyleKey"), "白名单外 style 键不得落草稿预览");
        assertEquals(1, preview.get("deletes").size(), "重复删除 id 必须去重");
        assertEquals("n_del", preview.get("deletes").get(0).asText());
        assertEquals(3, preview.get("patches").size());
        assertEquals("style:n_old", preview.get("patches").get(0).asText());
        assertEquals(2, preview.get("changes").size());

        JsonNode result = JSON.readTree(saved.getResultJson());
        assertEquals("patch", result.get("mode").asText());
        assertEquals(3, result.get("baseRevision").asInt());
        assertEquals(0, result.get("nodes").size(), "补丁草稿 result 不携带整页节点列表");
    }

    @Test
    void expectedBaseRevisionMismatchThrowsConflictWithoutPersistingDraft() {
        when(pageService.selectOwned(TENANT, USER, false, PAGE_ID))
                .thenReturn(new StudioPage().setId(PAGE_ID).setProjectId(PROJECT_ID).setRevision(4)
                        .setContent("{\"nodes\":[]}"));
        doNothing().when(accessGuard).assertAccessibleOwned(PROJECT_ID, USER, false);
        PatchDraftPayload payload = new PatchDraftPayload(
                List.of(), List.of(), List.of(), List.of("remove:n_del"), 0, 0, 1, 1);

        RevisionConflictException error = assertThrows(RevisionConflictException.class,
                () -> service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, "mock:model-a", "改", payload));

        assertTrue(error.getMessage().contains("baseRevision=3"), error.getMessage());
        assertTrue(error.getMessage().contains("revision=4"), error.getMessage());
        verify(draftRepository, never()).insert(any());
    }

    @Test
    void rejectsInvalidPayloadWithoutPersistingDraft() {
        when(pageService.selectOwned(TENANT, USER, false, PAGE_ID))
                .thenReturn(new StudioPage().setId(PAGE_ID).setProjectId(PROJECT_ID).setRevision(3)
                        .setContent("{\"nodes\":[]}"));
        doNothing().when(accessGuard).assertAccessibleOwned(PROJECT_ID, USER, false);

        ServiceException nullPayload = assertThrows(ServiceException.class,
                () -> service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, null, "改", null));
        assertTrue(nullPayload.getMessage().contains("不能为空"));

        Map<String, Object> duplicateA = Map.of("id", "n_dup", "type", "text");
        PatchDraftPayload duplicate = new PatchDraftPayload(
                List.of(duplicateA, Map.of("id", "n_dup", "type", "text")),
                List.of(), List.of(), List.of(), 2, 0, 0, 2);
        ServiceException duplicateError = assertThrows(ServiceException.class,
                () -> service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, null, "改", duplicate));
        assertTrue(duplicateError.getMessage().contains("重复"), duplicateError.getMessage());

        PatchDraftPayload missingId = new PatchDraftPayload(
                List.of(Map.of("type", "text")), List.of(), List.of(), List.of(), 1, 0, 0, 1);
        ServiceException missingIdError = assertThrows(ServiceException.class,
                () -> service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, null, "改", missingId));
        assertTrue(missingIdError.getMessage().contains("缺少节点ID"), missingIdError.getMessage());

        PatchDraftPayload blankDelete = new PatchDraftPayload(
                List.of(), List.of(" "), List.of(), List.of(), 0, 0, 1, 1);
        ServiceException blankDeleteError = assertThrows(ServiceException.class,
                () -> service.createPatchDraft(TENANT, USER, false, PAGE_ID, 3, null, "改", blankDelete));
        assertTrue(blankDeleteError.getMessage().contains("删除节点"), blankDeleteError.getMessage());

        verify(draftRepository, never()).insert(any());
    }

    @Test
    void missingPageIdRejectedBeforePageLookup() {
        PatchDraftPayload payload = new PatchDraftPayload(
                List.of(), List.of(), List.of(), List.of("remove:n_del"), 0, 0, 1, 1);
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.createPatchDraft(TENANT, USER, false, null, 3, null, "改", payload));
        assertTrue(error.getMessage().contains("页面ID"), error.getMessage());
        verifyNoInteractions(pageService, draftRepository);
    }
}
