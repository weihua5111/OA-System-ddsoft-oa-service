package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261227-chenweihua STUDIO-AI-12：生成编排集成验收（脚本化假模型，不依赖真实 LLM）。
 * 验证协议扩展经解析→校验→修复轮→草稿落库全链路贯通：
 * 合法产物落 createDraftWithProtocol/createTargetDraftWithProtocol；未知 Action/外链 URL 等协议违规
 * 进入修复轮（非静默剥离）；修复耗尽返回结构化失败且不落草稿。
 */
@Tag("local")
class GenerationProtocolOrchestrationTest {

    private static final String PROTOCOL_CONTENT = """
            {"nodes":[
              {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{},"props":{"text":"订单管理"}},
              {"id":"n_keyword","type":"input","parentId":null,"name":"关键字","left":40,"top":88,"width":240,"height":32,
               "rotate":0,"style":{},"props":{"label":"关键字","placeholder":"请输入关键字","maxLength":20,"value":""},
               "fieldValidation":{"required":true,"rules":["length"],"min":2,"max":20,"message":"请输入2-20字"},
               "condition":{"expression":"form.showKeyword === true","fallback":"hide"},
               "repeat":{"source":"ds_static","itemName":"item","indexName":"idx","limit":10}},
              {"id":"n_search","type":"button","parentId":null,"name":"查询","left":40,"top":136,"width":120,"height":32,
               "rotate":0,"style":{},"props":{"text":"查询"},
               "events":[{"id":"ev_search_click","trigger":"click","actions":[
                 {"type":"validateForm","targetId":"n_keyword"},
                 {"type":"fetchData","targetId":"ds_orders"},
                 {"type":"toast","params":{"message":"查询完成","type":"success"}}
               ]}]},
              {"id":"n_submit","type":"button","parentId":null,"name":"保存","left":180,"top":136,"width":120,"height":32,
               "rotate":0,"style":{},"props":{"text":"保存"},
               "events":[{"id":"ev_submit_click","trigger":"click","actions":[
                 {"type":"validateForm","targetId":"n_keyword"},
                 {"type":"submitForm","params":{"action":"studio.page.patch","formId":"n_keyword"}}
               ]}]}
            ],
            "dataSources":[
              {"id":"ds_static","name":"状态选项","type":"static","staticData":[{"label":"待处理","value":"pending"}]},
              {"id":"ds_mock","name":"订单模拟","type":"mock","mock":[{"id":"o1","title":"订单1"}]},
              {"id":"ds_orders","name":"订单列表","type":"action","actionCode":"studio.page.list",
               "args":{"pageNum":1,"pageSize":20},"auto":true}
            ],
            "variables":[
              {"id":"v_keyword","name":"keyword","type":"text","scope":"page","defaultValue":""},
              {"id":"v_count","name":"orderCount","type":"number","scope":"page","defaultValue":0}
            ],
            "events":[
              {"id":"ev_page_load","trigger":"pageLoad","actions":[{"type":"fetchData","targetId":"ds_orders"}]},
              {"id":"ev_page_show","trigger":"pageShow","actions":[
                {"type":"navigate","targetId":"detail"},
                {"type":"toast","params":{"message":"欢迎"}}
              ]}
            ]}
            """;

    private static final String UNKNOWN_ACTION_CONTENT = """
            {"nodes":[
              {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{},"props":{"text":"订单管理"}}
            ],
            "dataSources":[
              {"id":"ds_evil","name":"未知动作","type":"action","actionCode":"evil.execute"}
            ]}
            """;

    private static final String EXTERNAL_URL_CONTENT = """
            {"nodes":[
              {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{},"props":{"text":"订单管理"}}
            ],
            "dataSources":[
              {"id":"ds_ext","name":"外链数据","type":"static","staticData":[],
               "url":"https://evil.example.com/orders"}
            ]}
            """;

    private static StudioAiDraft protocolPageDraft() {
        return new StudioAiDraft()
                .setId(777L)
                .setProjectId(GenerationTestSupport.PROJECT_ID)
                .setPageId(GenerationTestSupport.PAGE_ID)
                .setBaseRevision(3)
                .setStatus("DRAFT")
                .setPreviewJson(GenerationTestSupport.PREVIEW_JSON)
                .setResultJson("{}")
                .setCreateTime(LocalDateTime.now());
    }

    private static StudioAiDraft protocolTargetDraft(String targetType) {
        return new StudioAiDraft()
                .setId(888L)
                .setTargetType(targetType)
                .setProjectId(GenerationTestSupport.PROJECT_ID)
                .setBaseRevision(0)
                .setStatus("DRAFT")
                .setPreviewJson("{\"targetType\":\"" + targetType + "\",\"nodeCount\":4}")
                .setResultJson("{}")
                .setCreateTime(LocalDateTime.now());
    }

    @SuppressWarnings("unchecked")
    private static void stubProtocolPageDraft(GenerationTestSupport.Fixture fixture) {
        when(fixture.draftService.createDraftWithProtocol(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any(), any())).thenReturn(protocolPageDraft());
    }

    @SuppressWarnings("unchecked")
    private static void stubProtocolTargetDraft(GenerationTestSupport.Fixture fixture) {
        when(fixture.draftService.createTargetDraftWithProtocol(any(), anyLong(), anyBoolean(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(protocolTargetDraft("NEW_PROJECT"));
    }

    @Test
    void protocolContentFlowsThroughProtocolDraftAndPreview() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        stubProtocolPageDraft(fixture);
        fixture.modelPort.then(PROTOCOL_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals("SUCCEEDED", result.status().name(),
                () -> "协议内容应成功落草稿，events=" + events.stream().map(GenerationEvent::name).toList());
        assertEquals(777L, result.draftId());
        assertEquals(1, fixture.modelPort.requests.size());
        assertEquals("SUCCEEDED", events.get(events.size() - 1).data().get("status"));

        ArgumentCaptor<GeneratedPageData> dataCaptor = ArgumentCaptor.forClass(GeneratedPageData.class);
        verify(fixture.draftService).createDraftWithProtocol(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any(), dataCaptor.capture());
        GeneratedPageData data = dataCaptor.getValue();
        assertFalse(data.isEmpty());
        assertEquals(3, data.dataSources().size());
        assertEquals(2, data.variables().size());
        assertEquals(2, data.events().size());
        assertTrue(data.nodeExtras().containsKey("n_keyword"));
        assertTrue(data.nodeExtras().containsKey("n_submit"));
        verify(fixture.draftService, never()).createDraft(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any());

        // SSE 中 section 事件携带的节点含编译后的 props.validation/condition/repeat/events
        GenerationEvent section = events.stream().filter(e -> "section".equals(e.name())).findFirst()
                .orElseThrow(() -> new AssertionError("缺少 section 事件"));
        Object nodes = section.data().get("nodes");
        assertTrue(nodes instanceof List<?>);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> nodeList = (List<Map<String, Object>>) nodes;
        Map<String, Object> keyword = nodeList.stream()
                .filter(n -> "n_keyword".equals(n.get("id"))).findFirst().orElse(null);
        assertTrue(keyword != null && keyword.containsKey("condition") && keyword.containsKey("repeat"),
                "section 节点应携带编译后的 condition/repeat");
    }

    @Test
    void protocolViolationEntersRepairRoundWithStructuredIssueCodes() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        stubProtocolPageDraft(fixture);
        fixture.modelPort.then(UNKNOWN_ACTION_CONTENT).then(PROTOCOL_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals("SUCCEEDED", result.status().name(),
                () -> "首轮协议违规后修复成功，events=" + events.stream().map(GenerationEvent::name).toList());
        assertEquals(2, fixture.modelPort.requests.size(), "应触发 1 轮修复调用");
        assertTrue(events.stream().anyMatch(e -> e.type() == GenerationEventType.REPAIR),
                "协议违规必须进入修复轮并发出 repair 事件");
        List<Map<String, Object>> firstValidationErrors = events.stream()
                .filter(e -> e.type() == GenerationEventType.VALIDATION)
                .map(e -> e.data().get("errors"))
                .filter(List.class::isInstance)
                .map(errors -> (List<Map<String, Object>>) errors)
                .filter(list -> !list.isEmpty())
                .findFirst().orElseThrow(() -> new AssertionError("缺少带结构化错误的 validation 事件"));
        assertTrue(firstValidationErrors.stream().anyMatch(err -> "ACTION_NOT_ALLOWED".equals(err.get("code"))),
                "validation 事件应包含 ACTION_NOT_ALLOWED 结构化问题");
        String repairPrompt = fixture.modelPort.requests.get(1).userPrompt();
        assertTrue(repairPrompt.contains("ACTION_NOT_ALLOWED"),
                "修复提示应包含结构化错误码，便于模型纠正而非静默剥离");
        verify(fixture.draftService).createDraftWithProtocol(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any(), any());
    }

    @Test
    void externalUrlViolationIsRejectedAndNeverCreatesDraftWhenRepairExhausted() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        stubProtocolPageDraft(fixture);
        fixture.modelPort.then(EXTERNAL_URL_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals("FAILED", result.status().name());
        assertEquals("VALIDATION_FAILED", result.errorCode());
        assertEquals(1 + StudioAiGenerationApplicationService.MAX_REPAIR_ROUNDS, fixture.modelPort.requests.size());
        assertEquals("FAILED", events.get(events.size() - 1).data().get("status"));
        verify(fixture.draftService, never()).createDraft(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any());
        verify(fixture.draftService, never()).createDraftWithProtocol(any(), anyLong(), anyBoolean(), anyLong(),
                any(), any(), any(), any());
        boolean hasUrlForbidden = events.stream()
                .filter(e -> e.type() == GenerationEventType.VALIDATION)
                .map(e -> e.data().get("errors"))
                .filter(List.class::isInstance)
                .map(errors -> (List<Map<String, Object>>) errors)
                .flatMap(List::stream)
                .anyMatch(err -> "DATA_SOURCE_URL_FORBIDDEN".equals(err.get("code")));
        assertTrue(hasUrlForbidden, "外链 URL 必须以 DATA_SOURCE_URL_FORBIDDEN 结构化拒绝并进入修复");
    }

    @Test
    void newPageProtocolContentCreatesTargetDraftWithProtocol() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        stubProtocolTargetDraft(fixture);
        fixture.modelPort.then(PROTOCOL_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE,
                GenerationTestSupport.PROJECT_ID, null, "session-1", null, null,
                "新建一个订单列表页", "{}", "{}", 1024, null, null, 5000L);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals("SUCCEEDED", result.status().name(),
                () -> "新建页面协议内容应成功，events=" + events.stream().map(GenerationEvent::name).toList());
        ArgumentCaptor<Map<String, GeneratedPageData>> mapCaptor = ArgumentCaptor.forClass(Map.class);
        verify(fixture.draftService).createTargetDraftWithProtocol(any(), anyLong(), anyBoolean(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), mapCaptor.capture());
        Map<String, GeneratedPageData> pageDataByKey = mapCaptor.getValue();
        assertTrue(pageDataByKey.containsKey("main"));
        assertEquals(3, pageDataByKey.get("main").dataSources().size());
        verify(fixture.draftService, never()).createTargetDraft(any(), anyLong(), anyBoolean(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void multiPageProtocolContentKeepsPerPageDataSourcesAndEvents() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        stubProtocolTargetDraft(fixture);
        String multiPage = """
                {"pages":[
                  {"key":"list","name":"订单列表","role":"list",
                   "nodes":[
                     {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,
                      "height":40,"rotate":0,"style":{},"props":{"text":"订单列表"}},
                     {"id":"n_btn","type":"button","parentId":null,"name":"查询","left":40,"top":96,"width":120,
                      "height":32,"rotate":0,"style":{},"props":{"text":"查询"}}
                   ],
                   "dataSources":[
                     {"id":"ds_orders","name":"订单列表","type":"action","actionCode":"studio.page.list"}
                   ],
                   "variables":[
                     {"id":"v_keyword","name":"keyword","type":"text","scope":"page","defaultValue":""}
                   ],
                   "events":[
                     {"id":"ev_list_load","trigger":"pageLoad","actions":[{"type":"fetchData","targetId":"ds_orders"}]}
                   ]},
                  {"key":"detail","name":"订单详情","role":"detail",
                   "nodes":[
                     {"id":"n_detail","type":"text","parentId":null,"name":"详情","left":40,"top":32,"width":320,
                      "height":40,"rotate":0,"style":{},"props":{"text":"订单详情"}}
                   ]}
                ],
                "events":[{"from":"list","nodeId":"n_btn","trigger":"click","to":"detail"}]}
                """;
        fixture.modelPort.then(multiPage);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PROJECT, null, null,
                "session-1", null, null, "做一个订单管理模块", "{}", "{}", 2048, null, null, 5000L,
                "NEW_PROJECT", "订单管理", "design", null, null);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals("SUCCEEDED", result.status().name(),
                () -> "多页协议内容应成功，events=" + events.stream().map(GenerationEvent::name).toList());
        ArgumentCaptor<Map<String, GeneratedPageData>> mapCaptor = ArgumentCaptor.forClass(Map.class);
        verify(fixture.draftService).createTargetDraftWithProtocol(any(), anyLong(), anyBoolean(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), mapCaptor.capture());
        Map<String, GeneratedPageData> pageDataByKey = mapCaptor.getValue();
        assertTrue(pageDataByKey.containsKey("list"));
        assertFalse(pageDataByKey.containsKey("detail"), "未声明扩展的页面不写入 pageData");
        GeneratedPageData listData = pageDataByKey.get("list");
        assertEquals(1, listData.dataSources().size());
        assertEquals("studio.page.list",
                listData.dataSources().get(0).get("params") instanceof Map<?, ?> params
                        ? String.valueOf(params.get("action")) : null);
        assertEquals(1, listData.variables().size());
        assertEquals(1, listData.events().size());
        assertEquals("pageLoad", listData.events().get(0).get("trigger"));
    }
}
