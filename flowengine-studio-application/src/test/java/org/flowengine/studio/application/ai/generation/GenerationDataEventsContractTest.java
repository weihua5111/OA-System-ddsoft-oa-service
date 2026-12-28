package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.dataproxy.StudioDataSourceProxyApplicationService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据/事件生成协议契约一致性验收。
 * <ul>
 *   <li>spec/studio/generation-protocol/data-events-v1.json 与 {@link GenerationProtocolActions} 逐序一致；</li>
 *   <li>triggerEnum 与只读 ui-document-v2.schema.json 的 trigger 枚举一致，事件动作类型全部落入 actionType 枚举；</li>
 *   <li>白名单 Action 均在 spec/actions 注册且 QUERY/COMMAND、HITL 属性匹配；</li>
 *   <li>DataProxy 动作四件套（ontology/action/policy/input/output schema）齐全且与契约一致。</li>
 * </ul>
 */
@Tag("local")
class GenerationDataEventsContractTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CONTRACT_PATH = "spec/studio/generation-protocol/data-events-v1.json";

    private final JsonNode contract = loadJson(CONTRACT_PATH);
    private final JsonNode extensionSchema = loadJson("spec/studio/generation-protocol/data-events.schema.json");
    private final JsonNode uiSchema = loadJson("spec/studio/ui-document-v2.schema.json");

    @Test
    void contractWhitelistsMatchJavaConstantsInOrder() {
        assertEquals("studio.generation.data-events/v1", contract.path("protocol").asText());
        assertEquals(GenerationProtocolActions.CONTRACT_PATH, CONTRACT_PATH);
        assertEquals(GenerationProtocolActions.READ_ONLY_ACTIONS,
                textList(contract.path("actionWhitelist").path("readOnly")));
        assertEquals(GenerationProtocolActions.CONTROLLED_WRITE_ACTIONS,
                textList(contract.path("actionWhitelist").path("controlledWrite")));
        assertEquals(GenerationProtocolActions.EVENT_ACTION_TYPES,
                textList(contract.path("eventActionTypes")));
        assertEquals(GenerationProtocolActions.FULL_TRIGGERS,
                textList(contract.path("triggerEnum")));
        assertEquals(GenerationProtocolActions.PAGE_TRIGGERS,
                textList(contract.path("pageTriggers")));
        assertEquals(GenerationProtocolValidator.MAX_DATA_SOURCES, contract.path("dataSources").path("maxItems").asInt());
        assertEquals(GenerationProtocolValidator.MAX_VARIABLES, contract.path("variables").path("maxItems").asInt());
        assertEquals(GenerationProtocolValidator.MAX_EVENTS, contract.path("events").path("maxItems").asInt());
        assertEquals(20, GenerationProtocolValidator.MAX_ACTIONS_PER_EVENT);
        assertEquals(List.of("static", "mock", "action"), textList(contract.path("dataSources").path("types")));
        assertEquals(List.of("required", "rules", "pattern", "min", "max", "message"),
                textList(contract.path("fieldValidation").path("allowedKeys")));
        assertEquals(List.of("email", "phone", "number", "url", "regex", "length"),
                textList(contract.path("fieldValidation").path("rules")));
        assertEquals(List.of("hide", "placeholder", "remove"),
                textList(contract.path("condition").path("fallbackEnum")));
        assertEquals(List.of(1, 1000), intList(contract.path("repeat").path("limitRange")));
    }

    @Test
    void contractEnumsAlignWithUiDocumentV2Schema() {
        // trigger 枚举与只读 UI Document v2 Schema 逐序一致
        assertEquals(textList(uiSchema.path("$defs").path("trigger").path("enum")),
                GenerationProtocolActions.FULL_TRIGGERS);
        // 生成事件动作类型必须是 UI Document v2 actionType 的子集（不生成 openUrl 等外链/任意事件类型）
        List<String> schemaActionTypes = textList(uiSchema.path("$defs").path("actionType").path("enum"));
        for (String actionType : GenerationProtocolActions.EVENT_ACTION_TYPES) {
            assertTrue(schemaActionTypes.contains(actionType),
                    () -> "生成事件动作类型必须属于 UI Document v2 actionType: " + actionType);
        }
        assertFalse(GenerationProtocolActions.EVENT_ACTION_TYPES.contains("openUrl"),
                "外链动作 openUrl 不得进入生成白名单");
        // 扩展 JSON Schema 的枚举与 Java/契约保持一致
        JsonNode defs = extensionSchema.path("$defs");
        assertEquals(GenerationProtocolActions.EVENT_ACTION_TYPES,
                textList(defs.path("generatedEventAction").path("properties").path("type").path("enum")));
        assertEquals(List.of("static", "mock", "action"),
                textList(defs.path("generatedDataSource").path("properties").path("type").path("enum")));
        assertEquals(List.of("text", "number", "boolean", "color"),
                textList(defs.path("generatedVariable").path("properties").path("type").path("enum")));
        assertEquals(List.of("global", "page", "local"),
                textList(defs.path("generatedVariable").path("properties").path("scope").path("enum")));
        assertEquals(List.of("hide", "placeholder", "remove"),
                textList(defs.path("generatedCondition").path("properties").path("fallback").path("enum")));
        // 编译映射：mock 编译为 static+mock；action 编译为 http GET params.action（无 url/headers）
        JsonNode mapping = contract.path("compileMapping");
        assertEquals("static", mapping.path("dataSourceStatic").path("type").asText());
        assertEquals("staticData", mapping.path("dataSourceStatic").path("field").asText());
        assertEquals("static", mapping.path("dataSourceMock").path("type").asText());
        assertEquals("mock", mapping.path("dataSourceMock").path("field").asText());
        assertEquals("http", mapping.path("dataSourceAction").path("type").asText());
        assertEquals("GET", mapping.path("dataSourceAction").path("method").asText());
        assertTrue(contract.path("security").path("forbidExternalUrl").asBoolean());
        assertTrue(contract.path("security").path("forbidScriptInjection").asBoolean());
        assertTrue(contract.path("security").path("controlledWriteDefaultHitl").asBoolean());
    }

    @Test
    void whitelistedActionsAreRegisteredInSpecActions() throws Exception {
        for (String code : GenerationProtocolActions.READ_ONLY_ACTIONS) {
            JsonNode action = loadJson("spec/actions/" + code + ".json");
            assertEquals("QUERY", action.path("capability_type").asText(), code + " 应为 QUERY 只读动作");
            assertFalse(action.path("requires_confirmation").asBoolean(true), code + " 只读动作不应要求确认");
            assertEquals("L0", action.path("risk").asText(), code + " 只读动作风险应为 L0");
            assertTrue(hasText(action, "object_type"), code + " 必须声明 object_type");
            assertSchemaFileExists(action, code);
            }
        for (String code : GenerationProtocolActions.CONTROLLED_WRITE_ACTIONS) {
            JsonNode action = loadJson("spec/actions/" + code + ".json");
            assertEquals("COMMAND", action.path("capability_type").asText(), code + " 应为 COMMAND 写动作");
            assertTrue(action.path("requires_confirmation").asBoolean(), code + " 受治理写动作必须 requires_confirmation=true");
            assertEquals("L2", action.path("risk").asText(), code + " 受治理写动作风险应为 L2");
            assertTrue(hasText(action, "object_type"), code + " 必须声明 object_type");
            assertSchemaFileExists(action, code);
        }
        assertTrue(GenerationProtocolActions.isReadOnlyAction("studio.page.list"));
        assertTrue(GenerationProtocolActions.isProxyAllowedAction("studio.page.patch"));
        assertFalse(GenerationProtocolActions.isReadOnlyAction("studio.page.patch"));
        assertFalse(GenerationProtocolActions.isProxyAllowedAction("evil.action"));
        assertFalse(GenerationProtocolActions.isControlledWriteAction("studio.page.list"));
        assertTrue(GenerationProtocolActions.isPageTrigger("pageLoad"));
        assertFalse(GenerationProtocolActions.isNodeTrigger("pageLoad"));
        assertTrue(GenerationProtocolActions.isNodeTrigger("click"));
    }

    @Test
    void dataProxyActionContractIsComplete() {
        String proxyAction = "studio.data.source.resolve";
        assertEquals(proxyAction, StudioDataSourceProxyApplicationService.PROXY_ACTION);
        assertEquals(proxyAction, contract.path("dataProxy").path("action").asText());
        assertEquals("POST /studio/data-source/proxy", contract.path("dataProxy").path("endpoint").asText());
        assertTrue(contract.path("dataProxy").path("rejectUrlDirectFetch").asBoolean());
        assertEquals(textList(contract.path("dataSources").path("types")),
                textList(contract.path("dataProxy").path("allowedTypes")));

        JsonNode action = loadJson("spec/actions/" + proxyAction + ".json");
        assertEquals(proxyAction, action.path("action").asText());
        assertEquals("StudioDataSource", action.path("object_type").asText());
        assertEquals("QUERY", action.path("capability_type").asText());
        assertEquals("L0", action.path("risk").asText());
        assertFalse(action.path("requires_confirmation").asBoolean(true));
        assertTrue(textList(action.path("permissions")).contains("studio:template:list"));
        assertSchemaFileExists(action, proxyAction);

        JsonNode ontology = loadJson("spec/ontology/" + action.path("object_type").asText() + ".json");
        assertEquals("StudioDataSource", ontology.path("object_type").asText());
        assertTrue(textList(ontology.path("actions")).contains(proxyAction));
        assertFalse(ontology.path("states").isEmpty());
        assertTrue(ontology.path("properties").isArray() && !ontology.path("properties").isEmpty());

        JsonNode policy = loadJson("spec/policies/" + proxyAction + ".json");
        assertEquals(proxyAction, policy.path("policy").asText());
        assertEquals("allow", policy.path("effect").asText());
        assertEquals("StudioDataSource", textList(policy.path("resources")).get(0));
        assertTrue(policy.path("audit").asBoolean());
    }

    private static void assertSchemaFileExists(JsonNode action, String code) {
        for (String field : List.of("input_schema", "output_schema")) {
            String path = action.path(field).asText("");
            assertFalse(path.isBlank(), code + " 缺少 " + field);
            JsonNode schema = loadJson(path);
            assertEquals("object", schema.path("type").asText(), path + " 顶层必须为 object");
        }
    }

    private static boolean hasText(JsonNode node, String field) {
        return node.path(field).isTextual() && !node.path(field).asText().isBlank();
    }

    private static List<String> textList(JsonNode array) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode node : array) {
                out.add(node.asText());
            }
        }
        return out;
    }

    private static List<Integer> intList(JsonNode array) {
        List<Integer> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode node : array) {
                out.add(node.asInt());
            }
        }
        return out;
    }

    private static JsonNode loadJson(String relative) {
        Path start = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        Path cursor = start;
        while (cursor != null) {
            Path candidate = cursor.resolve(relative).normalize();
            if (Files.isRegularFile(candidate)) {
                try {
                    return JSON.readTree(Files.readAllBytes(candidate));
                } catch (Exception e) {
                    throw new IllegalStateException("读取契约失败: " + candidate, e);
                }
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未找到契约文件 " + relative + "（起始目录 " + start + "）");
    }
}
