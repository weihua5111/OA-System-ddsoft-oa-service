package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiNodeType;
import org.flowengine.studio.domain.ai.generation.DraftNavigationEvent;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-09 WP1 验收：新建页面 / 新建项目目标草稿创建与应用
 * （同事务创建项目/页面 + 写入 UI Document + 版本快照 + 页面跳转事件 + CAS 回填 + 越权/幂等拒绝）。
 * 20261227-chenweihua
 */
@Tag("local")
class StudioAiTargetDraftApplicationServiceTest {

    private static final String TENANT = "000000";
    private static final Long USER = 1001L;
    private static final ObjectMapper JSON = new ObjectMapper();

    private StudioAiDraftRepository draftRepository;
    private StudioPageApplicationService pageService;
    private StudioVersionApplicationService versionService;
    private StudioAccessGuard accessGuard;
    private StudioProjectApplicationService projectService;
    private StudioEventApplicationService eventService;
    private StudioVariableApplicationService variableService;
    private StudioAiDraftApplicationService service;

    @BeforeEach
    void setUp() {
        draftRepository = mock(StudioAiDraftRepository.class);
        pageService = mock(StudioPageApplicationService.class);
        versionService = mock(StudioVersionApplicationService.class);
        accessGuard = mock(StudioAccessGuard.class);
        projectService = mock(StudioProjectApplicationService.class);
        eventService = mock(StudioEventApplicationService.class);
        variableService = mock(StudioVariableApplicationService.class);
        service = new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
        service.bindTargetDependencies(projectService, eventService, variableService);
    }

    @Test
    void createNewProjectDraftBuildsPagesEventsAndStartPointPreview() throws Exception {
        StudioAiDraft draft = service.createTargetDraft(TENANT, USER, false, "NEW_PROJECT", null,
                "订单管理", "design", "订单模块演示", "p1", "做一个订单管理模块",
                List.of(
                        new DraftPagePlan("list", "订单列表", "list", List.of(node("n_title", "订单列表"))),
                        new DraftPagePlan("detail", "订单详情", "detail", List.of(node("n_title2", "订单详情")))),
                List.of(new DraftNavigationEvent("list", "btn_new", "click", "detail")),
                "tpl-1", "block-9");

        ArgumentCaptor<StudioAiDraft> captor = ArgumentCaptor.forClass(StudioAiDraft.class);
        verify(draftRepository).insert(captor.capture());
        StudioAiDraft saved = captor.getValue();
        assertEquals("NEW_PROJECT", saved.getTargetType());
        assertNull(saved.getProjectId());
        assertNull(saved.getPageId());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals(0, saved.getBaseRevision());
        assertEquals(1, saved.getVersion());
        assertEquals(String.valueOf(USER), saved.getCreatedBy());

        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        assertEquals("NEW_PROJECT", preview.get("targetType").asText());
        assertEquals("订单管理", preview.get("projectName").asText());
        assertEquals("design", preview.get("projectType").asText());
        assertEquals(2, preview.get("pages").size());
        assertEquals("list", preview.get("pages").get(0).get("key").asText());
        assertEquals("订单列表", preview.get("pages").get(0).get("name").asText());
        assertEquals(1, preview.get("pages").get(0).get("nodes").size());
        JsonNode firstNode = preview.get("pages").get(0).get("nodes").get(0);
        assertEquals("text", firstNode.get("type").asText(), "节点必须归一为画布 ComponentType 小写");
        assertEquals("订单列表", firstNode.get("props").get("text").asText());
        assertEquals(0, firstNode.get("zIndex").asInt());
        assertEquals(1, firstNode.get("opacity").asDouble());
        assertEquals(1, preview.get("events").size());
        assertEquals("list", preview.get("events").get(0).get("from").asText());
        assertEquals("btn_new", preview.get("events").get(0).get("nodeId").asText());
        assertEquals("detail", preview.get("events").get(0).get("to").asText());
        assertEquals("tpl-1", preview.get("startPoint").get("templateId").asText());
        assertEquals("block-9", preview.get("startPoint").get("blockId").asText());
        assertEquals(2, preview.get("added").asInt());
        assertEquals(2, preview.get("nodeCount").asInt());

        JsonNode result = JSON.readTree(draft.getResultJson());
        assertEquals("NEW_PROJECT", result.get("targetType").asText());
        assertEquals(2, result.get("pages").size());
        assertEquals("tpl-1", result.get("startPoint").get("templateId").asText());
        verify(accessGuard, never()).assertAccessibleOwned(any(), any(), anyBoolean());
    }

    @Test
    void createNewPageDraftRequiresAccessibleProjectAndValidatesModuleInput() {
        service.createTargetDraft(TENANT, USER, false, "NEW_PAGE", 5L, null, null, null, "p1", "新建页面",
                List.of(new DraftPagePlan("main", "新页面", "page", List.of(node("n1", "标题")))),
                List.of(), null, null);
        verify(accessGuard).assertAccessibleOwned(5L, USER, false);

        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "NEW_PAGE",
                null, null, null, null, "p1", "新建页面",
                List.of(new DraftPagePlan("main", "新页面", "page", List.of(node("n1", "标题")))), List.of(),
                null, null));
        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "NEW_PROJECT",
                null, " ", "design", null, "p1", "新建项目",
                List.of(new DraftPagePlan("main", "首页", "page", List.of(node("n1", "标题")))), List.of(),
                null, null));
        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "NEW_PROJECT",
                null, "订单管理", "design", null, "p1", "空页面", List.of(), List.of(), null, null));
        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "NEW_PROJECT",
                null, "订单管理", "design", null, "p1", "重复key",
                List.of(new DraftPagePlan("main", "首页", "page", List.of(node("n1", "标题"))),
                        new DraftPagePlan("main", "详情", "detail", List.of(node("n2", "详情")))),
                List.of(), null, null));
        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "NEW_PROJECT",
                null, "订单管理", "design", null, "p1", "悬空事件",
                List.of(new DraftPagePlan("main", "首页", "page", List.of(node("n1", "标题")))),
                List.of(new DraftNavigationEvent("main", "n1", "click", "ghost")), null, null));
        assertThrows(ServiceException.class, () -> service.createTargetDraft(TENANT, USER, false, "PAGE_PATCH",
                5L, null, null, null, "p1", "旧模式", List.of(), List.of(), null, null));
    }

    @Test
    void applyNewProjectCreatesProjectPagesSnapshotsAndNavigationEvents() throws Exception {
        StudioAiDraft draft = newProjectDraft(31L);
        when(draftRepository.selectById(31L)).thenReturn(draft);
        when(projectService.createOwned(TENANT, USER, "订单管理", "design", "说明"))
                .thenReturn(new StudioProject().setId(700L).setProjectName("订单管理"));
        when(pageService.selectListByProject(700L)).thenReturn(List.of(
                new StudioPage().setId(701L).setProjectId(700L).setRevision(0).setSortOrder(1).setPageName("页面 1")));
        when(pageService.updateOwned(eq(TENANT), eq(USER), eq(false), eq(701L), eq(0), eq("订单列表"),
                eq(1440), eq(900), eq(null), anyString())).thenReturn(1);
        when(pageService.createOwned(eq(TENANT), eq(USER), eq(700L), eq("订单详情"), eq(1440), eq(900),
                eq(null), eq(null), anyString(), eq(null)))
                .thenReturn(new StudioPage().setId(702L).setProjectId(700L).setRevision(0));
        when(versionService.createSnapshotOwned(eq(TENANT), eq(USER), eq(false), eq(700L), anyLong(), anyString()))
                .thenReturn(801L, 802L);
        when(eventService.batchSaveOwned(eq(TENANT), eq(USER), eq(false), any(StudioEventBatchRequest.class)))
                .thenReturn(List.of());
        when(draftRepository.markAppliedTarget(31L, 1, 700L, 701L, 1, 801L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 31L, null, "发布");

        assertEquals("APPLIED", out.get("status"));
        assertEquals("NEW_PROJECT", out.get("targetType"));
        assertEquals("700", out.get("projectId"));
        assertEquals("701", out.get("pageId"));
        assertEquals(1, out.get("revision"));
        assertEquals("801", out.get("appliedVersionId"));
        assertFalse(out.containsKey("rollbackVersionId"), "新建目标无应用前快照，不应返回回退版本");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pages = (List<Map<String, Object>>) out.get("pages");
        assertEquals(2, pages.size());
        assertEquals("list", pages.get(0).get("key"));
        assertEquals("701", pages.get(0).get("pageId"));
        assertEquals("detail", pages.get(1).get("key"));
        assertEquals("702", pages.get(1).get("pageId"));

        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        verify(pageService).updateOwned(eq(TENANT), eq(USER), eq(false), eq(701L), eq(0), eq("订单列表"),
                eq(1440), eq(900), eq(null), contentCaptor.capture());
        JsonNode updatedContent = JSON.readTree(contentCaptor.getValue());
        assertEquals("订单列表", updatedContent.get("nodes").get(0).get("props").get("text").asText());

        ArgumentCaptor<StudioEventBatchRequest> eventCaptor =
                ArgumentCaptor.forClass(StudioEventBatchRequest.class);
        verify(eventService).batchSaveOwned(eq(TENANT), eq(USER), eq(false), eventCaptor.capture());
        StudioEventBatchRequest eventReq = eventCaptor.getValue();
        assertEquals("700", eventReq.getProjectId());
        assertEquals("701", eventReq.getPageId());
        assertEquals(1, eventReq.getUpserts().size());
        StudioEventBatchRequest.StudioEventUpsertItem item = eventReq.getUpserts().get(0);
        assertEquals("component", item.getScope());
        assertEquals("btn_new", item.getNodeId());
        assertEquals("click", item.getTrigger());
        JsonNode actions = JSON.readTree(item.getActions());
        assertEquals("navigate", actions.get(0).get("type").asText());
        assertEquals("702", actions.get(0).get("targetId").asText(), "跳转目标必须映射为新建详情页 ID");

        verify(versionService, times(2)).createSnapshotOwned(eq(TENANT), eq(USER), eq(false), eq(700L),
                anyLong(), anyString());
        verify(projectService).createOwned(TENANT, USER, "订单管理", "design", "说明");
        // 草稿不含协议 variables → 变量运行期服务不得被调用（no-op）
        verify(variableService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
        assertEquals(0, out.get("appliedDataSources"));
        assertEquals(0, out.get("appliedEvents"));
        assertEquals(0, out.get("appliedVariables"));
        verify(draftRepository).markAppliedTarget(31L, 1, 700L, 701L, 1, 801L);
    }

    @Test
    void applyNewPageCreatesPageUnderExistingProject() {
        StudioAiDraft draft = newPageDraft(32L, 5L, 2);
        when(draftRepository.selectById(32L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.createOwned(eq(TENANT), eq(USER), eq(5L), eq("新页面"), eq(1440), eq(900),
                eq(null), eq(null), anyString(), eq(null)))
                .thenReturn(new StudioPage().setId(91L).setProjectId(5L).setRevision(0));
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 91L, "新建 · 新页面")).thenReturn(911L);
        when(draftRepository.markAppliedTarget(32L, 2, 5L, 91L, 0, 911L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 32L, null, "新建");

        assertEquals("APPLIED", out.get("status"));
        assertEquals("NEW_PAGE", out.get("targetType"));
        assertEquals("5", out.get("projectId"));
        assertEquals("91", out.get("pageId"));
        verify(projectService, never()).createOwned(any(), any(), any(), any(), any());
        verify(eventService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
        verify(variableService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
        verify(draftRepository).markAppliedTarget(32L, 2, 5L, 91L, 0, 911L);
    }

    @Test
    void applyNewProjectRejectsNonCreatorAndCasConflictRollsBack() {
        StudioAiDraft foreign = newProjectDraft(33L);
        foreign.setCreatedBy("999");
        when(draftRepository.selectById(33L)).thenReturn(foreign);
        ServiceException denied = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 33L, null, null));
        assertTrue(denied.getMessage().contains("无权访问"));
        verify(projectService, never()).createOwned(any(), any(), any(), any(), any());

        StudioAiDraft draft = newProjectDraft(34L);
        when(draftRepository.selectById(34L)).thenReturn(draft);
        when(projectService.createOwned(TENANT, USER, "订单管理", "design", "说明"))
                .thenReturn(new StudioProject().setId(700L));
        when(pageService.selectListByProject(700L)).thenReturn(List.of(
                new StudioPage().setId(701L).setProjectId(700L).setRevision(0).setSortOrder(1)));
        when(pageService.updateOwned(eq(TENANT), eq(USER), eq(false), eq(701L), eq(0), eq("订单列表"),
                eq(1440), eq(900), eq(null), anyString())).thenReturn(1);
        when(pageService.createOwned(eq(TENANT), eq(USER), eq(700L), eq("订单详情"), eq(1440), eq(900),
                eq(null), eq(null), anyString(), eq(null)))
                .thenReturn(new StudioPage().setId(702L).setProjectId(700L).setRevision(0));
        when(versionService.createSnapshotOwned(eq(TENANT), eq(USER), eq(false), eq(700L), anyLong(), anyString()))
                .thenReturn(801L, 802L);
        when(draftRepository.markAppliedTarget(34L, 1, 700L, 701L, 1, 801L)).thenReturn(0);

        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 34L, null, "发布"));
        assertTrue(conflict.getMessage().contains("其他会话处理"), "CAS 失败必须抛异常让事务整体回滚");
    }

    @Test
    void applyRejectsAlreadyProcessedDraftAndRollbackWithoutSnapshot() {
        StudioAiDraft applied = newProjectDraft(35L);
        applied.setStatus("APPLIED");
        when(draftRepository.selectById(35L)).thenReturn(applied);
        assertThrows(ServiceException.class, () -> service.applyOwned(TENANT, USER, false, 35L, null, null));

        StudioAiDraft appliedNew = newProjectDraft(36L);
        appliedNew.setStatus("APPLIED").setProjectId(700L).setRollbackVersionId(null);
        when(draftRepository.selectById(36L)).thenReturn(appliedNew);
        doNothing().when(accessGuard).assertAccessibleOwned(700L, USER, false);
        ServiceException rollback = assertThrows(ServiceException.class,
                () -> service.rollbackOwned(TENANT, USER, false, 36L));
        assertTrue(rollback.getMessage().contains("缺少应用前快照"));
    }

    private static AiGeneratedNode node(String id, String text) {
        return new AiGeneratedNode(id, AiNodeType.TEXT, null, "节点" + id, 10, 10, 200, 32, 0,
                Map.of("color", "#111827", "fontSize", 16), Map.of("text", text));
    }

    private static String previewJson(String targetType, Long projectId) throws Exception {
        StringBuilder pages = new StringBuilder();
        pages.append("[{\"key\":\"list\",\"name\":\"订单列表\",\"role\":\"list\",\"width\":1440,\"height\":900,")
                .append("\"nodes\":[{\"id\":\"n_title\",\"type\":\"text\",\"name\":\"标题\",\"left\":10,\"top\":10,")
                .append("\"width\":200,\"height\":32,\"rotate\":0,\"zIndex\":0,\"locked\":false,\"hidden\":false,")
                .append("\"radius\":0,\"opacity\":1,\"parentId\":null,\"groupId\":null,\"style\":{},")
                .append("\"props\":{\"text\":\"订单列表\"}},{\"id\":\"btn_new\",\"type\":\"button\",")
                .append("\"name\":\"新建\",\"left\":10,\"top\":60,\"width\":100,\"height\":32,\"rotate\":0,")
                .append("\"zIndex\":0,\"locked\":false,\"hidden\":false,\"radius\":0,\"opacity\":1,")
                .append("\"parentId\":null,\"groupId\":null,\"style\":{},\"props\":{\"text\":\"新建\"}}]},")
                .append("{\"key\":\"detail\",\"name\":\"订单详情\",\"role\":\"detail\",\"width\":1440,\"height\":900,")
                .append("\"nodes\":[{\"id\":\"n_detail\",\"type\":\"text\",\"name\":\"详情\",\"left\":10,\"top\":10,")
                .append("\"width\":200,\"height\":32,\"rotate\":0,\"zIndex\":0,\"locked\":false,\"hidden\":false,")
                .append("\"radius\":0,\"opacity\":1,\"parentId\":null,\"groupId\":null,\"style\":{},\"props\":{}}]}]");
        String events = "[{\"from\":\"list\",\"nodeId\":\"btn_new\",\"trigger\":\"click\",\"to\":\"detail\"}]";
        String projectPart = targetType.equals("NEW_PROJECT")
                ? "\"projectName\":\"订单管理\",\"projectType\":\"design\",\"description\":\"说明\","
                : "\"projectId\":" + projectId + ",";
        String json = "{\"targetType\":\"" + targetType + "\"," + projectPart
                + "\"baseRevision\":0,\"pages\":" + pages + ",\"events\":" + events + "}";
        JSON.readTree(json);
        return json;
    }

    private static StudioAiDraft newProjectDraft(Long id) {
        try {
            return new StudioAiDraft()
                    .setId(id)
                    .setProjectId(null)
                    .setPageId(null)
                    .setTargetType("NEW_PROJECT")
                    .setTaskType("UI_GENERATION")
                    .setUiMode("PAGE")
                    .setPrompt("订单管理")
                    .setBaseRevision(0)
                    .setStatus("DRAFT")
                    .setPreviewJson(previewJson("NEW_PROJECT", null))
                    .setResultJson("{\"targetType\":\"NEW_PROJECT\"}")
                    .setVersion(1)
                    .setCreatedBy(String.valueOf(USER));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static StudioAiDraft newPageDraft(Long id, Long projectId, int version) {
        try {
            String preview = "{\"targetType\":\"NEW_PAGE\",\"projectId\":" + projectId + ",\"baseRevision\":0,"
                    + "\"pages\":[{\"key\":\"main\",\"name\":\"新页面\",\"role\":\"page\",\"width\":1440,"
                    + "\"height\":900,\"nodes\":[{\"id\":\"n_title\",\"type\":\"text\",\"name\":\"标题\","
                    + "\"left\":10,\"top\":10,\"width\":200,\"height\":32,\"rotate\":0,\"style\":{},"
                    + "\"props\":{\"text\":\"新页面\"}}]}],\"events\":[]}";
            return new StudioAiDraft()
                    .setId(id)
                    .setProjectId(projectId)
                    .setPageId(null)
                    .setTargetType("NEW_PAGE")
                    .setTaskType("UI_GENERATION")
                    .setUiMode("PAGE")
                    .setPrompt("新页面")
                    .setBaseRevision(0)
                    .setStatus("DRAFT")
                    .setPreviewJson(preview)
                    .setResultJson("{\"targetType\":\"NEW_PAGE\"}")
                    .setVersion(version)
                    .setCreatedBy(String.valueOf(USER));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
