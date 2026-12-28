package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.application.ai.StudioAiStreamEvent;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * SSE v2 序列化与 v1 兼容投影验收。
 * 20261227-chenweihua
 */
@Tag("local")
class GenerationSseSerializerTest {

    @Test
    void serializesEventAsSseFrameWithSingleLineJsonData() {
        GenerationEvent event = GenerationEvent.of(GenerationEventType.RUN_STARTED,
                "runId", "r-1", "sessionId", null, "intent", "EDIT_PAGE");

        String frame = GenerationSseSerializer.serialize(event);

        assertEquals("event: run_started\ndata: {\"runId\":\"r-1\",\"sessionId\":null,\"intent\":\"EDIT_PAGE\"}\n\n",
                frame);
        assertFalse(frame.contains("\n\n\n"));
        assertEquals("{\"runId\":\"r-1\",\"sessionId\":null,\"intent\":\"EDIT_PAGE\"}",
                GenerationSseSerializer.dataJson(event));
    }

    @Test
    void messageNamesMatchContractWireNames() {
        assertEquals("run_started", GenerationEventType.RUN_STARTED.wireName());
        assertEquals("visual_diff", GenerationEventType.VISUAL_DIFF.wireName());
        assertEquals(GenerationEventType.DONE, GenerationEventType.fromWire("done").orElseThrow());
        assertTrue(GenerationEventType.fromWire("unknown").isEmpty());
        assertEquals(12, GenerationEventType.values().length);
    }

    @Test
    void v1CompatProjectsV2EventsIntoLegacyStreamVocabulary() {
        GenerationV1CompatProjector projector = new GenerationV1CompatProjector();
        List<StudioAiStreamEvent> v1 = new ArrayList<>();
        List<GenerationEvent> v2 = List.of(
                GenerationEvent.of(GenerationEventType.RUN_STARTED, "runId", "r-1", "sessionId", null, "intent", "EDIT_PAGE"),
                GenerationEvent.of(GenerationEventType.PLAN, "archetype", "page"),
                GenerationEvent.of(GenerationEventType.DELTA, "sectionIndex", 0, "text", "正在生成页面结构"),
                GenerationEvent.of(GenerationEventType.VALIDATION, "ok", true, "errors", List.of()),
                GenerationEvent.of(GenerationEventType.SECTION, "sectionIndex", 0, "nodes", List.of()),
                GenerationEvent.of(GenerationEventType.DIFF, "added", List.of("a"), "updated", List.of(),
                        "removed", List.of(), "summary", Map.of()),
                GenerationEvent.of(GenerationEventType.DRAFT, "draftId", 555L, "targetType", "PAGE_PATCH",
                        "baseRevision", 3, "preview", Map.of("added", 2)),
                GenerationEvent.of(GenerationEventType.DONE, "runId", "r-1", "status", "SUCCEEDED",
                        "usage", Map.of("promptTokens", 1, "completionTokens", 2, "latencyMs", 3)));
        for (GenerationEvent event : v2) {
            v1.addAll(projector.onEvent(event));
        }
        AiGenerationResult result = new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE,
                List.of(new AiGeneratedNode("n1", "text", null, "标题", 0, 0, 100, 30, 0, Map.of(), Map.of("text", "标题"))),
                List.of());
        GenerationRunResult runResult = new GenerationRunResult("r-1", GenerationStatus.SUCCEEDED, null, 555L,
                11L, 7L, "{\"added\":2}", result, null, null);
        v1.addAll(projector.complete(runResult));

        assertEquals(List.of("stage", "stage", "delta", "stage", "stage", "result", "draft"),
                v1.stream().map(StudioAiStreamEvent::type).toList());
        assertEquals("preparing", v1.get(0).stage());
        assertEquals("planning", v1.get(1).stage());
        assertEquals("正在生成页面结构", v1.get(2).delta());
        assertEquals("validating", v1.get(3).stage());
        assertEquals("previewing", v1.get(4).stage());
        assertEquals("result", v1.get(5).type());
        assertEquals(AiTaskType.UI_GENERATION, v1.get(5).result().taskType());
        StudioAiStreamEvent draft = v1.get(6);
        assertEquals("draft", draft.type());
        assertEquals("555", draft.draftId());
        assertTrue(draft.preview().contains("\"added\":2"));
        // v1 顺序语义：draft 事件在 result 之后，且为最后一条
        assertTrue(v1.get(v1.size() - 1).type().equals("draft"));
    }

    @Test
    void v1CompatMapsFailureAndRepairEvents() {
        GenerationV1CompatProjector projector = new GenerationV1CompatProjector();
        List<StudioAiStreamEvent> v1 = new ArrayList<>();
        v1.addAll(projector.onEvent(GenerationEvent.of(GenerationEventType.RUN_STARTED,
                "runId", "r-2", "sessionId", null, "intent", "EDIT_PAGE")));
        v1.addAll(projector.onEvent(GenerationEvent.of(GenerationEventType.REPAIR,
                "round", 1, "errors", List.of())));
        v1.addAll(projector.onEvent(GenerationEvent.of(GenerationEventType.ERROR,
                "code", "MODEL_TIMEOUT", "message", "生成超时", "retryable", true)));
        GenerationRunResult failed = new GenerationRunResult("r-2", GenerationStatus.FAILED, "MODEL_TIMEOUT",
                null, 11L, 7L, null, null, null, null);
        List<StudioAiStreamEvent> tail = projector.complete(failed);

        assertEquals(List.of("stage", "stage", "error"), v1.stream().map(StudioAiStreamEvent::type).toList());
        assertEquals("repairing", v1.get(1).stage());
        assertTrue(v1.get(1).message().contains("第 1 轮"));
        assertEquals("生成超时", v1.get(2).message());
        assertTrue(tail.isEmpty(), "已投影 error 时不重复补发");
        assertTrue(v1.stream().noneMatch(e -> "draft".equals(e.type()) || "result".equals(e.type())));

        GenerationV1CompatProjector failedWithoutErrorEvent = new GenerationV1CompatProjector();
        List<StudioAiStreamEvent> fallback = failedWithoutErrorEvent.complete(failed);
        assertEquals(1, fallback.size());
        assertEquals("error", fallback.get(0).type());
        assertTrue(fallback.get(0).message().contains("MODEL_TIMEOUT"));
    }
}
