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
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 20261227-chenweihua STUDIO-AI-12-R1 验收：apply 阶段运行期持久化补齐。
 * 覆盖：PAGE_PATCH apply 把 dataSources 合并进页面 content 并把页面级/节点级 events、variables
 * 经既有 StudioEventApplicationService / StudioVariableApplicationService 写入运行期表；
 * NEW_PROJECT/NEW_PAGE 多页逐页写入；空/缺协议字段 no-op；失败不回填草稿 CAS；
 * 导航事件行为不回归；apply 事务声明回滚全部异常。
 */
@Tag("local")
class StudioAiApplyPersistenceTest {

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
        when(eventService.batchSaveOwned(eq(TENANT), eq(USER), eq(false), any(StudioEventBatchRequest.class)))
                .thenReturn(List.of());
        when(variableService.batchSaveOwned(eq(TENANT), eq(USER), eq(false), any(StudioVariableBatchRequest.class)))
                .thenReturn(List.of());
    }

    /* ------------------------------------------------------------------ */
    /* PAGE_PATCH                                                          */
    /* ------------------------------------------------------------------ */

    @Test
    void pagePatchApplyMergesDataSourcesIntoContentAndPersistsEventsVariables() throws Exception {
        StudioAiDraft draft = pagePatchDraft(21L, true);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        StudioPage current = page(10L, 5L, 3,
                "{\"nodes\":[{\"id\":\"old\",\"type\":\"text\"}],"
                        + "\"dataSources\":[{\"id\":\"ds_old\",\"name\":\"旧数据源\",\"type\":\"static\",\"staticData\":[]}],"
                        + "\"view\":{\"x\":10,\"y\":20,\"zoom\":1}}");
        StudioPage patched = page(10L, 5L, 4,
                "{\"nodes\":[{\"id\":\"n1\",\"type\":\"button\"}],"
                        + "\"dataSources\":[{\"id\":\"ds_old\",\"name\":\"旧数据源\",\"type\":\"static\",\"staticData\":[]}],"
                        + "\"view\":{\"x\":10,\"y\":20,\"zoom\":1}}");
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(current, patched);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "应用前快照 · 改版")).thenReturn(101L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(pageService.updateOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(4),
                eq(null), eq(null), eq(null), eq(null), anyString())).thenReturn(5);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "改版")).thenReturn(102L);
        when(draftRepository.markApplied(21L, 2, 5, 101L, 102L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 21L, 3, "改版");

        assertEquals("APPLIED", out.get("status"));
        assertEquals(5, out.get("revision"), "存在生成数据源时追加一次 content 写，最终 revision 反映最终版本");
        assertEquals("101", out.get("rollbackVersionId"));
        assertEquals("102", out.get("appliedVersionId"));
        assertEquals(2, out.get("appliedDataSources"));
        assertEquals(3, out.get("appliedEvents"));
        assertEquals(3, out.get("appliedVariables"));

        // 1) dataSources 按 id 合并进页面 content 顶层：既有项保留、生成项追加、同 id 覆盖、其它顶层字段不动
        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        verify(pageService).updateOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(4),
                eq(null), eq(null), eq(null), eq(null), contentCaptor.capture());
        JsonNode content = JSON.readTree(contentCaptor.getValue());
        assertEquals("n1", content.path("nodes").get(0).path("id").asText(), "nodes 必须保留 patchOwned 结果");
        assertEquals(10, content.path("view").path("x").asInt(), "其它顶层字段必须保留");
        assertEquals(3, content.path("dataSources").size());
        JsonNode dsOld = findDataSourcesById(content, "ds_old");
        assertNotNull(dsOld, "既有 dataSources 必须保留");
        assertEquals("旧数据源", dsOld.path("name").asText());
        JsonNode dsStatic = findDataSourcesById(content, "ds_static");
        assertNotNull(dsStatic);
        assertEquals("static", dsStatic.path("type").asText());
        assertEquals("待处理", dsStatic.path("staticData").get(0).path("label").asText());
        JsonNode dsAction = findDataSourcesById(content, "ds_action");
        assertNotNull(dsAction);
        assertEquals("http", dsAction.path("type").asText());
        assertEquals("studio.page.list", dsAction.path("params").path("action").asText());

        // 2) 页面级 + 节点级事件写入 studio_event（scope/nodeId/trigger/triggerParam/actions/enabled/sortNo）
        ArgumentCaptor<StudioEventBatchRequest> eventCaptor = ArgumentCaptor.forClass(StudioEventBatchRequest.class);
        verify(eventService).batchSaveOwned(eq(TENANT), eq(USER), eq(false), eventCaptor.capture());
        StudioEventBatchRequest eventReq = eventCaptor.getValue();
        assertEquals("5", eventReq.getProjectId());
        assertEquals("10", eventReq.getPageId());
        assertEquals(3, eventReq.getUpserts().size());

        StudioEventBatchRequest.StudioEventUpsertItem pageEvent = eventReq.getUpserts().get(0);
        assertEquals("page", pageEvent.getScope());
        assertEquals("", pageEvent.getNodeId(), "页面级事件 nodeId 必须为空串");
        assertEquals("pageLoad", pageEvent.getTrigger());
        assertEquals(0, pageEvent.getSortNo());
        assertEquals("1", pageEvent.getEnabled());
        JsonNode pageActions = JSON.readTree(pageEvent.getActions());
        assertEquals("fetchData", pageActions.get(0).path("type").asText());
        assertEquals("ds_static", pageActions.get(0).path("targetId").asText());

        StudioEventBatchRequest.StudioEventUpsertItem nodeClick = eventReq.getUpserts().get(1);
        assertEquals("component", nodeClick.getScope());
        assertEquals("n1", nodeClick.getNodeId());
        assertEquals("click", nodeClick.getTrigger());
        assertEquals(1, nodeClick.getSortNo());
        assertEquals("1", nodeClick.getEnabled());
        JsonNode clickActions = JSON.readTree(nodeClick.getActions());
        assertEquals("toast", clickActions.get(0).path("type").asText());
        assertEquals("完成", clickActions.get(0).path("params").path("message").asText());

        StudioEventBatchRequest.StudioEventUpsertItem nodeDbl = eventReq.getUpserts().get(2);
        assertEquals("component", nodeDbl.getScope());
        assertEquals("n1", nodeDbl.getNodeId());
        assertEquals("dblclick", nodeDbl.getTrigger());
        assertEquals("12", nodeDbl.getTriggerParam());
        assertEquals(2, nodeDbl.getSortNo());
        assertEquals("0", nodeDbl.getEnabled(), "enabled=false 必须映射为 0");

        // 3) 变量写入 studio_variable（scope global→global、page/local→page；value 文本化；valueType=type）
        ArgumentCaptor<StudioVariableBatchRequest> variableCaptor =
                ArgumentCaptor.forClass(StudioVariableBatchRequest.class);
        verify(variableService).batchSaveOwned(eq(TENANT), eq(USER), eq(false), variableCaptor.capture());
        StudioVariableBatchRequest variableReq = variableCaptor.getValue();
        assertEquals("5", variableReq.getProjectId());
        assertEquals("10", variableReq.getPageId());
        assertEquals(3, variableReq.getUpserts().size());

        StudioVariableBatchRequest.StudioVariableUpsertItem vPage = variableReq.getUpserts().get(0);
        assertEquals("page", vPage.getScope());
        assertEquals("keyword", vPage.getName());
        assertEquals("", vPage.getValue());
        assertEquals("text", vPage.getValueType());
        assertEquals(0, vPage.getSortNo());

        StudioVariableBatchRequest.StudioVariableUpsertItem vGlobal = variableReq.getUpserts().get(1);
        assertEquals("global", vGlobal.getScope());
        assertEquals("totalCount", vGlobal.getName());
        assertEquals("3", vGlobal.getValue(), "数值 defaultValue 必须按 JS 数字文本落 value");
        assertEquals("number", vGlobal.getValueType());
        assertEquals(1, vGlobal.getSortNo());

        StudioVariableBatchRequest.StudioVariableUpsertItem vLocal = variableReq.getUpserts().get(2);
        assertEquals("page", vLocal.getScope(), "local 作用域按既有映射口径降级为 page");
        assertEquals("flag", vLocal.getName());
        assertEquals("true", vLocal.getValue());
        assertEquals("boolean", vLocal.getValueType());
        assertEquals(2, vLocal.getSortNo());
    }

    @Test
    void pagePatchApplyWithoutProtocolFieldsKeepsSinglePatchAndNeverCallsRuntimeServices() {
        StudioAiDraft draft = pagePatchDraft(21L, false);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L))
                .thenReturn(page(10L, 5L, 3, "{\"nodes\":[]}"));
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "应用前快照 · 改版")).thenReturn(101L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "改版")).thenReturn(102L);
        when(draftRepository.markApplied(21L, 2, 4, 101L, 102L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 21L, 3, "改版");

        assertEquals("APPLIED", out.get("status"));
        assertEquals(4, out.get("revision"), "无生成数据源时保持既有单次 patch 与 revision+1");
        assertEquals(0, out.get("appliedDataSources"));
        assertEquals(0, out.get("appliedEvents"));
        assertEquals(0, out.get("appliedVariables"));
        verify(pageService, times(1)).selectOwned(TENANT, USER, false, 10L);
        verify(pageService, never()).updateOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(),
                any(), any(), any());
        verify(eventService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
        verify(variableService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
    }

    @Test
    void pagePatchApplyFailsWhenEventPersistenceFailsAndNeverMarksDraftApplied() {
        StudioAiDraft draft = pagePatchDraft(21L, true);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        StudioPage current = page(10L, 5L, 3, "{\"nodes\":[]}");
        StudioPage patched = page(10L, 5L, 4, "{\"nodes\":[]}");
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(current, patched);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "应用前快照 · 改版")).thenReturn(101L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(pageService.updateOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(4),
                eq(null), eq(null), eq(null), eq(null), anyString())).thenReturn(5);
        when(eventService.batchSaveOwned(eq(TENANT), eq(USER), eq(false), any(StudioEventBatchRequest.class)))
                .thenThrow(new ServiceException("事件保存失败"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 21L, 3, "改版"));
        assertEquals("事件保存失败", ex.getMessage());

        // 异常必须从事务内抛出（由 @Transactional(rollbackFor = Exception.class) 回滚页面补丁/数据源/快照），
        // 草稿不得被 CAS 回填为 APPLIED，应用后快照与后续变量写入不得执行。
        verify(draftRepository, never()).markApplied(any(), any(), any(), any(), any());
        verify(versionService, times(1)).createSnapshotOwned(any(), any(), anyBoolean(), anyLong(), anyLong(), any());
        verify(variableService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
    }

    @Test
    void pagePatchApplyCasFailurePropagatesAfterDataSourcesWriteSoTransactionRollsBack() throws Exception {
        StudioAiDraft draft = pagePatchDraft(21L, true);
        when(draftRepository.selectById(21L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        StudioPage current = page(10L, 5L, 3, "{\"nodes\":[]}");
        StudioPage patched = page(10L, 5L, 4, "{\"nodes\":[]}");
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(current, patched);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "应用前快照 · 改版")).thenReturn(101L);
        when(pageService.patchOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(3), any(), any(), eq(null)))
                .thenReturn(4);
        when(pageService.updateOwned(eq(TENANT), eq(USER), eq(false), eq(10L), eq(4),
                eq(null), eq(null), eq(null), eq(null), anyString())).thenReturn(5);
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 10L, "改版")).thenReturn(102L);
        when(draftRepository.markApplied(21L, 2, 5, 101L, 102L)).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 21L, 3, "改版"));
        assertTrue(ex.getMessage().contains("其他会话处理"));
    }

    @Test
    void pagePatchApplyRejectsMissingRuntimeServicesOrMalformedEventsBeforeAnyWrite() {
        // (a) 事件服务未装配：草稿携带 events 时必须在任何写入前显式拒绝
        StudioAiDraftApplicationService unbound =
                new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
        when(draftRepository.selectById(21L)).thenReturn(pagePatchDraft(21L, true));
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.selectOwned(TENANT, USER, false, 10L)).thenReturn(page(10L, 5L, 3, "{\"nodes\":[]}"));
        ServiceException noEvent = assertThrows(ServiceException.class,
                () -> unbound.applyOwned(TENANT, USER, false, 21L, 3, "改版"));
        assertTrue(noEvent.getMessage().contains("事件服务未装配"));

        // (b) 变量服务未装配：仅含 variables 的草稿
        StudioAiDraftApplicationService noVariable =
                new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
        noVariable.bindTargetDependencies(projectService, eventService, null);
        StudioAiDraft variableOnly = pagePatchDraft(22L, true);
        variableOnly.setPreviewJson("{\"mode\":\"replace\",\"upserts\":[{\"id\":\"n1\",\"name\":\"新按钮\"}],"
                + "\"deletes\":[],\"variables\":[{\"id\":\"v1\",\"name\":\"kw\",\"type\":\"text\","
                + "\"scope\":\"page\",\"defaultValue\":\"\"}]}");
        when(draftRepository.selectById(22L)).thenReturn(variableOnly);
        ServiceException noVar = assertThrows(ServiceException.class,
                () -> noVariable.applyOwned(TENANT, USER, false, 22L, 3, "改版"));
        assertTrue(noVar.getMessage().contains("变量服务未装配"));

        // (c) 事件形状损坏（缺动作链）→ 显式拒绝且不写页面/不建快照
        StudioAiDraft malformed = pagePatchDraft(23L, true);
        malformed.setPreviewJson("{\"mode\":\"replace\",\"upserts\":[{\"id\":\"n1\",\"name\":\"新按钮\"}],"
                + "\"deletes\":[],\"events\":[{\"id\":\"ev_bad\",\"trigger\":\"pageLoad\",\"actions\":[]}]}");
        when(draftRepository.selectById(23L)).thenReturn(malformed);
        ServiceException badEvent = assertThrows(ServiceException.class,
                () -> service.applyOwned(TENANT, USER, false, 23L, 3, "改版"));
        assertTrue(badEvent.getMessage().contains("动作链"));

        verify(pageService, never()).patchOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(), any());
        verify(versionService, never()).createSnapshotOwned(any(), any(), anyBoolean(), anyLong(), anyLong(), any());
        verify(eventService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
        verify(variableService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
    }

    /* ------------------------------------------------------------------ */
    /* NEW_PROJECT / NEW_PAGE                                              */
    /* ------------------------------------------------------------------ */

    @Test
    void newProjectApplyPersistsPerPageEventsVariablesAndDataSourcesKeepingNavigationEvents()
            throws Exception {
        StudioAiDraft draft = targetDraft(31L, "NEW_PROJECT", null, newProjectPreviewJson());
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
        when(draftRepository.markAppliedTarget(31L, 1, 700L, 701L, 1, 801L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 31L, null, "发布");

        assertEquals("APPLIED", out.get("status"));
        assertEquals("700", out.get("projectId"));
        assertEquals("701", out.get("pageId"));
        assertEquals(2, out.get("appliedDataSources"));
        assertEquals(3, out.get("appliedEvents"), "两页协议事件 2 + 1；导航事件不计入协议事件计数");
        assertEquals(2, out.get("appliedVariables"));

        // 页面 content：dataSources 各自写入对应页面
        ArgumentCaptor<String> updatedContent = ArgumentCaptor.forClass(String.class);
        verify(pageService).updateOwned(eq(TENANT), eq(USER), eq(false), eq(701L), eq(0), eq("订单列表"),
                eq(1440), eq(900), eq(null), updatedContent.capture());
        JsonNode listContent = JSON.readTree(updatedContent.getValue());
        assertEquals(1, listContent.path("dataSources").size());
        assertEquals("ds_list", listContent.path("dataSources").get(0).path("id").asText());

        ArgumentCaptor<String> createdContent = ArgumentCaptor.forClass(String.class);
        verify(pageService).createOwned(eq(TENANT), eq(USER), eq(700L), eq("订单详情"), eq(1440), eq(900),
                eq(null), eq(null), createdContent.capture(), eq(null));
        JsonNode detailContent = JSON.readTree(createdContent.getValue());
        assertEquals(1, detailContent.path("dataSources").size());
        assertEquals("ds_detail", detailContent.path("dataSources").get(0).path("id").asText());

        // 每页事件分别写入 studio_event：list 页(701) 协议事件、detail 页(702) 协议事件、list 页导航事件
        ArgumentCaptor<StudioEventBatchRequest> eventCaptor = ArgumentCaptor.forClass(StudioEventBatchRequest.class);
        verify(eventService, times(3)).batchSaveOwned(eq(TENANT), eq(USER), eq(false), eventCaptor.capture());
        List<StudioEventBatchRequest> eventRequests = eventCaptor.getAllValues();

        StudioEventBatchRequest listEvents = eventRequests.get(0);
        assertEquals("700", listEvents.getProjectId());
        assertEquals("701", listEvents.getPageId());
        assertEquals(2, listEvents.getUpserts().size());
        StudioEventBatchRequest.StudioEventUpsertItem listPageLoad = listEvents.getUpserts().get(0);
        assertEquals("page", listPageLoad.getScope());
        assertEquals("", listPageLoad.getNodeId());
        assertEquals("pageLoad", listPageLoad.getTrigger());
        assertEquals("ds_list", JSON.readTree(listPageLoad.getActions()).get(0).path("targetId").asText());
        StudioEventBatchRequest.StudioEventUpsertItem listNodeClick = listEvents.getUpserts().get(1);
        assertEquals("component", listNodeClick.getScope());
        assertEquals("btn_new", listNodeClick.getNodeId());
        assertEquals("click", listNodeClick.getTrigger());
        assertEquals("toast", JSON.readTree(listNodeClick.getActions()).get(0).path("type").asText());

        StudioEventBatchRequest detailEvents = eventRequests.get(1);
        assertEquals("700", detailEvents.getProjectId());
        assertEquals("702", detailEvents.getPageId());
        assertEquals(1, detailEvents.getUpserts().size());
        assertEquals("page", detailEvents.getUpserts().get(0).getScope());
        assertEquals("pageReady", detailEvents.getUpserts().get(0).getTrigger());

        StudioEventBatchRequest navEvents = eventRequests.get(2);
        assertEquals("701", navEvents.getPageId());
        assertEquals(1, navEvents.getUpserts().size());
        StudioEventBatchRequest.StudioEventUpsertItem navItem = navEvents.getUpserts().get(0);
        assertEquals("component", navItem.getScope());
        assertEquals("btn_new", navItem.getNodeId());
        assertEquals("click", navItem.getTrigger());
        JsonNode navActions = JSON.readTree(navItem.getActions());
        assertEquals("navigate", navActions.get(0).path("type").asText());
        assertEquals("702", navActions.get(0).path("targetId").asText(), "导航事件目标必须映射为新建详情页 ID");

        // 每页变量分别写入 studio_variable
        ArgumentCaptor<StudioVariableBatchRequest> varCaptor =
                ArgumentCaptor.forClass(StudioVariableBatchRequest.class);
        verify(variableService, times(2))
                .batchSaveOwned(eq(TENANT), eq(USER), eq(false), varCaptor.capture());
        List<StudioVariableBatchRequest> varRequests = varCaptor.getAllValues();
        StudioVariableBatchRequest listVars = varRequests.get(0);
        assertEquals("700", listVars.getProjectId());
        assertEquals("701", listVars.getPageId());
        assertEquals(1, listVars.getUpserts().size());
        assertEquals("page", listVars.getUpserts().get(0).getScope());
        assertEquals("kw", listVars.getUpserts().get(0).getName());
        assertEquals("", listVars.getUpserts().get(0).getValue());
        assertEquals("text", listVars.getUpserts().get(0).getValueType());

        StudioVariableBatchRequest detailVars = varRequests.get(1);
        assertEquals("702", detailVars.getPageId());
        assertEquals(1, detailVars.getUpserts().size());
        assertEquals("global", detailVars.getUpserts().get(0).getScope());
        assertEquals("total", detailVars.getUpserts().get(0).getName());
        assertEquals("0", detailVars.getUpserts().get(0).getValue());
        assertEquals("number", detailVars.getUpserts().get(0).getValueType());
    }

    @Test
    void newPageApplyPersistsEventsAndVariablesForSinglePage() throws Exception {
        String preview = "{\"targetType\":\"NEW_PAGE\",\"projectId\":5,\"baseRevision\":0,\"pages\":[{\"key\":\"main\","
                + "\"name\":\"新页面\",\"role\":\"page\",\"width\":1440,\"height\":900,"
                + "\"nodes\":[{\"id\":\"n_title\",\"type\":\"text\",\"name\":\"标题\",\"left\":10,\"top\":10,"
                + "\"width\":200,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"新页面\"}}],"
                + "\"dataSources\":[{\"id\":\"ds_main\",\"name\":\"静态\",\"type\":\"static\",\"staticData\":[1,2]}],"
                + "\"variables\":[{\"id\":\"v1\",\"name\":\"kw\",\"type\":\"text\",\"scope\":\"page\",\"defaultValue\":\"abc\"}],"
                + "\"events\":[{\"id\":\"ev_load\",\"trigger\":\"pageLoad\",\"actions\":[{\"type\":\"fetchData\",\"targetId\":\"ds_main\"}]}]}],"
                + "\"events\":[]}";
        StudioAiDraft draft = targetDraft(32L, "NEW_PAGE", 5L, preview);
        when(draftRepository.selectById(32L)).thenReturn(draft);
        doNothing().when(accessGuard).assertAccessibleOwned(5L, USER, false);
        when(pageService.createOwned(eq(TENANT), eq(USER), eq(5L), eq("新页面"), eq(1440), eq(900),
                eq(null), eq(null), anyString(), eq(null)))
                .thenReturn(new StudioPage().setId(91L).setProjectId(5L).setRevision(0));
        when(versionService.createSnapshotOwned(TENANT, USER, false, 5L, 91L, "新建 · 新页面")).thenReturn(911L);
        when(draftRepository.markAppliedTarget(32L, 1, 5L, 91L, 0, 911L)).thenReturn(1);

        Map<String, Object> out = service.applyOwned(TENANT, USER, false, 32L, null, "新建");

        assertEquals("NEW_PAGE", out.get("targetType"));
        assertEquals(1, out.get("appliedDataSources"));
        assertEquals(1, out.get("appliedEvents"));
        assertEquals(1, out.get("appliedVariables"));

        ArgumentCaptor<String> contentCaptor = ArgumentCaptor.forClass(String.class);
        verify(pageService).createOwned(eq(TENANT), eq(USER), eq(5L), eq("新页面"), eq(1440), eq(900),
                eq(null), eq(null), contentCaptor.capture(), eq(null));
        JsonNode content = JSON.readTree(contentCaptor.getValue());
        assertEquals("ds_main", content.path("dataSources").get(0).path("id").asText());

        ArgumentCaptor<StudioEventBatchRequest> eventCaptor = ArgumentCaptor.forClass(StudioEventBatchRequest.class);
        verify(eventService, times(1)).batchSaveOwned(eq(TENANT), eq(USER), eq(false), eventCaptor.capture());
        StudioEventBatchRequest eventReq = eventCaptor.getValue();
        assertEquals("5", eventReq.getProjectId());
        assertEquals("91", eventReq.getPageId());
        assertEquals(1, eventReq.getUpserts().size());
        assertEquals("page", eventReq.getUpserts().get(0).getScope());
        assertEquals("", eventReq.getUpserts().get(0).getNodeId());
        assertEquals("pageLoad", eventReq.getUpserts().get(0).getTrigger());
        assertEquals("ds_main", JSON.readTree(eventReq.getUpserts().get(0).getActions()).get(0).path("targetId").asText());

        ArgumentCaptor<StudioVariableBatchRequest> varCaptor =
                ArgumentCaptor.forClass(StudioVariableBatchRequest.class);
        verify(variableService, times(1))
                .batchSaveOwned(eq(TENANT), eq(USER), eq(false), varCaptor.capture());
        StudioVariableBatchRequest varReq = varCaptor.getValue();
        assertEquals("5", varReq.getProjectId());
        assertEquals("91", varReq.getPageId());
        assertEquals(1, varReq.getUpserts().size());
        assertEquals("page", varReq.getUpserts().get(0).getScope());
        assertEquals("kw", varReq.getUpserts().get(0).getName());
        assertEquals("abc", varReq.getUpserts().get(0).getValue());
    }

    @Test
    void newProjectApplyRejectsMissingVariableServiceBeforeAnyWrite() {
        StudioAiDraft draft = targetDraft(33L, "NEW_PROJECT", null, newProjectPreviewJson());
        when(draftRepository.selectById(33L)).thenReturn(draft);
        StudioAiDraftApplicationService noVariable =
                new StudioAiDraftApplicationService(draftRepository, pageService, versionService, accessGuard);
        noVariable.bindTargetDependencies(projectService, eventService, null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> noVariable.applyOwned(TENANT, USER, false, 33L, null, "发布"));
        assertTrue(ex.getMessage().contains("变量服务未装配"));
        verify(projectService, never()).createOwned(any(), any(), any(), any(), any());
        verify(pageService, never()).createOwned(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(eventService, never()).batchSaveOwned(any(), any(), anyBoolean(), any());
    }

    @Test
    void applyMethodsDeclareTransactionalRollbackForAllExceptions() throws Exception {
        for (String name : List.of("applyOwned", "rollbackOwned")) {
            Method method = Arrays.stream(StudioAiDraftApplicationService.class.getMethods())
                    .filter(m -> m.getName().equals(name))
                    .findFirst()
                    .orElseThrow();
            Transactional tx = method.getAnnotation(Transactional.class);
            assertNotNull(tx, name + " 必须声明 @Transactional");
            assertTrue(Arrays.asList(tx.rollbackFor()).contains(Exception.class),
                    name + " 必须对全部 Exception 回滚");
        }
    }

    /* ------------------------------------------------------------------ */
    /* fixtures                                                            */
    /* ------------------------------------------------------------------ */

    private static StudioPage page(Long id, Long projectId, int revision, String content) {
        return new StudioPage().setId(id).setProjectId(projectId).setRevision(revision).setContent(content);
    }

    private static JsonNode findDataSourcesById(JsonNode root, String id) {
        JsonNode dataSources = root.path("dataSources");
        if (dataSources.isArray()) {
            for (JsonNode item : dataSources) {
                if (id.equals(item.path("id").asText())) {
                    return item;
                }
            }
        }
        return null;
    }

    private static StudioAiDraft pagePatchDraft(Long id, boolean withProtocol) {
        String preview;
        if (!withProtocol) {
            preview = "{\"mode\":\"replace\",\"upserts\":[{\"id\":\"n1\",\"name\":\"新按钮\"}],\"deletes\":[\"old\"]}";
        } else {
            preview = """
                    {
                      "pageId": 10, "projectId": 5, "baseRevision": 3, "mode": "replace",
                      "upserts": [
                        {"id":"n1","type":"button","name":"提交","left":10,"top":10,"width":120,"height":32,
                         "rotate":0,"zIndex":0,"locked":false,"hidden":false,"radius":0,"opacity":1,
                         "parentId":null,"groupId":null,"style":{},"props":{"text":"提交"},
                         "events":[
                           {"id":"ev_click","trigger":"click","actions":[{"type":"toast","params":{"message":"完成"}}]},
                           {"id":"ev_dbl","trigger":"dblclick","triggerParam":12,"enabled":false,
                            "actions":[{"type":"toast","params":{"message":"双击"}}]}
                         ]}
                      ],
                      "deletes": ["old"],
                      "changes": [],
                      "dataSources": [
                        {"id":"ds_static","name":"状态选项","type":"static","staticData":[{"label":"待处理","value":"pending"}]},
                        {"id":"ds_action","name":"订单列表","type":"http","method":"GET",
                         "params":{"action":"studio.page.list","args":"{}"}}
                      ],
                      "variables": [
                        {"id":"v_page","name":"keyword","type":"text","scope":"page","defaultValue":""},
                        {"id":"v_global","name":"totalCount","type":"number","scope":"global","defaultValue":3},
                        {"id":"v_local","name":"flag","type":"boolean","scope":"local","defaultValue":true}
                      ],
                      "events": [
                        {"id":"ev_page_load","trigger":"pageLoad","actions":[{"type":"fetchData","targetId":"ds_static"}]}
                      ]
                    }
                    """;
        }
        return new StudioAiDraft()
                .setId(id)
                .setPageId(10L)
                .setProjectId(5L)
                .setTaskType("UI_GENERATION")
                .setUiMode("PAGE")
                .setPrompt("首页改版")
                .setBaseRevision(3)
                .setStatus("DRAFT")
                .setPreviewJson(preview)
                .setResultJson("{\"taskType\":\"UI_GENERATION\"}")
                .setVersion(2)
                .setCreatedBy(String.valueOf(USER));
    }

    private static StudioAiDraft targetDraft(Long id, String targetType, Long projectId, String preview) {
        return new StudioAiDraft()
                .setId(id)
                .setProjectId(projectId)
                .setPageId(null)
                .setTargetType(targetType)
                .setTaskType("UI_GENERATION")
                .setUiMode("PAGE")
                .setPrompt("订单管理")
                .setBaseRevision(0)
                .setStatus("DRAFT")
                .setPreviewJson(preview)
                .setResultJson("{\"targetType\":\"" + targetType + "\"}")
                .setVersion(1)
                .setCreatedBy(String.valueOf(USER));
    }

    private static String newProjectPreviewJson() {
        return """
                {
                  "targetType": "NEW_PROJECT", "projectName": "订单管理", "projectType": "design",
                  "description": "说明", "baseRevision": 0,
                  "pages": [
                    {"key":"list","name":"订单列表","role":"list","width":1440,"height":900,
                     "nodes":[
                       {"id":"n_title","type":"text","name":"标题","left":10,"top":10,"width":200,"height":32,
                        "rotate":0,"zIndex":0,"locked":false,"hidden":false,"radius":0,"opacity":1,
                        "parentId":null,"groupId":null,"style":{},"props":{"text":"订单列表"}},
                       {"id":"btn_new","type":"button","name":"新建","left":10,"top":60,"width":100,"height":32,
                        "rotate":0,"zIndex":0,"locked":false,"hidden":false,"radius":0,"opacity":1,
                        "parentId":null,"groupId":null,"style":{},"props":{"text":"新建"},
                        "events":[{"id":"ev_btn","trigger":"click","actions":[{"type":"toast","params":{"message":"新建"}}]}]}
                     ],
                     "dataSources":[{"id":"ds_list","name":"列表","type":"static","staticData":[]}],
                     "variables":[{"id":"v_kw","name":"kw","type":"text","scope":"page","defaultValue":""}],
                     "events":[{"id":"ev_list_load","trigger":"pageLoad","actions":[{"type":"fetchData","targetId":"ds_list"}]}]},
                    {"key":"detail","name":"订单详情","role":"detail","width":1440,"height":900,
                     "nodes":[
                       {"id":"n_detail","type":"text","name":"详情","left":10,"top":10,"width":200,"height":32,
                        "rotate":0,"zIndex":0,"locked":false,"hidden":false,"radius":0,"opacity":1,
                        "parentId":null,"groupId":null,"style":{},"props":{"text":"详情"}}
                     ],
                     "dataSources":[{"id":"ds_detail","name":"详情","type":"http","method":"GET",
                      "params":{"action":"studio.page.detail","args":"{}"}}],
                     "variables":[{"id":"v_total","name":"total","type":"number","scope":"global","defaultValue":0}],
                     "events":[{"id":"ev_detail_ready","trigger":"pageReady","actions":[{"type":"toast","params":{"message":"已加载"}}]}]}
                  ],
                  "events":[{"from":"list","nodeId":"btn_new","trigger":"click","to":"detail"}]
                }
                """;
    }
}
