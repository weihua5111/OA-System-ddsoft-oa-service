package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.dev33.satoken.stp.StpUtil;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.StudioCollabApplicationService;
import org.flowengine.studio.application.StudioCommentApplicationService;
import org.flowengine.studio.application.StudioPreferenceApplicationService;
import org.flowengine.studio.application.StudioReleaseApplicationService;
import org.flowengine.studio.application.StudioViewSessionApplicationService;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.studio.application.StudioAssetApplicationService;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.application.StudioComponentApplicationService;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioQueryApplicationService;
import org.flowengine.studio.application.StudioTemplateApplicationService;
import org.flowengine.studio.application.StudioTokenCollectionApplicationService;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.model.entity.StudioTemplate;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/** Studio 第一批原生 AI Action 的网关委派与申请人身份传递验收。 */
@Tag("local")
class StudioActionGatewayTest {

    private static final String TENANT = "t1";
    private static final Long USER_ID = 1001L;

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private StudioProjectApplicationService projectService;
    private StudioPageApplicationService pageService;
    private StudioVersionApplicationService versionService;
    private StudioQueryApplicationService queryService;
    private StudioCanvasApplicationService canvasService;
    private StudioComponentApplicationService componentService;
    private StudioAssetApplicationService assetService;
    private StudioTemplateApplicationService templateService;
    private StudioTokenCollectionApplicationService tokenCollectionService;
    private StudioVariableApplicationService variableService;
    private StudioEventApplicationService eventService;
    private StudioAiDraftApplicationService aiDraftService;
    private StudioCommentApplicationService commentService;
    private StudioCollabApplicationService collabService;
    private StudioPreferenceApplicationService preferenceService;
    private StudioViewSessionApplicationService viewSessionService;
    private StudioReleaseApplicationService releaseService;
    private OaActionGatewayImpl gateway;

    @BeforeEach
    void setUp() {
        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn(String.valueOf(USER_ID));
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isAdmin).thenReturn(true);

        projectService = mock(StudioProjectApplicationService.class);
        pageService = mock(StudioPageApplicationService.class);
        versionService = mock(StudioVersionApplicationService.class);
        queryService = mock(StudioQueryApplicationService.class);
        canvasService = mock(StudioCanvasApplicationService.class);
        componentService = mock(StudioComponentApplicationService.class);
        assetService = mock(StudioAssetApplicationService.class);
        templateService = mock(StudioTemplateApplicationService.class);
        tokenCollectionService = mock(StudioTokenCollectionApplicationService.class);
        variableService = mock(StudioVariableApplicationService.class);
        eventService = mock(StudioEventApplicationService.class);
        aiDraftService = mock(StudioAiDraftApplicationService.class);
        commentService = mock(StudioCommentApplicationService.class);
        collabService = mock(StudioCollabApplicationService.class);
        preferenceService = mock(StudioPreferenceApplicationService.class);
        viewSessionService = mock(StudioViewSessionApplicationService.class);
        releaseService = mock(StudioReleaseApplicationService.class);
        gateway = new OaActionGatewayImpl(null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                projectService, pageService, versionService, queryService,
                canvasService, componentService, assetService, templateService, tokenCollectionService,
                variableService, eventService, aiDraftService, null, null,
                commentService, collabService, preferenceService, viewSessionService, releaseService);
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
        stp.close();
    }

    @Test
    void updateProjectDelegatesWithApplicantIdentityAndAdminFlag() {
        when(projectService.updateOwned(eq(TENANT), eq(USER_ID), eq(false), eq(7L), eq(4),
                eq("新名称"), eq("dashboard"), any(), any())).thenReturn(5);

        Map<String, Object> result = gateway.updateStudioProject(TENANT, USER_ID, false, 7L, 4,
                "新名称", "dashboard", null, null);

        assertEquals("7", result.get("projectId"));
        assertEquals(5, result.get("revision"));
        assertEquals(true, result.get("updated"));
        verify(projectService).updateOwned(TENANT, USER_ID, false, 7L, 4, "新名称", "dashboard", null, null);
    }

    @Test
    void updatePageDelegatesToDomainOwnedMethod() {
        when(pageService.updateOwned(TENANT, USER_ID, false, 11L, 3, "首页", 1280, 800,
                "transparent", "{\"nodes\":[]}")).thenReturn(4);

        Map<String, Object> result = gateway.updateStudioPage(TENANT, USER_ID, false, 11L, 3,
                "首页", 1280, 800, "transparent", "{\"nodes\":[]}");

        assertEquals("11", result.get("pageId"));
        assertEquals(4, result.get("revision"));
        assertEquals(true, result.get("updated"));
    }

    @Test
    void patchPageDelegatesPatchArguments() {
        List<Map<String, Object>> upserts = List.of(Map.of("id", "n1", "type", "text"));
        List<String> deletes = List.of("n2");
        Map<String, Object> view = Map.of("x", 1, "y", 2, "zoom", 1);
        when(pageService.patchOwned(TENANT, USER_ID, false, 11L, 3, upserts, deletes, view)).thenReturn(4);

        Map<String, Object> result = gateway.patchStudioPage(TENANT, USER_ID, false, 11L, 3,
                upserts, deletes, view);

        assertEquals("11", result.get("pageId"));
        assertEquals(4, result.get("revision"));
        assertEquals(true, result.get("patched"));
    }

    @Test
    void createVersionDelegatesToSnapshotService() {
        when(versionService.createSnapshotOwned(TENANT, USER_ID, false, 7L, 11L, "改版前")).thenReturn(88L);

        Map<String, Object> result = gateway.createStudioVersion(TENANT, USER_ID, false, 7L, 11L, "改版前");

        assertEquals("88", result.get("versionId"));
        assertEquals("7", result.get("projectId"));
        assertEquals("11", result.get("pageId"));
        assertEquals(true, result.get("created"));
    }

    @Test
    void restoreVersionDelegatesToOwnedRestore() {
        when(versionService.restoreOwned(TENANT, USER_ID, false, 88L)).thenReturn(6);

        Map<String, Object> result = gateway.restoreStudioVersion(TENANT, USER_ID, false, 88L);

        assertEquals("88", result.get("versionId"));
        assertEquals(6, result.get("revision"));
        assertEquals(true, result.get("restored"));
    }

    @Test
    void executeDispatchesStudioPagePatchAction() {
        when(pageService.patchOwned(eq(TENANT), eq(USER_ID), eq(true), eq(11L), eq(3),
                any(), any(), any())).thenReturn(4);

        Map<String, Object> result = gateway.execute("studio.page.patch", Map.of(
                "pageId", "11", "revision", 3,
                "upserts", List.of(Map.of("id", "n1", "type", "text")),
                "deletes", List.of()), TENANT, USER_ID);

        assertEquals("11", result.get("pageId"));
        assertEquals(4, result.get("revision"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void readQueriesDelegateToQueryServiceAndKeepOutputContract() {
        when(queryService.listProjects(TENANT, USER_ID, "改版", 10)).thenReturn(List.of(
                new StudioProject().setId(7L).setProjectName("改版").setCanvasWidth(1440).setCanvasHeight(900)
                        .setRevision(3).setCreateTime(LocalDateTime.of(2026, 12, 25, 10, 30))));
        Map<String, Object> listResult = gateway.listStudioProjects(TENANT, USER_ID, "改版", 10);
        List<Map<String, Object>> items = (List<Map<String, Object>>) listResult.get("items");
        assertEquals(1, items.size());
        assertEquals("7", items.get(0).get("projectId"));
        assertEquals("2026-12-25 10:30", items.get(0).get("createTime"));
        assertEquals(3, items.get(0).get("revision"));

        when(queryService.getPageDetail(TENANT, USER_ID, false, 7L, 11L)).thenReturn(new StudioPage().setId(11L)
                .setProjectId(7L).setPageName("首页").setRevision(2).setBackground("transparent")
                .setContent("{\"nodes\":[]}").setCreateBy("1001")
                .setUpdateTime(LocalDateTime.of(2026, 12, 25, 10, 30)));
        Map<String, Object> detail = gateway.getStudioPageDetail(TENANT, USER_ID, false, 7L, 11L);
        assertEquals("11", detail.get("pageId"));
        assertEquals("{\"nodes\":[]}", detail.get("content"));
        assertEquals("2026-12-25 10:30", detail.get("updateTime"));
    }

    @Test
    void canvasActionsDelegateAndKeepOutputContract() {
        when(canvasService.createOwned(TENANT, USER_ID, false, 7L, "主画布", 1280, 720, "{}"))
                .thenReturn(new StudioCanvas().setId(21L).setProjectId(7L).setCanvasName("主画布"));
        Map<String, Object> created = gateway.createStudioCanvas(TENANT, USER_ID, false, 7L,
                "主画布", 1280, 720, "{}");
        assertEquals("21", created.get("canvasId"));
        assertEquals("7", created.get("projectId"));
        assertEquals(true, created.get("created"));

        when(canvasService.updateOwned(TENANT, USER_ID, false, 21L, 4, "新名", null, null, "bg")).thenReturn(5);
        Map<String, Object> updated = gateway.updateStudioCanvas(TENANT, USER_ID, false, 21L, 4,
                "新名", null, null, "bg");
        assertEquals(5, updated.get("revision"));
        assertEquals(true, updated.get("updated"));

        List<Map<String, Object>> orders = List.of(Map.of("id", "21", "sortOrder", 2));
        when(canvasService.sortOwned(TENANT, USER_ID, false, orders)).thenReturn(1);
        Map<String, Object> sorted = gateway.sortStudioCanvas(TENANT, USER_ID, false, orders);
        assertEquals(1, sorted.get("count"));

        when(canvasService.deleteOwned(TENANT, USER_ID, false, List.of(21L, 22L))).thenReturn(2);
        Map<String, Object> deleted = gateway.deleteStudioCanvas(TENANT, USER_ID, false, List.of("21", "22"));
        assertEquals(2, deleted.get("count"));
        assertEquals(true, deleted.get("deleted"));

        when(queryService.listCanvases(TENANT, USER_ID, false, 7L, 20)).thenReturn(List.of(
                new StudioCanvas().setId(21L).setCanvasName("主画布").setSortOrder(1).setWidth(1280)
                        .setHeight(720).setBackground("{}").setRevision(3)
                        .setUpdateTime(LocalDateTime.of(2026, 12, 25, 11, 0))));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>)
                gateway.listStudioCanvases(TENANT, USER_ID, false, 7L, 20).get("items");
        assertEquals("21", items.get(0).get("canvasId"));
        assertEquals("2026-12-25 11:00", items.get(0).get("updateTime"));
    }

    @Test
    void componentAndAssetActionsDelegateAndKeepOutputContract() {
        when(queryService.getComponentDetail(TENANT, USER_ID, false, 41L)).thenReturn(
                new StudioComponent().setId(41L).setProjectId(7L).setComponentName("按钮").setMainNodeId("n1")
                        .setSetId(9L).setVariantValues("{}").setPropDefs("[]")
                        .setUpdateTime(LocalDateTime.of(2026, 12, 25, 11, 5)));
        Map<String, Object> detail = gateway.getStudioComponentDetail(TENANT, USER_ID, false, 41L);
        assertEquals("41", detail.get("componentId"));
        assertEquals("9", detail.get("setId"));
        assertEquals("2026-12-25 11:05", detail.get("updateTime"));

        when(componentService.createOwned(TENANT, USER_ID, false, 7L, "按钮", "n1", "desc", "{}", "[]"))
                .thenReturn(new StudioComponent().setId(41L).setProjectId(7L));
        Map<String, Object> created = gateway.createStudioComponent(TENANT, USER_ID, false, 7L,
                "按钮", "n1", "desc", "{}", "[]");
        assertEquals("41", created.get("componentId"));
        assertEquals(true, created.get("created"));

        Map<String, Object> updated = gateway.updateStudioComponent(TENANT, USER_ID, false, 41L,
                "按钮2", null, null, null, null);
        assertEquals(true, updated.get("updated"));
        verify(componentService).updateOwned(TENANT, USER_ID, false, 41L, "按钮2", null, null, null, null);

        when(componentService.deleteOwned(TENANT, USER_ID, false, List.of(41L))).thenReturn(1);
        assertEquals(1, gateway.deleteStudioComponent(TENANT, USER_ID, false, List.of("41")).get("count"));

        when(assetService.registerOwned(TENANT, USER_ID, false, 7L, "logo.png", "image", "image/png",
                "https://cdn.example/logo.png", 1024L, 200, 100))
                .thenReturn(new StudioAsset().setId(51L).setProjectId(7L));
        Map<String, Object> registered = gateway.registerStudioAsset(TENANT, USER_ID, false, 7L,
                "logo.png", "image", "image/png", "https://cdn.example/logo.png", 1024L, 200, 100);
        assertEquals("51", registered.get("assetId"));
        assertEquals(true, registered.get("created"));

        when(assetService.deleteOwned(TENANT, USER_ID, false, List.of(51L))).thenReturn(1);
        assertEquals(1, gateway.deleteStudioAsset(TENANT, USER_ID, false, List.of("51")).get("count"));
    }

    @Test
    void executeDispatchesStudioCanvasDeleteAndRejectsInvalidIds() {
        when(canvasService.deleteOwned(TENANT, USER_ID, true, List.of(21L))).thenReturn(1);
        Map<String, Object> result = gateway.execute("studio.canvas.delete",
                Map.of("ids", List.of("21")), TENANT, USER_ID);
        assertEquals(1, result.get("count"));

        assertThrows(IllegalArgumentException.class, () -> gateway.execute("studio.canvas.delete",
                Map.of("ids", List.of("not-a-number")), TENANT, USER_ID));
    }

    @Test
    void templateAndTokenCollectionActionsDelegateWithOutputContract() {
        when(queryService.listTemplates(TENANT, USER_ID, "page", "首页", 20)).thenReturn(List.of(
                new StudioTemplate().setId(61L).setName("首页模板").setScope("page").setDescription("desc")
                        .setCover("").setSource("local").setStatus("active")
                        .setCreateTime(LocalDateTime.of(2026, 12, 25, 12, 0))));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> templates = (List<Map<String, Object>>)
                gateway.listStudioTemplates(TENANT, USER_ID, "page", "首页", 20).get("items");
        assertEquals("61", templates.get(0).get("templateId"));
        assertEquals("2026-12-25 12:00", templates.get(0).get("createTime"));

        when(templateService.createOwned(TENANT, USER_ID, false, "首页模板", "page", "desc", "cover.png",
                "{\"nodes\":[]}")).thenReturn(new StudioTemplate().setId(61L).setName("首页模板").setScope("page"));
        Map<String, Object> createdTemplate = gateway.createStudioTemplate(TENANT, USER_ID, false, "首页模板",
                "page", "desc", "cover.png", "{\"nodes\":[]}");
        assertEquals("61", createdTemplate.get("templateId"));
        assertEquals(true, createdTemplate.get("created"));

        when(templateService.deleteOwned(TENANT, USER_ID, false, List.of(61L))).thenReturn(1);
        assertEquals(1, gateway.deleteStudioTemplate(TENANT, USER_ID, false, List.of("61")).get("count"));

        when(queryService.listTokenCollections(TENANT, USER_ID, false, 7L, 20)).thenReturn(List.of(
                new StudioTokenCollection().setId(71L).setProjectId(7L).setCollectionName("主题")
                        .setModes("[]").setTokens("[]").setIsReadonly("0")
                        .setUpdateTime(LocalDateTime.of(2026, 12, 25, 12, 5))));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> collections = (List<Map<String, Object>>)
                gateway.listStudioTokenCollections(TENANT, USER_ID, false, 7L, 20).get("items");
        assertEquals("71", collections.get(0).get("collectionId"));
        assertEquals("2026-12-25 12:05", collections.get(0).get("updateTime"));

        when(tokenCollectionService.createOwned(TENANT, USER_ID, false, 7L, "主题", "[]", "[]"))
                .thenReturn(new StudioTokenCollection().setId(71L).setProjectId(7L).setCollectionName("主题"));
        assertEquals("71", gateway.createStudioTokenCollection(TENANT, USER_ID, false, 7L,
                "主题", "[]", "[]").get("collectionId"));

        Map<String, Object> updated = gateway.updateStudioTokenCollection(TENANT, USER_ID, false, 71L,
                "深色", null, "[]");
        assertEquals(true, updated.get("updated"));
        verify(tokenCollectionService).updateOwned(TENANT, USER_ID, false, 71L, "深色", null, "[]");

        when(tokenCollectionService.deleteOwned(TENANT, USER_ID, false, List.of(71L))).thenReturn(1);
        assertEquals(1, gateway.deleteStudioTokenCollection(TENANT, USER_ID, false, List.of("71")).get("count"));
    }

    @Test
    void variableAndEventActionsDelegateAndBuildBatchRequests() {
        when(queryService.listVariables(TENANT, USER_ID, false, 7L, 11L, 30)).thenReturn(List.of(
                new StudioVariable().setId(81L).setProjectId(7L).setPageId(11L).setScope("page")
                        .setName("title").setValue("首页").setValueType("text").setSortNo(0).setRevision(2)
                        .setUpdateTime(LocalDateTime.of(2026, 12, 25, 12, 10))));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> variables = (List<Map<String, Object>>)
                gateway.listStudioVariables(TENANT, USER_ID, false, 7L, 11L, 30).get("items");
        assertEquals("81", variables.get(0).get("variableId"));
        assertEquals("2026-12-25 12:10", variables.get(0).get("updateTime"));

        when(variableService.batchSaveOwned(eq(TENANT), eq(USER_ID), eq(false), any())).thenAnswer(inv -> {
            StudioVariableBatchRequest req = inv.getArgument(3);
            assertEquals("7", req.getProjectId());
            assertEquals("11", req.getPageId());
            assertEquals(1, req.getUpserts().size());
            assertEquals("title", req.getUpserts().get(0).getName());
            assertEquals(2, req.getUpserts().get(0).getRevision());
            assertEquals(List.of("91"), req.getDeleteIds());
            return List.of(new StudioVariable().setId(81L).setProjectId(7L).setScope("global")
                    .setName("title").setValue("首页").setValueType("text"));
        });
        Map<String, Object> savedVars = gateway.saveStudioVariables(TENANT, USER_ID, false, 7L, 11L,
                List.of(Map.of("name", "title", "value", "首页", "valueType", "text", "scope", "global",
                        "revision", 2)), List.of("91"));
        assertEquals(1, savedVars.get("count"));

        when(queryService.listEvents(TENANT, USER_ID, false, 7L, 11L, 30)).thenReturn(List.of(
                new StudioEvent().setId(101L).setProjectId(7L).setPageId(11L).setNodeId("").setScope("page")
                        .setTrigger("click").setActions("[]").setSortNo(0).setEnabled("1").setRevision(1)
                        .setUpdateTime(LocalDateTime.of(2026, 12, 25, 12, 15))));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> events = (List<Map<String, Object>>)
                gateway.listStudioEvents(TENANT, USER_ID, false, 7L, 11L, 30).get("items");
        assertEquals("101", events.get(0).get("eventId"));
        assertEquals("2026-12-25 12:15", events.get(0).get("updateTime"));

        when(eventService.batchSaveOwned(eq(TENANT), eq(USER_ID), eq(false), any())).thenAnswer(inv -> {
            StudioEventBatchRequest req = inv.getArgument(3);
            assertEquals("7", req.getProjectId());
            assertEquals("11", req.getPageId());
            assertEquals(1, req.getUpserts().size());
            assertEquals("click", req.getUpserts().get(0).getTrigger());
            assertEquals(List.of("102"), req.getDeleteIds());
            return List.of(new StudioEvent().setId(101L).setProjectId(7L).setPageId(11L).setNodeId("")
                    .setScope("page").setTrigger("click").setActions("[]"));
        });
        Map<String, Object> savedEvents = gateway.saveStudioEvents(TENANT, USER_ID, false, 7L, 11L,
                List.of(Map.of("scope", "page", "trigger", "click", "actions", "[]")), List.of("102"));
        assertEquals(1, savedEvents.get("count"));
    }

    @Test
    void aiDraftActionsDelegateWithApplicantIdentity() {
        when(aiDraftService.listOwned(TENANT, USER_ID, false, 11L, 20)).thenReturn(List.of(
                new StudioAiDraft().setId(121L).setProjectId(7L).setPageId(11L).setTaskType("UI_GENERATION")
                        .setUiMode("PAGE").setProviderId("p1").setPrompt("改版").setBaseRevision(3)
                        .setStatus("DRAFT").setVersion(1)));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> drafts = (List<Map<String, Object>>)
                gateway.listStudioAiDrafts(TENANT, USER_ID, false, 11L, 20).get("items");
        assertEquals("121", drafts.get(0).get("draftId"));
        assertEquals("DRAFT", drafts.get(0).get("status"));

        StudioAiDraft detail = new StudioAiDraft().setId(121L).setProjectId(7L).setPageId(11L)
                .setTaskType("UI_GENERATION").setUiMode("PAGE").setStatus("DRAFT")
                .setResultJson("{\"taskType\":\"UI_GENERATION\"}").setPreviewJson("{\"added\":1}");
        when(aiDraftService.getOwned(TENANT, USER_ID, false, 121L)).thenReturn(detail);
        Map<String, Object> one = gateway.getStudioAiDraft(TENANT, USER_ID, false, 121L);
        assertEquals("121", one.get("draftId"));
        assertEquals(Map.of("added", 1), one.get("preview"));

        when(aiDraftService.applyOwned(TENANT, USER_ID, false, 121L, 3, "首页改版"))
                .thenReturn(Map.of("status", "APPLIED", "revision", 4));
        Map<String, Object> applied = gateway.applyStudioAiDraft(TENANT, USER_ID, false, 121L, 3, "首页改版");
        assertEquals("APPLIED", applied.get("status"));

        when(aiDraftService.rollbackOwned(TENANT, USER_ID, false, 121L))
                .thenReturn(Map.of("status", "REVERTED", "revision", 5));
        Map<String, Object> reverted = gateway.rollbackStudioAiDraft(TENANT, USER_ID, false, 121L);
        assertEquals("REVERTED", reverted.get("status"));
        verify(aiDraftService).listOwned(TENANT, USER_ID, false, 11L, 20);
        verify(aiDraftService).getOwned(TENANT, USER_ID, false, 121L);
        verify(aiDraftService).applyOwned(TENANT, USER_ID, false, 121L, 3, "首页改版");
        verify(aiDraftService).rollbackOwned(TENANT, USER_ID, false, 121L);
    }

    @Test
    void s5CommentCollabViewPreferenceAndReleaseActionsDelegateWithApplicantIdentity() {
        when(commentService.addOwned(eq(TENANT), eq(USER_ID), eq(false), eq(7L), eq(11L), eq(null), eq("n1"),
                eq("对齐一下"), any(), any(), eq("0"))).thenReturn(new StudioComment().setId(31L));
        doNothing().when(commentService).updateOwned(TENANT, USER_ID, false, 31L, "改了", "1");
        when(commentService.deleteOwned(TENANT, USER_ID, false, List.of(31L))).thenReturn(1);
        assertEquals("31", gateway.addStudioComment(TENANT, USER_ID, false, 7L, 11L, null, "n1", "对齐一下",
                null, null, "0").get("commentId"));
        assertEquals(true, gateway.updateStudioComment(TENANT, USER_ID, false, 31L, "改了", "1").get("updated"));
        assertEquals(1, gateway.deleteStudioComments(TENANT, USER_ID, false, List.of(31L)).get("count"));

        when(collabService.listMembersOwned(TENANT, USER_ID, false, 7L)).thenReturn(List.of(Map.of("userId", "3001")));
        when(collabService.setMemberRoleOwned(TENANT, USER_ID, false, 7L, "3001", "editor"))
                .thenReturn(Map.of("role", "editor"));
        when(collabService.ensureShareLinkOwned(TENANT, USER_ID, false, 7L, "commenter"))
                .thenReturn(Map.of("token", "token-value"));
        assertEquals(1, ((List<?>) gateway.listStudioCollabMembers(TENANT, USER_ID, false, 7L).get("items")).size());
        assertEquals("editor", gateway.setStudioCollabMemberRole(TENANT, USER_ID, false, 7L, "3001", "editor").get("role"));
        assertEquals("token-value", gateway.createStudioShareLink(TENANT, USER_ID, false, 7L, "commenter").get("token"));

        StudioViewSession session = new StudioViewSession().setViewX(java.math.BigDecimal.ONE)
                .setViewY(java.math.BigDecimal.ZERO).setViewZoom(new java.math.BigDecimal("1.5"));
        when(viewSessionService.getOwned(TENANT, USER_ID, false, 7L, 11L)).thenReturn(session);
        when(viewSessionService.saveOwned(TENANT, USER_ID, false, 7L, 11L, java.math.BigDecimal.ONE,
                java.math.BigDecimal.ZERO, new java.math.BigDecimal("1.5"))).thenReturn(session);
        assertEquals(new java.math.BigDecimal("1.5"),
                gateway.getStudioViewSession(TENANT, USER_ID, false, 7L, 11L).get("zoom"));
        assertEquals(true, gateway.saveStudioViewSession(TENANT, USER_ID, false, 7L, 11L, java.math.BigDecimal.ONE,
                java.math.BigDecimal.ZERO, new java.math.BigDecimal("1.5")).get("saved"));

        when(preferenceService.listUserPreferencesOwned(TENANT, USER_ID)).thenReturn(Map.of("theme", "dark"));
        when(preferenceService.listProjectPreferencesOwned(TENANT, USER_ID, false, 7L)).thenReturn(Map.of("grid", "8"));
        assertEquals(Map.of("theme", "dark"), gateway.listStudioUserPreferences(TENANT, USER_ID).get("preferences"));
        assertEquals(1, gateway.saveStudioUserPreferences(TENANT, USER_ID, Map.of("theme", "dark")).get("count"));
        assertEquals(Map.of("grid", "8"),
                gateway.listStudioProjectPreferences(TENANT, USER_ID, false, 7L).get("preferences"));
        assertEquals(1, gateway.saveStudioProjectPreferences(TENANT, USER_ID, false, 7L,
                Map.of("grid", "8")).get("count"));

        StudioRelease release = new StudioRelease().setId(51L).setProjectId(7L).setKind("PUBLISH")
                .setReleaseLabel("v1").setPageCount(2).setStatus("ACTIVE").setContentDigest("abc")
                .setVersion(1).setCreatedBy("1001");
        when(releaseService.listOwned(TENANT, USER_ID, false, 7L, "PUBLISH", 10)).thenReturn(List.of(release));
        when(releaseService.getOwned(TENANT, USER_ID, false, 51L)).thenReturn(release);
        when(releaseService.createOwned(TENANT, USER_ID, false, 7L, "PUBLISH", "v1", null))
                .thenReturn(Map.of("releaseId", "51", "status", "ACTIVE"));
        when(releaseService.rollbackOwned(TENANT, USER_ID, false, 51L))
                .thenReturn(Map.of("releaseId", "52", "restoredPages", 2));
        assertEquals(1, ((List<?>) gateway.listStudioReleases(TENANT, USER_ID, false, 7L, "PUBLISH", 10)
                .get("items")).size());
        assertEquals("51", gateway.getStudioRelease(TENANT, USER_ID, false, 51L).get("releaseId"));
        assertEquals("ACTIVE", gateway.createStudioRelease(TENANT, USER_ID, false, 7L, "PUBLISH", "v1", null)
                .get("status"));
        assertEquals(2, gateway.rollbackStudioRelease(TENANT, USER_ID, false, 51L).get("restoredPages"));
    }

    @Test
    void s5ExecuteDispatchesCommentAddAndReleaseRollback() {
        when(commentService.addOwned(eq(TENANT), eq(USER_ID), eq(true), eq(7L), eq(11L), eq(null), eq(null),
                eq("来自智能体"), any(), any(), eq(null))).thenReturn(new StudioComment().setId(41L));
        Map<String, Object> added = gateway.execute("studio.comment.add",
                Map.of("projectId", "7", "pageId", "11", "content", "来自智能体"), TENANT, USER_ID);
        assertEquals("41", added.get("commentId"));

        when(releaseService.rollbackOwned(TENANT, USER_ID, true, 51L))
                .thenReturn(Map.of("releaseId", "52", "restoredPages", 2));
        Map<String, Object> rolled = gateway.execute("studio.release.rollback",
                Map.of("releaseId", "51"), TENANT, USER_ID);
        assertEquals(2, rolled.get("restoredPages"));
        verify(commentService).addOwned(eq(TENANT), eq(USER_ID), eq(true), eq(7L), eq(11L), eq(null), eq(null),
                eq("来自智能体"), any(), any(), eq(null));
        verify(releaseService).rollbackOwned(TENANT, USER_ID, true, 51L);
    }
}