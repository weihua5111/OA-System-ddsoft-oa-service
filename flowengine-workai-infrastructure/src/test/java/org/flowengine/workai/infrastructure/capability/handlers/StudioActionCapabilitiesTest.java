package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** Studio 第一批写能力的参数解析、WRITE 标记与网关委派验收。 */
@Tag("local")
class StudioActionCapabilitiesTest {

    private static final String TENANT = "t1";
    private static final Long USER = 1001L;
    private static final CapabilityContext CTX = new CapabilityContext(TENANT, USER, 10L, true,
            "127.0.0.1", 1L, 2L, 3L);

    private final Map<String, Object[]> calls = new HashMap<>();
    private final Map<String, Object> responses = new HashMap<>();
    private final OaActionGateway gateway = (OaActionGateway) Proxy.newProxyInstance(
            OaActionGateway.class.getClassLoader(), new Class<?>[]{OaActionGateway.class},
            (proxy, method, args) -> {
                calls.put(method.getName(), args);
                return responses.get(method.getName());
            });
    private final OaWorkspaceCapabilities capabilities = new OaWorkspaceCapabilities();

    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gatewayProvider() {
        return (ObjectProvider<OaActionGateway>) Proxy.newProxyInstance(
                ObjectProvider.class.getClassLoader(), new Class<?>[]{ObjectProvider.class},
                (proxy, method, args) -> "getIfAvailable".equals(method.getName()) ? gateway : null);
    }

    @Test
    void projectUpdateCapabilityParsesFieldsAndDelegates() {
        WaCapabilityHandler handler = capabilities.studioProjectUpdate(gatewayProvider());
        responses.put("updateStudioProject", Map.of("projectId", "7", "revision", 5, "updated", true));

        Map<String, Object> result = handler.execute(CTX, Map.of(
                "projectId", "7", "revision", 4, "projectName", "新名称", "description", "新描述"));

        assertEquals("studio.project.update", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertTrue(handler.parametersSchema().contains("\"revision\""));
        assertEquals(5, result.get("revision"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 4, "新名称", null, "新描述", null},
                calls.get("updateStudioProject"));
    }

    @Test
    void pageUpdateCapabilityDelegatesContentAndSize() {
        WaCapabilityHandler handler = capabilities.studioPageUpdate(gatewayProvider());
        responses.put("updateStudioPage", Map.of("pageId", "11", "revision", 4));

        Map<String, Object> result = handler.execute(CTX, Map.of(
                "pageId", "11", "revision", 3, "pageName", "首页", "width", 1280, "height", 800,
                "background", "transparent", "content", "{\"nodes\":[]}"));

        assertEquals("studio.page.update", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertEquals(4, result.get("revision"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 11L, 3, "首页", 1280, 800,
                        "transparent", "{\"nodes\":[]}"},
                calls.get("updateStudioPage"));
    }

    @Test
    void pagePatchCapabilityDelegatesUpsertsDeletesView() {
        WaCapabilityHandler handler = capabilities.studioPagePatch(gatewayProvider());
        List<Map<String, Object>> upserts = List.of(Map.of("id", "n1", "type", "text"));
        List<String> deletes = List.of("n2");
        Map<String, Object> view = Map.of("x", 1, "y", 2, "zoom", 1);
        responses.put("patchStudioPage", Map.of("pageId", "11", "revision", 4, "patched", true));

        Map<String, Object> result = handler.execute(CTX, Map.of(
                "pageId", "11", "revision", 3, "upserts", upserts, "deletes", deletes, "view", view));

        assertEquals("studio.page.patch", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertEquals(4, result.get("revision"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 11L, 3, upserts, deletes, view},
                calls.get("patchStudioPage"));
    }

    @Test
    void versionCreateCapabilityDelegatesToSnapshot() {
        WaCapabilityHandler handler = capabilities.studioVersionCreate(gatewayProvider());
        responses.put("createStudioVersion", Map.of("versionId", "88", "created", true));

        Map<String, Object> result = handler.execute(CTX, Map.of(
                "projectId", "7", "pageId", "11", "versionLabel", "改版前"));

        assertEquals("studio.version.create", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertEquals("88", result.get("versionId"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L, "改版前"},
                calls.get("createStudioVersion"));
    }

    @Test
    void versionRestoreCapabilityDelegatesToRestore() {
        WaCapabilityHandler handler = capabilities.studioVersionRestore(gatewayProvider());
        responses.put("restoreStudioVersion", Map.of("versionId", "88", "revision", 6, "restored", true));

        Map<String, Object> result = handler.execute(CTX, Map.of("versionId", "88"));

        assertEquals("studio.version.restore", handler.code());
        assertEquals("WRITE", handler.sideEffect());
        assertEquals(6, result.get("revision"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 88L}, calls.get("restoreStudioVersion"));
    }

    @Test
    void projectReadCapabilitiesDelegateToGateway() {
        WaCapabilityHandler list = capabilities.studioProjectList(gatewayProvider());
        responses.put("listStudioProjects", Map.of("items", List.of()));
        list.execute(CTX, Map.of("keyword", "改版", "limit", 5));
        assertArrayEquals(new Object[]{TENANT, USER, "改版", 5}, calls.get("listStudioProjects"));

        WaCapabilityHandler detail = capabilities.studioProjectDetail(gatewayProvider());
        detail.execute(CTX, Map.of("id", "7"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L}, calls.get("getStudioProjectDetail"));
    }

    @Test
    void pageReadCapabilitiesDelegateToGateway() {
        WaCapabilityHandler list = capabilities.studioPageList(gatewayProvider());
        list.execute(CTX, Map.of("projectId", "7", "limit", 20));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 20}, calls.get("listStudioPages"));

        WaCapabilityHandler detail = capabilities.studioPageDetail(gatewayProvider());
        detail.execute(CTX, Map.of("projectId", "7", "pageId", "11"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L}, calls.get("getStudioPageDetail"));
    }

    @Test
    void componentAssetVersionReadCapabilitiesDelegateToGateway() {
        capabilities.studioComponentList(gatewayProvider()).execute(CTX, Map.of("projectId", "7", "limit", 30));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 30}, calls.get("listStudioComponents"));

        capabilities.studioAssetList(gatewayProvider()).execute(CTX, Map.of("projectId", "7"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 20}, calls.get("listStudioAssets"));

        capabilities.studioVersionList(gatewayProvider()).execute(CTX, Map.of("projectId", "7", "limit", 10));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 10}, calls.get("listStudioVersions"));
    }

    @Test
    void canvasWriteCapabilitiesDelegateWithWriteSideEffect() {
        WaCapabilityHandler create = capabilities.studioCanvasCreate(gatewayProvider());
        responses.put("createStudioCanvas", Map.of("canvasId", "21", "created", true));
        create.execute(CTX, Map.of("projectId", "7", "canvasName", "主画布", "width", 1280, "height", 720,
                "background", "{}"));
        assertEquals("studio.canvas.create", create.code());
        assertEquals("WRITE", create.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "主画布", 1280, 720, "{}"},
                calls.get("createStudioCanvas"));

        WaCapabilityHandler update = capabilities.studioCanvasUpdate(gatewayProvider());
        responses.put("updateStudioCanvas", Map.of("canvasId", "21", "revision", 5));
        update.execute(CTX, Map.of("canvasId", "21", "revision", 4, "canvasName", "新名", "background", "bg"));
        assertEquals("WRITE", update.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 21L, 4, "新名", null, null, "bg"},
                calls.get("updateStudioCanvas"));

        WaCapabilityHandler sort = capabilities.studioCanvasSort(gatewayProvider());
        List<Map<String, Object>> orders = List.of(Map.of("id", "21", "sortOrder", 2));
        sort.execute(CTX, Map.of("orders", orders));
        assertEquals("WRITE", sort.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, orders}, calls.get("sortStudioCanvas"));

        WaCapabilityHandler delete = capabilities.studioCanvasDelete(gatewayProvider());
        delete.execute(CTX, Map.of("ids", List.of("21", "22")));
        assertEquals("WRITE", delete.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of("21", "22")}, calls.get("deleteStudioCanvas"));
    }

    @Test
    void canvasListAndComponentDetailAreReadOnly() {
        WaCapabilityHandler list = capabilities.studioCanvasList(gatewayProvider());
        list.execute(CTX, Map.of("projectId", "7", "limit", 15));
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 15}, calls.get("listStudioCanvases"));

        WaCapabilityHandler detail = capabilities.studioComponentDetail(gatewayProvider());
        detail.execute(CTX, Map.of("componentId", "41"));
        assertEquals("READ", detail.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 41L}, calls.get("getStudioComponentDetail"));
    }

    @Test
    void componentWriteCapabilitiesDelegateWithWriteSideEffect() {
        WaCapabilityHandler create = capabilities.studioComponentCreate(gatewayProvider());
        create.execute(CTX, Map.of("projectId", "7", "componentName", "按钮", "mainNodeId", "n1",
                "description", "desc", "variantValues", "{}", "propDefs", "[]"));
        assertEquals("studio.component.create", create.code());
        assertEquals("WRITE", create.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "按钮", "n1", "desc", "{}", "[]"},
                calls.get("createStudioComponent"));

        WaCapabilityHandler update = capabilities.studioComponentUpdate(gatewayProvider());
        update.execute(CTX, Map.of("componentId", "41", "componentName", "按钮2", "description", "d2"));
        assertEquals("WRITE", update.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 41L, "按钮2", null, "d2", null, null},
                calls.get("updateStudioComponent"));

        WaCapabilityHandler delete = capabilities.studioComponentDelete(gatewayProvider());
        delete.execute(CTX, Map.of("ids", List.of("41")));
        assertEquals("WRITE", delete.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of("41")}, calls.get("deleteStudioComponent"));
    }

    @Test
    void assetWriteCapabilitiesDelegateWithWriteSideEffect() {
        WaCapabilityHandler register = capabilities.studioAssetRegister(gatewayProvider());
        register.execute(CTX, Map.of("projectId", "7", "assetName", "logo.png", "assetType", "image",
                "mimeType", "image/png", "fileUrl", "https://cdn.example/logo.png", "fileSize", 1024,
                "width", 200, "height", 100));
        assertEquals("studio.asset.register", register.code());
        assertEquals("WRITE", register.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "logo.png", "image", "image/png",
                        "https://cdn.example/logo.png", 1024L, 200, 100},
                calls.get("registerStudioAsset"));

        WaCapabilityHandler delete = capabilities.studioAssetDelete(gatewayProvider());
        delete.execute(CTX, Map.of("ids", List.of("51")));
        assertEquals("WRITE", delete.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of("51")}, calls.get("deleteStudioAsset"));
    }

    @Test
    void templateCapabilitiesDelegateWithReadAndWriteContracts() {
        WaCapabilityHandler list = capabilities.studioTemplateList(gatewayProvider());
        list.execute(CTX, Map.of("scope", "page", "keyword", "首页", "limit", 20));
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, "page", "首页", 20}, calls.get("listStudioTemplates"));

        WaCapabilityHandler create = capabilities.studioTemplateCreate(gatewayProvider());
        create.execute(CTX, Map.of("name", "首页模板", "scope", "page", "description", "desc",
                "cover", "cover.png", "content", "{\"nodes\":[]}"));
        assertEquals("studio.template.create", create.code());
        assertEquals("WRITE", create.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, "首页模板", "page", "desc", "cover.png",
                        "{\"nodes\":[]}"},
                calls.get("createStudioTemplate"));

        WaCapabilityHandler delete = capabilities.studioTemplateDelete(gatewayProvider());
        delete.execute(CTX, Map.of("ids", List.of("61")));
        assertEquals("WRITE", delete.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of("61")}, calls.get("deleteStudioTemplate"));
    }

    @Test
    void tokenCollectionCapabilitiesDelegateWithReadAndWriteContracts() {
        WaCapabilityHandler list = capabilities.studioTokenCollectionList(gatewayProvider());
        list.execute(CTX, Map.of("projectId", "7", "limit", 20));
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 20}, calls.get("listStudioTokenCollections"));

        WaCapabilityHandler create = capabilities.studioTokenCollectionCreate(gatewayProvider());
        create.execute(CTX, Map.of("projectId", "7", "collectionName", "主题", "modes", "[]", "tokens", "[]"));
        assertEquals("WRITE", create.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "主题", "[]", "[]"},
                calls.get("createStudioTokenCollection"));

        WaCapabilityHandler update = capabilities.studioTokenCollectionUpdate(gatewayProvider());
        update.execute(CTX, Map.of("collectionId", "71", "collectionName", "深色", "tokens", "[]"));
        assertEquals("WRITE", update.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 71L, "深色", null, "[]"},
                calls.get("updateStudioTokenCollection"));

        WaCapabilityHandler delete = capabilities.studioTokenCollectionDelete(gatewayProvider());
        delete.execute(CTX, Map.of("ids", List.of("71")));
        assertEquals("WRITE", delete.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of("71")},
                calls.get("deleteStudioTokenCollection"));
    }

    @Test
    void variableCapabilitiesDelegateWithReadAndBatchSaveContracts() {
        WaCapabilityHandler list = capabilities.studioVariableList(gatewayProvider());
        list.execute(CTX, Map.of("projectId", "7", "pageId", "11", "limit", 25));
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L, 25}, calls.get("listStudioVariables"));

        WaCapabilityHandler save = capabilities.studioVariableSave(gatewayProvider());
        List<Map<String, Object>> upserts = List.of(Map.of("scope", "global", "name", "primary",
                "value", "#fff", "valueType", "color"));
        List<String> deleteIds = List.of("91");
        save.execute(CTX, Map.of("projectId", "7", "pageId", "11", "upserts", upserts, "deleteIds", deleteIds));
        assertEquals("studio.variable.save", save.code());
        assertEquals("WRITE", save.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L, upserts, deleteIds},
                calls.get("saveStudioVariables"));
    }

    @Test
    void eventCapabilitiesDelegateWithReadAndBatchSaveContracts() {
        WaCapabilityHandler list = capabilities.studioEventList(gatewayProvider());
        list.execute(CTX, Map.of("projectId", "7", "limit", 25));
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, null, 25}, calls.get("listStudioEvents"));

        WaCapabilityHandler save = capabilities.studioEventSave(gatewayProvider());
        List<Map<String, Object>> upserts = List.of(Map.of("scope", "page", "trigger", "click", "actions", "[]"));
        List<String> deleteIds = List.of("101");
        save.execute(CTX, Map.of("projectId", "7", "pageId", "11", "upserts", upserts, "deleteIds", deleteIds));
        assertEquals("studio.event.save", save.code());
        assertEquals("WRITE", save.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L, upserts, deleteIds},
                calls.get("saveStudioEvents"));
    }

    @Test
    void aiDraftReadCapabilitiesDelegateToGateway() {
        WaCapabilityHandler list = capabilities.studioAiDraftList(gatewayProvider());
        list.execute(CTX, Map.of("pageId", "11", "limit", 20));
        assertEquals("studio.ai.draft.list", list.code());
        assertEquals("READ", list.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 11L, 20}, calls.get("listStudioAiDrafts"));

        WaCapabilityHandler detail = capabilities.studioAiDraftDetail(gatewayProvider());
        detail.execute(CTX, Map.of("draftId", "121"));
        assertEquals("studio.ai.draft.detail", detail.code());
        assertEquals("READ", detail.sideEffect());
        assertArrayEquals(new Object[]{TENANT, USER, true, 121L}, calls.get("getStudioAiDraft"));
    }

    @Test
    void aiDraftApplyCapabilityMarkedWriteAndDelegatesRevisionAndLabel() {
        WaCapabilityHandler apply = capabilities.studioAiDraftApply(gatewayProvider());
        responses.put("applyStudioAiDraft", Map.of("status", "APPLIED", "revision", 5));
        Map<String, Object> result = apply.execute(CTX,
                Map.of("draftId", "121", "revision", 3, "versionLabel", "首页改版"));
        assertEquals("studio.ai.draft.apply", apply.code());
        assertEquals("WRITE", apply.sideEffect());
        assertTrue(apply.parametersSchema().contains("\"versionLabel\""));
        assertEquals("APPLIED", result.get("status"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 121L, 3, "首页改版"}, calls.get("applyStudioAiDraft"));
    }

    @Test
    void aiDraftRollbackCapabilityMarkedWriteAndDelegates() {
        WaCapabilityHandler rollback = capabilities.studioAiDraftRollback(gatewayProvider());
        responses.put("rollbackStudioAiDraft", Map.of("status", "REVERTED", "revision", 6));
        Map<String, Object> result = rollback.execute(CTX, Map.of("draftId", "121"));
        assertEquals("studio.ai.draft.rollback", rollback.code());
        assertEquals("WRITE", rollback.sideEffect());
        assertEquals("REVERTED", result.get("status"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 121L}, calls.get("rollbackStudioAiDraft"));
    }

    @Test
    void commentCapabilitiesCoverListAddUpdateDelete() {
        WaCapabilityHandler list = capabilities.studioCommentList(gatewayProvider());
        responses.put("listStudioComments", Map.of("items", List.of()));
        assertEquals("studio.comment.list", list.code());
        assertEquals("READ", list.sideEffect());
        list.execute(CTX, Map.of("projectId", "7", "pageId", "11"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L}, calls.get("listStudioComments"));

        WaCapabilityHandler add = capabilities.studioCommentAdd(gatewayProvider());
        responses.put("addStudioComment", Map.of("commentId", "31"));
        assertEquals("WRITE", add.sideEffect());
        add.execute(CTX, Map.of("projectId", "7", "pageId", "11", "content", "这里对齐", "posX", 12.5, "posY", 8));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L, null, null, "这里对齐",
                        new java.math.BigDecimal("12.5"), new java.math.BigDecimal("8"), null},
                calls.get("addStudioComment"));

        WaCapabilityHandler update = capabilities.studioCommentUpdate(gatewayProvider());
        responses.put("updateStudioComment", Map.of("updated", true));
        assertEquals("WRITE", update.sideEffect());
        update.execute(CTX, Map.of("commentId", "31", "content", "已修改", "resolved", "1"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 31L, "已修改", "1"}, calls.get("updateStudioComment"));

        WaCapabilityHandler delete = capabilities.studioCommentDelete(gatewayProvider());
        responses.put("deleteStudioComments", Map.of("count", 2));
        assertEquals("WRITE", delete.sideEffect());
        delete.execute(CTX, Map.of("ids", List.of("31", "32")));
        assertArrayEquals(new Object[]{TENANT, USER, true, List.of(31L, 32L)}, calls.get("deleteStudioComments"));
    }

    @Test
    void collabCapabilitiesEnforceOwnerEnumsAndShare() {
        responses.put("listStudioCollabMembers", Map.of("items", List.of()));
        WaCapabilityHandler list = capabilities.studioCollabMemberList(gatewayProvider());
        assertEquals("READ", list.sideEffect());
        list.execute(CTX, Map.of("projectId", "7"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L}, calls.get("listStudioCollabMembers"));

        responses.put("setStudioCollabMemberRole", Map.of("role", "editor"));
        WaCapabilityHandler role = capabilities.studioCollabMemberRole(gatewayProvider());
        assertEquals("WRITE", role.sideEffect());
        assertTrue(role.parametersSchema().contains("\"editor\""));
        role.execute(CTX, Map.of("projectId", "7", "targetUserId", "3001", "role", "editor"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "3001", "editor"},
                calls.get("setStudioCollabMemberRole"));

        responses.put("createStudioShareLink", Map.of("token", "abc"));
        WaCapabilityHandler share = capabilities.studioCollabShare(gatewayProvider());
        assertEquals("WRITE", share.sideEffect());
        share.execute(CTX, Map.of("projectId", "7", "permission", "commenter"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "commenter"}, calls.get("createStudioShareLink"));
    }

    @Test
    void viewAndPreferenceCapabilitiesParseDecimalsAndMaps() {
        responses.put("getStudioViewSession", Map.of("zoom", 1));
        WaCapabilityHandler get = capabilities.studioViewGet(gatewayProvider());
        assertEquals("READ", get.sideEffect());
        get.execute(CTX, Map.of("projectId", "7", "pageId", "11"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L}, calls.get("getStudioViewSession"));

        responses.put("saveStudioViewSession", Map.of("saved", true));
        WaCapabilityHandler save = capabilities.studioViewSave(gatewayProvider());
        assertEquals("WRITE", save.sideEffect());
        save.execute(CTX, Map.of("projectId", "7", "pageId", "11", "x", 10.5, "y", 20, "zoom", 1.25));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, 11L,
                        new java.math.BigDecimal("10.5"), new java.math.BigDecimal("20"), new java.math.BigDecimal("1.25")},
                calls.get("saveStudioViewSession"));

        responses.put("listStudioUserPreferences", Map.of("preferences", Map.of()));
        WaCapabilityHandler userList = capabilities.studioPreferenceUserList(gatewayProvider());
        assertEquals("READ", userList.sideEffect());
        userList.execute(CTX, Map.of());
        assertArrayEquals(new Object[]{TENANT, USER}, calls.get("listStudioUserPreferences"));

        responses.put("saveStudioUserPreferences", Map.of("saved", true));
        WaCapabilityHandler userSave = capabilities.studioPreferenceUserSave(gatewayProvider());
        assertEquals("WRITE", userSave.sideEffect());
        Map<String, Object> prefs = new java.util.LinkedHashMap<>();
        prefs.put("theme", "dark");
        prefs.put("oldKey", null);
        userSave.execute(CTX, Map.of("preferences", prefs));
        assertArrayEquals(new Object[]{TENANT, USER, prefs}, calls.get("saveStudioUserPreferences"));

        responses.put("listStudioProjectPreferences", Map.of("preferences", Map.of()));
        WaCapabilityHandler projList = capabilities.studioPreferenceProjectList(gatewayProvider());
        assertEquals("READ", projList.sideEffect());
        projList.execute(CTX, Map.of("projectId", "7"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L}, calls.get("listStudioProjectPreferences"));

        responses.put("saveStudioProjectPreferences", Map.of("saved", true));
        WaCapabilityHandler projSave = capabilities.studioPreferenceProjectSave(gatewayProvider());
        assertEquals("WRITE", projSave.sideEffect());
        projSave.execute(CTX, Map.of("projectId", "7", "preferences", Map.of("grid", "8")));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, Map.of("grid", "8")},
                calls.get("saveStudioProjectPreferences"));
    }

    @Test
    void releaseCapabilitiesCoverReadCreateAndRollback() {
        responses.put("listStudioReleases", Map.of("items", List.of()));
        WaCapabilityHandler list = capabilities.studioReleaseList(gatewayProvider());
        assertEquals("READ", list.sideEffect());
        list.execute(CTX, Map.of("projectId", "7", "kind", "PUBLISH", "limit", 10));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "PUBLISH", 10}, calls.get("listStudioReleases"));

        responses.put("getStudioRelease", Map.of("releaseId", "51"));
        WaCapabilityHandler detail = capabilities.studioReleaseDetail(gatewayProvider());
        assertEquals("READ", detail.sideEffect());
        detail.execute(CTX, Map.of("releaseId", "51"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 51L}, calls.get("getStudioRelease"));

        responses.put("createStudioRelease", Map.of("releaseId", "52"));
        WaCapabilityHandler create = capabilities.studioReleaseCreate(gatewayProvider());
        assertEquals("WRITE", create.sideEffect());
        create.execute(CTX, Map.of("projectId", "7", "kind", "EXPORT", "releaseLabel", "交付导出"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 7L, "EXPORT", "交付导出", null},
                calls.get("createStudioRelease"));

        responses.put("rollbackStudioRelease", Map.of("restoredPages", 2));
        WaCapabilityHandler rollback = capabilities.studioReleaseRollback(gatewayProvider());
        assertEquals("WRITE", rollback.sideEffect());
        rollback.execute(CTX, Map.of("releaseId", "51"));
        assertArrayEquals(new Object[]{TENANT, USER, true, 51L}, calls.get("rollbackStudioRelease"));
    }
}