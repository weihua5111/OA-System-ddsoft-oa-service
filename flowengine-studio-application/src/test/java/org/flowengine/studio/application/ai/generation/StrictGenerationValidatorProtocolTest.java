package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.document.UiDocumentValidateOptions;
import org.flowengine.studio.application.document.UiDocumentValidationSummary;
import org.flowengine.studio.application.document.UiDocumentValidator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua STUDIO-AI-12：生成协议 × STUDIO-AI-11 严格校验 × UI Document v2 Schema 全链路编译验收。
 * 合法协议样本编译产物通过 ui-document-v2.schema.json（UiDocumentValidator）与 AI-11 严格校验；
 * 未知 Action/外链 URL/脚本注入/非法事件类型一律结构化拒绝（不静默剥离）。
 */
@Tag("local")
class StrictGenerationValidatorProtocolTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String PROTOCOL_CONTENT = """
            {"nodes":[
              {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
               "rotate":0,"style":{},"props":{"text":"订单管理"},
               "events":[{"id":"ev_title_click","trigger":"click","actions":[{"type":"navigate","targetId":"detail"}]}]},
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
                {"type":"openDrawer","targetId":"n_submit"},
                {"type":"toast","params":{"message":"欢迎"}}
              ]}
            ]}
            """;

    private final StrictGenerationValidatorAdapter strict = new StrictGenerationValidatorAdapter();
    private final DefaultGenerationValidatorAdapter legacy = new DefaultGenerationValidatorAdapter();

    private static GenerationOutputParser.ParsedPage parsedPage(String raw) {
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(raw);
        assertTrue(parsed.ok(), () -> "测试输入应可解析，实际 issues=" + parsed.issues());
        return parsed.pages().get(0);
    }

    private static JsonNode nodeById(JsonNode document, String id) {
        for (JsonNode node : document.path("nodes")) {
            if (id.equals(node.path("id").asText())) {
                return node;
            }
        }
        return null;
    }

    private static List<String> issueCodes(GenerationValidationOutcome outcome) {
        List<String> out = new ArrayList<>();
        for (GenerationValidationIssue issue : outcome.issues()) {
            out.add(issue.code());
        }
        return out;
    }

    @Test
    void validProtocolSamplePassesStrictValidationAndUiDocumentV2Schema() {
        GenerationOutputParser.ParsedPage page = parsedPage(PROTOCOL_CONTENT);

        GenerationValidationOutcome outcome = strict.compileAndValidate(page.nodes(), page.payload());

        assertTrue(outcome.ok(), () -> "完整协议样本应通过严格校验，实际 issues=" + outcome.issues());
        JsonNode document = outcome.compiledDocument();
        assertNotNull(document);
        assertEquals("2.0", document.path("version").asText());
        assertEquals(4, document.path("nodes").size());

        // 产物必须通过只读 UI Document v2 Schema 校验
        UiDocumentValidationSummary summary =
                UiDocumentValidator.validate(document, UiDocumentValidateOptions.defaults());
        assertTrue(summary.ok(), () -> "编译产物必须通过 ui-document-v2.schema.json 校验，实际 errors="
                + summary.errors());

        // dataSources / variables / events
        assertEquals(3, document.path("dataSources").size());
        JsonNode actionDs = null;
        for (JsonNode ds : document.path("dataSources")) {
            if ("ds_orders".equals(ds.path("id").asText())) {
                actionDs = ds;
            }
        }
        assertNotNull(actionDs);
        assertEquals("http", actionDs.path("type").asText());
        assertEquals("GET", actionDs.path("method").asText());
        assertEquals("studio.page.list", actionDs.path("params").path("action").asText());
        assertFalse(actionDs.has("url"), "编译产物不得携带外链 url");

        assertEquals(2, document.path("variables").size());
        assertEquals(2, document.path("events").size());
        assertEquals("pageLoad", document.path("events").get(0).path("trigger").asText());

        // 节点扩展：props.validation / condition / repeat / events
        JsonNode keyword = nodeById(document, "n_keyword");
        assertNotNull(keyword);
        assertEquals(Boolean.TRUE, keyword.path("props").path("validation").path("required").asBoolean());
        assertEquals("length", keyword.path("props").path("validation").path("rules").get(0).asText());
        assertEquals(2, keyword.path("props").path("validation").path("min").asInt());
        assertEquals("form.showKeyword === true", keyword.path("condition").path("expression").asText());
        assertEquals("hide", keyword.path("condition").path("fallback").asText());
        assertEquals("ds_static", keyword.path("repeat").path("source").asText());
        assertEquals(10, keyword.path("repeat").path("limit").asInt());

        JsonNode submit = nodeById(document, "n_submit");
        assertNotNull(submit);
        assertTrue(submit.path("events").isArray());
        JsonNode submitForm = submit.path("events").get(0).path("actions").get(1);
        assertEquals("submitForm", submitForm.path("type").asText());
        assertEquals("studio.page.patch", submitForm.path("params").path("action").asText());
        assertEquals("true", submitForm.path("params").path("requiresConfirmation").asText());

        JsonNode search = nodeById(document, "n_search");
        assertNotNull(search);
        assertEquals("fetchData", search.path("events").get(0).path("actions").get(1).path("type").asText());
    }

    @Test
    void defaultAdapterAlsoCompilesProtocolPayload() {
        GenerationOutputParser.ParsedPage page = parsedPage(PROTOCOL_CONTENT);

        GenerationValidationOutcome outcome = legacy.compileAndValidate(page.nodes(), page.payload());

        assertTrue(outcome.ok(), () -> "默认适配器协议路径应通过，实际 issues=" + outcome.issues());
        JsonNode document = outcome.compiledDocument();
        assertNotNull(document);
        assertEquals(3, document.path("dataSources").size());
        assertEquals(2, document.path("variables").size());
        JsonNode keyword = nodeById(document, "n_keyword");
        assertNotNull(keyword);
        assertEquals(Boolean.TRUE, keyword.path("props").path("validation").path("required").asBoolean());
        UiDocumentValidationSummary summary =
                UiDocumentValidator.validate(document, UiDocumentValidateOptions.defaults());
        assertTrue(summary.ok(), () -> "默认适配器编译产物也应通过 UI Document v2 校验，实际=" + summary.errors());
    }

    @Test
    void unknownActionInDataSourceIsRejectedByStrictAdapter() {
        String raw = "{\"nodes\":["
                + "{\"id\":\"n_search\",\"type\":\"button\",\"parentId\":null,\"name\":\"查询\",\"left\":40,\"top\":32,"
                + "\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"查询\"}}"
                + "],\"dataSources\":[{\"id\":\"ds_orders\",\"name\":\"订单列表\",\"type\":\"action\","
                + "\"actionCode\":\"evil.execute\"}]}";
        GenerationOutputParser.ParsedPage page = parsedPage(raw);

        GenerationValidationOutcome outcome = strict.compileAndValidate(page.nodes(), page.payload());

        assertFalse(outcome.ok());
        assertTrue(issueCodes(outcome).contains("ACTION_NOT_ALLOWED"),
                () -> "未知 Action 必须被结构化拒绝，实际 issues=" + outcome.issues());
        assertNull(outcome.compiledDocument());
    }

    @Test
    void externalUrlInDataSourceIsRejectedByStrictAdapter() {
        String raw = "{\"nodes\":["
                + "{\"id\":\"n_text\",\"type\":\"text\",\"parentId\":null,\"name\":\"标题\",\"left\":40,\"top\":32,"
                + "\"width\":320,\"height\":40,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"订单\"}}"
                + "],\"dataSources\":[{\"id\":\"ds_ext\",\"name\":\"外链\",\"type\":\"static\",\"staticData\":[],"
                + "\"url\":\"https://evil.example.com/orders\"}]}";
        GenerationOutputParser.ParsedPage page = parsedPage(raw);

        GenerationValidationOutcome outcome = strict.compileAndValidate(page.nodes(), page.payload());

        assertFalse(outcome.ok());
        assertTrue(issueCodes(outcome).contains("DATA_SOURCE_URL_FORBIDDEN"),
                () -> "外链 URL 必须被结构化拒绝，实际 issues=" + outcome.issues());
        assertNull(outcome.compiledDocument());
    }

    @Test
    void scriptInjectionInProtocolFieldsIsRejectedAndNeverSilentlyStripped() {
        // 1) 解析阶段：模型原始输出中的脚本注入直接 UNSAFE_CONTENT
        String injected = "{\"nodes\":["
                + "{\"id\":\"n_text\",\"type\":\"text\",\"parentId\":null,\"name\":\"标题\",\"left\":40,\"top\":32,"
                + "\"width\":320,\"height\":40,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"订单\"}}"
                + "],\"dataSources\":[{\"id\":\"ds_xss\",\"name\":\"XSS\",\"type\":\"mock\","
                + "\"mock\":[{\"html\":\"<script>alert(1)</script>\"}]}]}";
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(injected);
        assertFalse(parsed.ok());
        assertEquals("UNSAFE_CONTENT", parsed.issues().get(0).code());

        // 2) 绕过解析器直接送入严格适配器：AI-11 原始安全扫描仍拒绝（SCRIPT_INJECTION）
        try {
            GenerationProtocolPayload payload = new GenerationProtocolPayload(
                    MAPPER.readTree("[{\"id\":\"ds_xss\",\"name\":\"XSS\",\"type\":\"mock\","
                            + "\"mock\":[{\"html\":\"<script>alert(1)</script>\"}]}]"),
                    null, null, null);
            GenerationOutputParser.ParsedPage page = parsedPage("{\"nodes\":["
                    + "{\"id\":\"n_text\",\"type\":\"text\",\"parentId\":null,\"name\":\"标题\",\"left\":40,\"top\":32,"
                    + "\"width\":320,\"height\":40,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"订单\"}}]}");
            GenerationValidationOutcome outcome = strict.compileAndValidate(page.nodes(), payload);
            assertFalse(outcome.ok(), "脚本注入必须被严格校验拒绝");
            assertTrue(issueCodes(outcome).contains("SCRIPT_INJECTION"),
                    () -> "AI-11 安全扫描应报 SCRIPT_INJECTION，实际 issues=" + outcome.issues());
            assertNull(outcome.compiledDocument());
        } catch (Exception e) {
            throw new AssertionError("构造载荷失败", e);
        }
    }

    @Test
    void illegalEventTypeAndNonWhitelistedWriteSubmitFormAreRejected() {
        String openUrl = "{\"nodes\":[{\"id\":\"n_btn\",\"type\":\"button\",\"parentId\":null,\"name\":\"打开\","
                + "\"left\":40,\"top\":32,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},\"props\":{\"text\":\"打开\"},"
                + "\"events\":[{\"id\":\"ev1\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"openUrl\",\"url\":\"https://evil.example.com\"}]}]}]}";
        GenerationOutputParser.ParsedPage openUrlPage = parsedPage(openUrl);
        GenerationValidationOutcome openUrlOutcome =
                strict.compileAndValidate(openUrlPage.nodes(), openUrlPage.payload());
        assertFalse(openUrlOutcome.ok());
        assertTrue(issueCodes(openUrlOutcome).contains("EVENT_ACTION_FORBIDDEN"),
                () -> "非法事件动作类型应被拒绝，实际 issues=" + openUrlOutcome.issues());
        assertTrue(issueCodes(openUrlOutcome).contains("EVENT_URL_FORBIDDEN"),
                () -> "事件外链 url 应被拒绝，实际 issues=" + openUrlOutcome.issues());

        String submitWithReadOnly = "{\"nodes\":[{\"id\":\"n_btn\",\"type\":\"button\",\"parentId\":null,"
                + "\"name\":\"保存\",\"left\":40,\"top\":32,\"width\":120,\"height\":32,\"rotate\":0,\"style\":{},"
                + "\"props\":{\"text\":\"保存\"},\"events\":[{\"id\":\"ev2\",\"trigger\":\"click\",\"actions\":["
                + "{\"type\":\"submitForm\",\"params\":{\"action\":\"studio.page.list\"}}]}]}]}";
        GenerationOutputParser.ParsedPage submitPage = parsedPage(submitWithReadOnly);
        GenerationValidationOutcome submitOutcome =
                strict.compileAndValidate(submitPage.nodes(), submitPage.payload());
        assertFalse(submitOutcome.ok());
        assertTrue(issueCodes(submitOutcome).contains("ACTION_NOT_ALLOWED"),
                () -> "submitForm 绑定只读 Action 应被拒绝，实际 issues=" + submitOutcome.issues());
    }
}
