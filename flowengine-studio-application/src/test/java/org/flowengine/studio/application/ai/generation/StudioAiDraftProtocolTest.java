package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-12：草稿服务协议重载验收。
 * createDraftWithProtocol / createTargetDraftWithProtocol 把编译后的 dataSources/variables/events
 * 与节点级 props.validation/condition/repeat/events 写入草稿预览；旧 createDraft 路径不带协议字段。
 */
@Tag("local")
class StudioAiDraftProtocolTest {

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

    private static AiGeneratedNode node() {
        return new AiGeneratedNode("n1", "text", null, "标题", 40, 32, 320, 40, 0,
                Map.of(), Map.of("text", "订单管理"));
    }

    private static AiGenerationRequest request() {
        return new AiGenerationRequest(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE,
                "做一个订单页面", "{}", "{}", 1024);
    }

    private static AiGenerationResult result() {
        return new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE,
                List.of(node()), List.of());
    }

    private static GeneratedPageData pageData() {
        Map<String, Object> validation = new LinkedHashMap<>();
        validation.put("required", true);
        validation.put("rules", List.of("length"));
        validation.put("min", 2);
        validation.put("max", 20);
        validation.put("message", "请输入2-20字");
        Map<String, Object> condition = new LinkedHashMap<>();
        condition.put("expression", "form.show === true");
        condition.put("fallback", "hide");
        Map<String, Object> repeat = new LinkedHashMap<>();
        repeat.put("source", "ds_static");
        repeat.put("itemName", "item");
        repeat.put("indexName", "idx");
        repeat.put("limit", 10);
        Map<String, Object> eventAction = new LinkedHashMap<>();
        eventAction.put("type", "toast");
        eventAction.put("params", Map.of("message", "完成"));
        Map<String, Object> nodeEvent = new LinkedHashMap<>();
        nodeEvent.put("id", "ev_click");
        nodeEvent.put("trigger", "click");
        nodeEvent.put("actions", List.of(eventAction));
        GeneratedPageData.NodeExtras extras = new GeneratedPageData.NodeExtras(
                validation, condition, repeat, List.of(nodeEvent));
        Map<String, Object> staticDs = new LinkedHashMap<>();
        staticDs.put("id", "ds_static");
        staticDs.put("name", "状态选项");
        staticDs.put("type", "static");
        staticDs.put("staticData", List.of(Map.of("label", "待处理", "value", "pending")));
        Map<String, Object> variable = new LinkedHashMap<>();
        variable.put("id", "v1");
        variable.put("name", "keyword");
        variable.put("type", "text");
        variable.put("scope", "page");
        variable.put("defaultValue", "");
        Map<String, Object> pageEvent = new LinkedHashMap<>();
        pageEvent.put("id", "ev_page_load");
        pageEvent.put("trigger", "pageLoad");
        pageEvent.put("actions", List.of(Map.of("type", "fetchData", "targetId", "ds_static")));
        return new GeneratedPageData(List.of(staticDs), List.of(variable), List.of(pageEvent),
                Map.of("n1", extras));
    }

    private void stubPage(StudioPage page) {
        when(pageService.selectOwned(TENANT, USER, false, page.getId())).thenReturn(page);
        doNothing().when(accessGuard).assertAccessibleOwned(page.getProjectId(), USER, false);
    }

    @Test
    void createDraftWithProtocolWritesPageDataAndNodeExtrasIntoPreview() throws Exception {
        StudioPage page = new StudioPage().setId(10L).setProjectId(5L).setRevision(3)
                .setContent("{\"nodes\":[]}");
        stubPage(page);

        StudioAiDraft draft = service.createDraftWithProtocol(TENANT, USER, false, 10L, "p1",
                request(), result(), pageData());

        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        assertEquals(1, preview.path("dataSources").size());
        assertEquals("ds_static", preview.path("dataSources").get(0).path("id").asText());
        assertEquals(1, preview.path("variables").size());
        assertEquals("keyword", preview.path("variables").get(0).path("name").asText());
        assertEquals(1, preview.path("events").size());
        assertEquals("pageLoad", preview.path("events").get(0).path("trigger").asText());

        JsonNode upsert = preview.path("upserts").get(0);
        assertTrue(upsert.path("props").path("validation").path("required").asBoolean());
        assertEquals(2, upsert.path("props").path("validation").path("min").asInt());
        assertEquals("form.show === true", upsert.path("condition").path("expression").asText());
        assertEquals("hide", upsert.path("condition").path("fallback").asText());
        assertEquals("ds_static", upsert.path("repeat").path("source").asText());
        assertEquals("ev_click", upsert.path("events").get(0).path("id").asText());
        assertEquals("toast", upsert.path("events").get(0).path("actions").get(0).path("type").asText());
    }

    @Test
    void legacyCreateDraftPreviewDoesNotIncludeProtocolFields() throws Exception {
        StudioPage page = new StudioPage().setId(10L).setProjectId(5L).setRevision(3)
                .setContent("{\"nodes\":[]}");
        stubPage(page);

        StudioAiDraft draft = service.createDraft(TENANT, USER, false, 10L, "p1", request(), result());

        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        assertFalse(preview.has("dataSources"));
        assertFalse(preview.has("variables"));
        assertFalse(preview.has("events"));
        JsonNode upsert = preview.path("upserts").get(0);
        assertFalse(upsert.has("condition"));
        assertFalse(upsert.has("repeat"));
        assertFalse(upsert.has("events"));
        assertFalse(upsert.path("props").has("validation"));
    }

    @Test
    void createTargetDraftWithProtocolWritesPerPageDataAndCanvasExtras() throws Exception {
        StudioPage page = new StudioPage().setId(10L).setProjectId(5L).setRevision(3)
                .setContent("{\"nodes\":[]}");
        stubPage(page);

        StudioAiDraft draft = service.createTargetDraftWithProtocol(TENANT, USER, false, "NEW_PAGE",
                5L, null, null, null, "p1", "做一个订单页面",
                List.of(new DraftPagePlan("main", "订单页", "page", List.of(node()))),
                List.of(), null, null, Map.of("main", pageData()));

        assertEquals("NEW_PAGE", draft.getTargetType());
        JsonNode preview = JSON.readTree(draft.getPreviewJson());
        JsonNode pageNode = preview.path("pages").get(0);
        assertEquals("main", pageNode.path("key").asText());
        assertEquals(1, pageNode.path("dataSources").size());
        assertEquals(1, pageNode.path("variables").size());
        assertEquals(1, pageNode.path("events").size());
        JsonNode canvasNode = pageNode.path("nodes").get(0);
        assertTrue(canvasNode.path("props").path("validation").path("required").asBoolean());
        assertEquals("hide", canvasNode.path("condition").path("fallback").asText());
        assertEquals("ds_static", canvasNode.path("repeat").path("source").asText());
        assertEquals("ev_click", canvasNode.path("events").get(0).path("id").asText());
    }

    @Test
    void createTargetDraftWithProtocolWithoutPageDataOmitsProtocolFields() throws Exception {
        StudioPage page = new StudioPage().setId(10L).setProjectId(5L).setRevision(3)
                .setContent("{\"nodes\":[]}");
        stubPage(page);

        StudioAiDraft draft = service.createTargetDraftWithProtocol(TENANT, USER, false, "NEW_PAGE",
                5L, null, null, null, "p1", "做一个订单页面",
                List.of(new DraftPagePlan("main", "订单页", "page", List.of(node()))),
                List.of(), null, null, Map.of());

        JsonNode pagNode = JSON.readTree(draft.getPreviewJson()).path("pages").get(0);
        assertFalse(pagNode.has("dataSources"));
        assertFalse(pagNode.has("variables"));
        assertFalse(pagNode.has("events"));
        assertFalse(pagNode.path("nodes").get(0).has("condition"));
    }
}
