package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据/事件生成协议校验与编译单测。
 * 覆盖 dataSources/variables/fieldValidation/events/condition/repeat 六类字段编译，
 * 未知 Action/外链 URL/脚本注入/非法事件类型/非法字段一律结构化拒绝（不静默剥离），
 * submitForm 仅绑定受治理写 Action 且强制 HITL requiresConfirmation=true。
 */
@Tag("local")
class GenerationProtocolValidatorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String FULL_CONTENT = """
            {"nodes":[
              {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{},"props":{"text":"订单管理"},
               "events":[{"id":"ev_title_click","trigger":"click","actions":[{"type":"navigate","targetId":"detail"}]}]},
              {"id":"n_keyword","type":"input","parentId":null,"name":"关键字","left":40,"top":88,"width":240,"height":32,
               "rotate":0,"style":{},"props":{"placeholder":"请输入关键字"},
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
                {"type":"openDrawer","targetId":"n_submit"},
                {"type":"toast","params":{"message":"欢迎"}}
              ]}
            ]}
            """;

    private static final String SIMPLE_NODE =
            "{\"id\":\"n1\",\"type\":\"text\",\"parentId\":null,\"name\":\"标题\",\"left\":40,\"top\":32,"
                    + "\"width\":320,\"height\":40,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"标题\"}}";

    private static GenerationOutputParser.ParseResult parse(String raw) {
        return GenerationOutputParser.parse(raw);
    }

    private static GenerationProtocolValidator.CompileResult compile(String raw) {
        GenerationOutputParser.ParseResult parsed = parse(raw);
        assertTrue(parsed.ok(), () -> "测试输入应可解析，实际 issues=" + parsed.issues());
        GenerationOutputParser.ParsedPage page = parsed.pages().get(0);
        return GenerationProtocolValidator.compile(page.nodes(), page.payload());
    }

    private static List<String> codes(GenerationProtocolValidator.CompileResult result) {
        List<String> out = new ArrayList<>();
        for (GenerationValidationIssue issue : result.issues()) {
            out.add(issue.code());
        }
        return out;
    }

    private static void assertHasCode(GenerationProtocolValidator.CompileResult result, String code) {
        assertTrue(codes(result).contains(code),
                () -> "期望包含错误码 " + code + "，实际 issues=" + result.issues());
    }

    @Test
    void compilesAllSixFieldCategoriesIntoUiDocumentV2CompatibleShapes() {
        GenerationProtocolValidator.CompileResult result = compile(FULL_CONTENT);

        assertTrue(result.ok(), () -> "完整协议样本应通过编译校验，实际 issues=" + result.issues());

        JsonNode dataSources = result.dataSources();
        assertEquals(3, dataSources.size());
        JsonNode staticDs = dataSources.get(0);
        assertEquals("static", staticDs.path("type").asText());
        assertTrue(staticDs.has("staticData"));
        assertFalse(staticDs.has("url"));

        JsonNode mockDs = dataSources.get(1);
        assertEquals("static", mockDs.path("type").asText());
        assertTrue(mockDs.has("mock"), "mock 数据源编译为 static+mock");
        assertEquals("o1", mockDs.path("mock").get(0).path("id").asText());

        JsonNode actionDs = dataSources.get(2);
        assertEquals("http", actionDs.path("type").asText());
        assertEquals("GET", actionDs.path("method").asText());
        assertEquals("studio.page.list", actionDs.path("params").path("action").asText());
        assertTrue(actionDs.path("params").path("args").isTextual());
        assertTrue(actionDs.path("params").path("args").asText().contains("\"pageNum\":1"));
        assertTrue(actionDs.path("auto").asBoolean());
        assertFalse(actionDs.has("url"));
        assertFalse(actionDs.has("headers"));

        JsonNode variables = result.variables();
        assertEquals(2, variables.size());
        assertEquals("v_keyword", variables.get(0).path("id").asText());
        assertEquals("keyword", variables.get(0).path("name").asText());
        assertEquals("text", variables.get(0).path("type").asText());
        assertEquals("page", variables.get(0).path("scope").asText());
        assertEquals("", variables.get(0).path("defaultValue").asText());
        assertEquals("number", variables.get(1).path("type").asText());
        assertEquals(0, variables.get(1).path("defaultValue").asInt());

        JsonNode events = result.events();
        assertEquals(2, events.size());
        JsonNode pageLoad = events.get(0);
        assertEquals("ev_page_load", pageLoad.path("id").asText());
        assertEquals("pageLoad", pageLoad.path("trigger").asText());
        assertEquals("fetchData", pageLoad.path("actions").get(0).path("type").asText());
        assertEquals("ds_orders", pageLoad.path("actions").get(0).path("targetId").asText());
        JsonNode pageShow = events.get(1);
        assertEquals("pageShow", pageShow.path("trigger").asText());
        assertEquals("navigate", pageShow.path("actions").get(0).path("type").asText());
        assertEquals("detail", pageShow.path("actions").get(0).path("targetId").asText());
        assertEquals("openDrawer", pageShow.path("actions").get(1).path("type").asText());
        assertEquals("n_submit", pageShow.path("actions").get(1).path("targetId").asText());
        assertEquals("toast", pageShow.path("actions").get(2).path("type").asText());

        GeneratedPageData.NodeExtras keywordExtras = result.nodeExtras().get("n_keyword");
        assertNotNull(keywordExtras, "fieldValidation/condition/repeat 应编译为节点扩展");
        assertEquals(Boolean.TRUE, keywordExtras.validation().get("required"));
        assertEquals(List.of("length"), keywordExtras.validation().get("rules"));
        assertEquals(2, ((Number) keywordExtras.validation().get("min")).intValue());
        assertEquals(20, ((Number) keywordExtras.validation().get("max")).intValue());
        assertEquals("请输入2-20字", keywordExtras.validation().get("message"));
        assertEquals("form.showKeyword === true", keywordExtras.condition().get("expression"));
        assertEquals("hide", keywordExtras.condition().get("fallback"));
        assertEquals("ds_static", keywordExtras.repeat().get("source"));
        assertEquals("item", keywordExtras.repeat().get("itemName"));
        assertEquals("idx", keywordExtras.repeat().get("indexName"));
        assertEquals(10, ((Number) keywordExtras.repeat().get("limit")).intValue());

        GeneratedPageData.NodeExtras searchExtras = result.nodeExtras().get("n_search");
        assertNotNull(searchExtras);
        JsonNode searchActions = MAPPER.valueToTree(searchExtras.events()).get(0).path("actions");
        assertEquals(3, searchActions.size());
        assertEquals("validateForm", searchActions.get(0).path("type").asText());
        assertEquals("n_keyword", searchActions.get(0).path("targetId").asText());
        assertEquals("fetchData", searchActions.get(1).path("type").asText());
        assertEquals("ds_orders", searchActions.get(1).path("targetId").asText());

        GeneratedPageData.NodeExtras submitExtras = result.nodeExtras().get("n_submit");
        assertNotNull(submitExtras);
        JsonNode submitActions = MAPPER.valueToTree(submitExtras.events()).get(0).path("actions");
        JsonNode submitForm = submitActions.get(1);
        assertEquals("submitForm", submitForm.path("type").asText());
        assertEquals("studio.page.patch", submitForm.path("params").path("action").asText());
        assertEquals("true", submitForm.path("params").path("requiresConfirmation").asText(),
                "编译时强制写入 HITL 标记 requiresConfirmation=true");
        assertEquals("n_keyword", submitForm.path("params").path("formId").asText());

        // 页面级 events 不包含节点级事件；节点级事件不泄漏到根
        assertEquals(2, result.pageData().events().size());
        assertEquals(4, result.pageData().nodeExtras().size());
    }

    @Test
    void rejectsUnknownAndControlledWriteActionsInDataSources() {
        String raw = "{\"nodes\":[" + SIMPLE_NODE + "],"
                + "\"dataSources\":["
                + "{\"id\":\"ds1\",\"name\":\"未知动作\",\"type\":\"action\",\"actionCode\":\"evil.action\"},"
                + "{\"id\":\"ds2\",\"name\":\"写操作\",\"type\":\"action\",\"actionCode\":\"studio.page.update\"},"
                + "{\"id\":\"ds3\",\"name\":\"缺动作\",\"type\":\"action\"}"
                + "]}";
        GenerationProtocolValidator.CompileResult result = compile(raw);

        assertFalse(result.ok());
        assertEquals(3, codes(result).stream().filter("ACTION_NOT_ALLOWED"::equals).count(),
                () -> "未知/受治理写/缺失 Action 均应被拒绝，实际 issues=" + result.issues());
        assertEquals(0, result.dataSources().size(), "非法数据源不得进入编译产物");
    }

    @Test
    void rejectsExternalUrlAndForbiddenDataSourceFields() {
        String raw = "{\"nodes\":[" + SIMPLE_NODE + "],"
                + "\"dataSources\":["
                + "{\"id\":\"ds1\",\"name\":\"外链\",\"type\":\"static\",\"staticData\":[],"
                + "\"url\":\"https://evil.example.com/x\"},"
                + "{\"id\":\"ds2\",\"name\":\"请求头\",\"type\":\"static\",\"staticData\":[],"
                + "\"headers\":{\"X-Token\":\"1\"}},"
                + "{\"id\":\"ds3\",\"name\":\"自定义\",\"type\":\"static\",\"staticData\":[],\"foo\":\"bar\"},"
                + "{\"id\":\"ds4\",\"name\":\"http 类型\",\"type\":\"http\",\"url\":\"https://evil.example.com/y\"}"
                + "]}";
        GenerationProtocolValidator.CompileResult result = compile(raw);

        assertFalse(result.ok());
        List<String> found = codes(result);
        assertTrue(found.contains("DATA_SOURCE_URL_FORBIDDEN"), () -> "外链字段应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DATA_SOURCE_FIELD_FORBIDDEN"), () -> "未知字段应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DATA_SOURCE_TYPE_INVALID"), () -> "http 类型应被拒绝，实际=" + result.issues());
        assertEquals(0, result.dataSources().size(), "非法数据源不得静默进入编译产物");
    }

    @Test
    void rejectsIllegalEventTypesUrlsTriggersAndDanglingReferences() {
        String raw = "{\"nodes\":["
                + SIMPLE_NODE + ","
                + "{\"id\":\"n2\",\"type\":\"button\",\"parentId\":null,\"name\":\"打开\",\"left\":40,\"top\":96,"
                + "\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"打开\"},"
                + "\"events\":[{\"id\":\"ev_node\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"openUrl\",\"url\":\"https://evil.example.com/\"}"
                + "]}]}"
                + "],\"events\":["
                + "{\"id\":\"ev_page_click\",\"trigger\":\"click\",\"actions\":[{\"type\":\"navigate\",\"targetId\":\"home\"}]},"
                + "{\"id\":\"ev_page_load\",\"trigger\":\"pageLoad\",\"actions\":["
                + "{\"type\":\"fetchData\",\"targetId\":\"ds_missing\"},"
                + "{\"type\":\"setVariable\",\"variable\":{\"id\":\"v_missing\",\"value\":1}},"
                + "{\"type\":\"openDrawer\",\"targetId\":\"ghost\"},"
                + "{\"type\":\"navigate\"}"
                + "]}"
                + "]}";
        GenerationProtocolValidator.CompileResult result = compile(raw);

        assertFalse(result.ok());
        List<String> found = codes(result);
        assertTrue(found.contains("EVENT_URL_FORBIDDEN"), () -> "事件 url 字段应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("EVENT_ACTION_FORBIDDEN"), () -> "openUrl 应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("EVENT_TRIGGER_INVALID"), () -> "页面级 click 触发器应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DANGLING_DATASOURCE_REF"), () -> "fetchData 悬空引用应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DANGLING_VARIABLE_REF"), () -> "setVariable 悬空引用应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("EVENT_TARGET_INVALID"), () -> "openDrawer 目标不存在应被拒绝，实际=" + result.issues());
        assertEquals(0, result.events().size());
        assertTrue(result.nodeExtras().isEmpty(), "含非法动作的节点事件不得进入编译产物");

        String nodePageTrigger = "{\"nodes\":[{\"id\":\"n1\",\"type\":\"button\",\"parentId\":null,\"name\":\"按钮\","
                + "\"left\":0,\"top\":0,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"按钮\"},"
                + "\"events\":[{\"id\":\"ev_bad_trigger\",\"trigger\":\"pageLoad\",\"actions\":["
                + "{\"type\":\"toast\",\"params\":{\"message\":\"x\"}}]}]}]}";
        GenerationProtocolValidator.CompileResult badTrigger = compile(nodePageTrigger);
        assertFalse(badTrigger.ok());
        assertHasCode(badTrigger, "EVENT_TRIGGER_INVALID");
    }

    @Test
    void submitFormBindsControlledWriteActionAndEnforcesHitl() {
        String valid = "{\"nodes\":["
                + "{\"id\":\"n_input\",\"type\":\"input\",\"parentId\":null,\"name\":\"名称\",\"left\":40,\"top\":32,"
                + "\"width\":240,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"placeholder\":\"请输入\"}},"
                + "{\"id\":\"n_submit\",\"type\":\"button\",\"parentId\":null,\"name\":\"保存\",\"left\":40,\"top\":80,"
                + "\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"保存\"},"
                + "\"events\":[{\"id\":\"ev_submit\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"validateForm\",\"targetId\":\"n_input\"},"
                + "{\"type\":\"submitForm\",\"params\":{\"action\":\"studio.page.patch\"}}"
                + "]}]}"
                + "]}";
        GenerationProtocolValidator.CompileResult ok = compile(valid);
        assertTrue(ok.ok(), () -> "受治理写 Action 的 submitForm 应通过编译，实际 issues=" + ok.issues());
        JsonNode action = MAPPER.valueToTree(ok.nodeExtras().get("n_submit").events())
                .get(0).path("actions").get(1);
        assertEquals("submitForm", action.path("type").asText());
        assertEquals("studio.page.patch", action.path("params").path("action").asText());
        assertEquals("true", action.path("params").path("requiresConfirmation").asText());

        String readOnlyAction = "{\"nodes\":[{\"id\":\"n_submit\",\"type\":\"button\",\"parentId\":null,"
                + "\"name\":\"保存\",\"left\":0,\"top\":0,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},"
                + "\"props\":{\"text\":\"保存\"},\"events\":[{\"id\":\"ev1\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"submitForm\",\"params\":{\"action\":\"studio.page.list\"}}]}]}]}";
        GenerationProtocolValidator.CompileResult refusedReadOnly = compile(readOnlyAction);
        assertFalse(refusedReadOnly.ok());
        assertHasCode(refusedReadOnly, "ACTION_NOT_ALLOWED");

        String falseHitl = "{\"nodes\":[{\"id\":\"n_submit\",\"type\":\"button\",\"parentId\":null,"
                + "\"name\":\"保存\",\"left\":0,\"top\":0,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},"
                + "\"props\":{\"text\":\"保存\"},\"events\":[{\"id\":\"ev1\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"submitForm\",\"params\":{\"action\":\"studio.page.patch\","
                + "\"requiresConfirmation\":false}}]}]}]}";
        GenerationProtocolValidator.CompileResult refusedFalse = compile(falseHitl);
        assertFalse(refusedFalse.ok());
        assertHasCode(refusedFalse, "HITL_REQUIRED");

        String missingAction = "{\"nodes\":[{\"id\":\"n_submit\",\"type\":\"button\",\"parentId\":null,"
                + "\"name\":\"保存\",\"left\":0,\"top\":0,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},"
                + "\"props\":{\"text\":\"保存\"},\"events\":[{\"id\":\"ev1\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"submitForm\",\"params\":{\"formId\":\"n_submit\"}}]}]}]}";
        GenerationProtocolValidator.CompileResult refusedMissing = compile(missingAction);
        assertFalse(refusedMissing.ok());
        assertHasCode(refusedMissing, "ACTION_NOT_ALLOWED");
    }

    @Test
    void rejectsInvalidFieldValidationConditionRepeatAndVariables() {
        String raw = "{\"nodes\":["
                + "{\"id\":\"n_input\",\"type\":\"input\",\"parentId\":null,\"name\":\"输入\",\"left\":0,\"top\":0,"
                + "\"width\":200,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"placeholder\":\"x\"},"
                + "\"fieldValidation\":{\"required\":true,\"rules\":[\"bogus\"],\"pattern\":\"[unclosed\","
                + "\"min\":10,\"max\":1}},"
                + "{\"id\":\"n_text\",\"type\":\"text\",\"parentId\":null,\"name\":\"文案\",\"left\":0,\"top\":40,"
                + "\"width\":200,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"x\"},"
                + "\"condition\":{\"expression\":\"\",\"fallback\":\"explode\"},"
                + "\"repeat\":{\"source\":\"ds\",\"itemName\":\"\",\"indexName\":\"idx\",\"limit\":0}}"
                + "],\"variables\":["
                + "{\"id\":\"v1\",\"name\":\"count\",\"type\":\"number\",\"scope\":\"page\",\"defaultValue\":\"abc\"},"
                + "{\"id\":\"v2\",\"name\":\"flag\",\"type\":\"text\",\"scope\":\"weird\",\"defaultValue\":\"x\"},"
                + "{\"id\":\"v3\",\"name\":\"dup\",\"type\":\"text\",\"scope\":\"page\",\"defaultValue\":\"a\"},"
                + "{\"id\":\"v4\",\"name\":\"dup\",\"type\":\"text\",\"scope\":\"page\",\"defaultValue\":\"b\"}"
                + "]}";
        GenerationProtocolValidator.CompileResult result = compile(raw);

        assertFalse(result.ok());
        List<String> found = codes(result);
        assertTrue(found.contains("FIELD_VALIDATION_INVALID"),
                () -> "非法 fieldValidation 应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("CONDITION_INVALID"), () -> "非法 condition 应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("REPEAT_INVALID"), () -> "非法 repeat 应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("VARIABLE_DEFAULT_TYPE_MISMATCH"),
                () -> "变量默认值类型不匹配应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("VARIABLE_INVALID"), () -> "非法作用域应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DUPLICATE_VARIABLE_NAME"),
                () -> "同作用域变量名重复应被拒绝，实际=" + result.issues());
        assertEquals(1, result.variables().size(), "仅首个合法的同名变量进入编译产物");
        assertTrue(result.nodeExtras().isEmpty(), "非法节点扩展不得进入编译产物");
    }

    @Test
    void rejectsDuplicateDataSourceAndEventIds() {
        String raw = "{\"nodes\":[" + SIMPLE_NODE + "],"
                + "\"dataSources\":["
                + "{\"id\":\"ds_dup\",\"name\":\"A\",\"type\":\"static\",\"staticData\":[]},"
                + "{\"id\":\"ds_dup\",\"name\":\"B\",\"type\":\"static\",\"staticData\":[]}"
                + "],\"events\":["
                + "{\"id\":\"ev_dup\",\"trigger\":\"pageLoad\",\"actions\":[{\"type\":\"fetchData\",\"targetId\":\"ds_dup\"}]},"
                + "{\"id\":\"ev_dup\",\"trigger\":\"pageShow\",\"actions\":[{\"type\":\"fetchData\",\"targetId\":\"ds_dup\"}]}"
                + "]}";
        GenerationProtocolValidator.CompileResult result = compile(raw);

        assertFalse(result.ok());
        List<String> found = codes(result);
        assertTrue(found.contains("DUPLICATE_DATASOURCE_ID"), () -> "重复数据源 id 应被拒绝，实际=" + result.issues());
        assertTrue(found.contains("DUPLICATE_EVENT_ID"), () -> "重复事件 id 应被拒绝，实际=" + result.issues());
    }

    @Test
    void parserRejectsScriptInjectionInProtocolFieldsAndExtractsPayload() {
        String injectedDataSource = "{\"nodes\":[" + SIMPLE_NODE + "],"
                + "\"dataSources\":[{\"id\":\"ds1\",\"name\":\"XSS\",\"type\":\"static\","
                + "\"staticData\":\"<script>alert(1)</script>\"}]}";
        GenerationOutputParser.ParseResult badDataSource = parse(injectedDataSource);
        assertFalse(badDataSource.ok(), "协议字段中的脚本注入必须被解析器拒绝");
        assertEquals("UNSAFE_CONTENT", badDataSource.issues().get(0).code());
        assertTrue(badDataSource.issues().get(0).path().contains("dataSources"));

        String injectedEvent = "{\"nodes\":[{\"id\":\"n1\",\"type\":\"button\",\"parentId\":null,\"name\":\"按钮\","
                + "\"left\":0,\"top\":0,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"按钮\"},"
                + "\"events\":[{\"id\":\"ev1\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"toast\",\"params\":{\"message\":\"javascript:alert(1)\"}}]}]}]}";
        GenerationOutputParser.ParseResult badEvent = parse(injectedEvent);
        assertFalse(badEvent.ok(), "事件参数中的 javascript: 必须被解析器拒绝");
        assertEquals("UNSAFE_CONTENT", badEvent.issues().get(0).code());

        GenerationOutputParser.ParseResult good = parse(FULL_CONTENT);
        assertTrue(good.ok(), () -> "合法样本应可解析，实际 issues=" + good.issues());
        GenerationProtocolPayload payload = good.pages().get(0).payload();
        assertTrue(payload.hasAny());
        assertNotNull(payload.dataSources());
        assertEquals(3, payload.dataSources().size());
        assertNotNull(payload.variables());
        assertEquals(2, payload.variables().size());
        assertNotNull(payload.events());
        assertEquals(2, payload.events().size());
        assertTrue(payload.nodeExtras().containsKey("n_keyword"));
        Map<String, GenerationProtocolPayload.NodeExtras> extras = payload.nodeExtras();
        assertEquals(4, extras.size());
        assertNotNull(extras.get("n_submit").events());
    }
}
