package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * SSE v2 协议契约与实现一致性验收：
 * 1) spec/studio/generation-protocol/v2.json 的事件清单与 {@link GenerationEventType} 逐字逐序一致；
 * 2) enums.status / enums.intent / enums.errorCode 与 Java 枚举/常量一致；
 * 3) happy path / repair 成功 / 修复耗尽失败 / 取消 / 超时 实际发出的每个事件载荷符合契约 payload schema。
 * 20261227-chenweihua
 */
@Tag("local")
class GenerationProtocolContractTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CONTRACT_RELATIVE = "spec/studio/generation-protocol/v2.json";

    private final JsonNode contract = loadContract();

    @Test
    void contractEventListMatchesJavaEnumExactlyInOrder() throws Exception {
        JsonNode events = contract.path("events");
        List<String> contractEvents = new ArrayList<>();
        events.fieldNames().forEachRemaining(contractEvents::add);

        assertEquals(GenerationEventType.wireNames(), contractEvents);
        List<String> enumList = new ArrayList<>();
        contract.path("enums").path("event").forEach(node -> enumList.add(node.asText()));
        assertEquals(GenerationEventType.wireNames(), enumList);
        for (String name : GenerationEventType.wireNames()) {
            JsonNode payload = events.path(name).path("payload");
            assertTrue(payload.isObject(), "契约缺少事件 payload schema: " + name);
            assertEquals("object", payload.path("type").asText(), "payload 必须是 object: " + name);
            assertTrue(payload.has("additionalProperties") && !payload.path("additionalProperties").asBoolean(),
                    "payload schema 必须声明 additionalProperties=false: " + name);
            List<String> properties = new ArrayList<>();
            payload.path("properties").fieldNames().forEachRemaining(properties::add);
            List<String> required = new ArrayList<>();
            payload.path("required").forEach(node -> required.add(node.asText()));
            assertEquals(properties, required, "required 必须与 properties 键集合一致: " + name);
        }
        assertEquals("/studio/ai/generation/run", contract.path("endpoint").path("path").asText());
        assertTrue(contract.path("v1Compatibility").path("legacyEndpoint").asText().contains("/studio/ai/generate"));
        assertTrue(contract.path("cancellation").path("triggers").isArray());
        assertTrue(contract.path("timeout").path("persistence").asText().contains("MODEL_TIMEOUT"));
    }

    @Test
    void contractEnumsMatchJavaEnumsAndErrorCodes() {
        assertEquals(Arrays.stream(GenerationStatus.values()).map(Enum::name).toList(),
                textList(contract.path("enums").path("status")));
        assertEquals(Arrays.stream(GenerationIntent.values()).map(Enum::name).toList(),
                textList(contract.path("enums").path("intent")));
        assertEquals(StudioAiGenerationApplicationService.ERROR_CODES,
                textList(contract.path("enums").path("errorCode")));
        assertEquals(StudioAiGenerationApplicationService.MAX_REPAIR_ROUNDS,
                contract.path("repairPolicy").path("maxRounds").asInt());
        List<String> legacyEvents = textList(contract.path("v1Compatibility").path("legacyEvents"));
        assertEquals(List.of("stage", "delta", "result", "draft", "error"), legacyEvents);
    }

    @Test
    void emittedHappyPathEventsConformToContractSchemas() {
        GenerationTestSupport.Fixture fixture = new GenerationTestSupport.Fixture();
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals("SUCCEEDED", result.status().name());
        assertEquals(List.of("run_started", "plan", "delta", "delta", "section", "validation", "diff", "draft", "done"),
                events.stream().map(GenerationEvent::name).toList());
        for (GenerationEvent event : events) {
            assertEventConforms(event);
        }
        // 事件顺序符合契约 eventOrder.success（delta 可出现 0..n 次，assertOrder 会过滤 delta）
        assertOrder(List.of("run_started", "plan", "section", "validation", "diff", "draft", "done"),
                events.stream().map(GenerationEvent::name).toList());
    }

    @Test
    void emittedNewTargetDraftEventsConformToContractSchemas() {
        // 20261227-chenweihua STUDIO-AI-09 集成：NEW_PAGE / NEW_PROJECT 的 draft 事件 targetType 必须落在 v2 契约枚举内
        GenerationTestSupport.Fixture newPageFixture = new GenerationTestSupport.Fixture();
        newPageFixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> newPageEvents = new ArrayList<>();
        newPageFixture.service.run(new GenerationRunCommand(GenerationTestSupport.TENANT,
                        GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE,
                        GenerationTestSupport.PROJECT_ID, null, "session-1", null, null,
                        "新建一个订单列表页", "{}", "{}", 1024, null, null, 5000L),
                new GenerationCancelToken(), newPageEvents::add);
        assertDraftEventConforms(newPageEvents, "NEW_PAGE");

        GenerationTestSupport.Fixture newProjectFixture = new GenerationTestSupport.Fixture();
        newProjectFixture.modelPort.then("""
                {"pages":[
                  {"key":"list","name":"订单列表","role":"list","nodes":[
                    {"id":"n_title","type":"text","parentId":null,"name":"标题","left":40,"top":32,"width":320,"height":40,
                     "rotate":0,"style":{"color":"#111827","fontSize":16},"props":{"text":"订单列表"}}
                  ]},
                  {"key":"detail","name":"订单详情","role":"detail","nodes":[
                    {"id":"n_detail","type":"text","parentId":null,"name":"详情","left":40,"top":32,"width":320,"height":40,
                     "rotate":0,"style":{},"props":{"text":"订单详情"}}
                  ]}
                ],
                "events":[{"from":"list","nodeId":"n_title","trigger":"click","to":"detail"}]}""");
        List<GenerationEvent> newProjectEvents = new ArrayList<>();
        newProjectFixture.service.run(new GenerationRunCommand(GenerationTestSupport.TENANT,
                        GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PROJECT, null, null,
                        "session-1", null, null, "做一个订单管理模块", "{}", "{}", 2048, null, null, 5000L,
                        "NEW_PROJECT", "订单管理", "design", null, null),
                new GenerationCancelToken(), newProjectEvents::add);
        assertDraftEventConforms(newProjectEvents, "NEW_PROJECT");
    }

    private void assertDraftEventConforms(List<GenerationEvent> events, String expectedTargetType) {
        GenerationEvent draftEvent = events.stream().filter(e -> "draft".equals(e.name())).findFirst()
                .orElseThrow(() -> new AssertionError("未发出 draft 事件: "
                        + events.stream().map(GenerationEvent::name).toList()));
        assertEquals(expectedTargetType, draftEvent.data().get("targetType"));
        for (GenerationEvent event : events) {
            assertEventConforms(event);
        }
    }

    @Test
    void emittedRepairAndFailureEventsConformToContractSchemas() {
        GenerationTestSupport.Fixture repairFixture = new GenerationTestSupport.Fixture();
        repairFixture.modelPort.then("not-json").then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> repairEvents = new ArrayList<>();
        repairFixture.service.run(GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), repairEvents::add);
        assertTrue(repairEvents.stream().anyMatch(e -> e.type() == GenerationEventType.REPAIR));
        for (GenerationEvent event : repairEvents) {
            assertEventConforms(event);
        }
        assertOrder(List.of("run_started", "plan", "validation", "repair", "section",
                "validation", "diff", "draft", "done"),
                repairEvents.stream().map(GenerationEvent::name).toList());

        GenerationTestSupport.Fixture failureFixture = new GenerationTestSupport.Fixture();
        failureFixture.modelPort.then("not-json");
        List<GenerationEvent> failureEvents = new ArrayList<>();
        failureFixture.service.run(GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), failureEvents::add);
        for (GenerationEvent event : failureEvents) {
            assertEventConforms(event);
        }
        assertEquals("error", failureEvents.get(failureEvents.size() - 2).name());
        assertEquals("done", failureEvents.get(failureEvents.size() - 1).name());
        assertEquals("FAILED", failureEvents.get(failureEvents.size() - 1).data().get("status"));
    }

    @Test
    void emittedCancelAndTimeoutEventsConformToContractSchemas() {
        GenerationTestSupport.Fixture cancelFixture = new GenerationTestSupport.Fixture();
        cancelFixture.modelPort.thenAnswer(request -> {
            request.cancelToken().cancel();
            return new GenerationTestSupport.ScriptedModelPort.GenerateResult(
                    GenerationTestSupport.VALID_CONTENT, "mock:model-a", 1, 1, 1L, "stop", null);
        });
        List<GenerationEvent> cancelEvents = new ArrayList<>();
        cancelFixture.service.run(GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), cancelEvents::add);
        for (GenerationEvent event : cancelEvents) {
            assertEventConforms(event);
        }
        assertEquals("CANCELLED", cancelEvents.get(cancelEvents.size() - 1).data().get("status"));
        assertEquals("CANCELLED", cancelEvents.get(cancelEvents.size() - 2).data().get("code"));

        GenerationTestSupport.Fixture timeoutFixture = new GenerationTestSupport.Fixture();
        timeoutFixture.modelPort.thenAnswer(request -> {
            try {
                Thread.sleep(60L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return new GenerationTestSupport.ScriptedModelPort.GenerateResult(
                    GenerationTestSupport.VALID_CONTENT, "mock:model-a", 1, 1, 60L, "stop", null);
        });
        List<GenerationEvent> timeoutEvents = new ArrayList<>();
        timeoutFixture.service.run(new GenerationRunCommand(GenerationTestSupport.TENANT,
                        GenerationTestSupport.USER_ID, false, GenerationIntent.EDIT_PAGE,
                        GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID, null, null, null,
                        "做一个订单列表页面", "{}", "{}", 1024, null, null, 20L),
                new GenerationCancelToken(), timeoutEvents::add);
        for (GenerationEvent event : timeoutEvents) {
            assertEventConforms(event);
        }
        assertEquals("MODEL_TIMEOUT", timeoutEvents.get(timeoutEvents.size() - 2).data().get("code"));
    }

    private void assertEventConforms(GenerationEvent event) {
        JsonNode eventNode = contract.path("events").path(event.name());
        assertFalse(eventNode.isMissingNode(), "契约缺少事件定义: " + event.name());
        validate(event.data(), eventNode.path("payload"), event.name());
    }

    /** 递归校验（仅覆盖契约使用的 JSON Schema 子集：type/required/properties/additionalProperties/items/enum）。 */
    private static void validate(Object value, JsonNode schema, String path) {
        JsonNode typeNode = schema.path("type");
        if (!typeNode.isMissingNode()) {
            boolean matched = false;
            List<String> types = new ArrayList<>();
            if (typeNode.isArray()) {
                typeNode.forEach(node -> types.add(node.asText()));
            } else {
                types.add(typeNode.asText());
            }
            for (String type : types) {
                if (matchesType(value, type)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                fail(path + " 类型不匹配：期望 " + types + "，实际 " + (value == null ? "null" : value.getClass().getSimpleName()));
            }
        }
        if (value == null) {
            return;
        }
        if (schema.has("enum")) {
            List<String> allowed = new ArrayList<>();
            schema.path("enum").forEach(node -> allowed.add(node.asText()));
            assertTrue(allowed.contains(String.valueOf(value)), path + " 不在枚举 " + allowed + " 中: " + value);
        }
        if (value instanceof Map<?, ?> map) {
            JsonNode properties = schema.path("properties");
            if (schema.has("additionalProperties") && !schema.path("additionalProperties").asBoolean()) {
                for (Object key : map.keySet()) {
                    assertTrue(properties.has(String.valueOf(key)), path + " 含契约外字段: " + key);
                }
            }
            if (schema.has("required")) {
                schema.path("required").forEach(req ->
                        assertTrue(map.containsKey(req.asText()), path + " 缺少必填字段: " + req.asText()));
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                JsonNode childSchema = properties.path(String.valueOf(entry.getKey()));
                if (!childSchema.isMissingNode()) {
                    validate(entry.getValue(), childSchema, path + "." + entry.getKey());
                }
            }
            return;
        }
        if (value instanceof List<?> list) {
            JsonNode items = schema.path("items");
            if (!items.isMissingNode()) {
                for (int i = 0; i < list.size(); i++) {
                    validate(list.get(i), items, path + "[" + i + "]");
                }
            }
        }
    }

    private static boolean matchesType(Object value, String type) {
        return switch (type) {
            case "null" -> value == null;
            case "object" -> value instanceof Map<?, ?>;
            case "array" -> value instanceof List<?>;
            case "string" -> value instanceof String;
            case "boolean" -> value instanceof Boolean;
            case "integer" -> value instanceof Integer || value instanceof Long || value instanceof Short
                    || value instanceof java.math.BigInteger;
            case "number" -> value instanceof Number;
            default -> true;
        };
    }

    private static void assertOrder(List<String> expectedWithoutExtraDelta, List<String> actual) {
        List<String> filtered = actual.stream().filter(name -> !"delta".equals(name)).toList();
        assertEquals(expectedWithoutExtraDelta, filtered);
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

    private static JsonNode loadContract() {
        Path start = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        Path cursor = start;
        while (cursor != null) {
            Path candidate = cursor.resolve(CONTRACT_RELATIVE).normalize();
            if (Files.isRegularFile(candidate)) {
                try {
                    return JSON.readTree(Files.readAllBytes(candidate));
                } catch (Exception e) {
                    throw new IllegalStateException("读取契约失败: " + candidate, e);
                }
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未找到 SSE v2 协议契约 " + CONTRACT_RELATIVE + "（起始目录 " + start + "）");
    }
}
