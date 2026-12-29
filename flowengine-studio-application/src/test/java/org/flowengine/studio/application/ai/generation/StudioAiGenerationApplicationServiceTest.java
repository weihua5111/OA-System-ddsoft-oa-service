package org.flowengine.studio.application.ai.generation;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-08 编排器验收（全部使用 fake/内存模型端口，禁止真实 LLM 调用）：
 * ① happy path 全阶段；② 校验失败 → repair ≤2 轮；③ 取消/超时/上游异常/页面缺失/草稿失败不落草稿；
 * ④ 并发保护由 API 层 StudioAiGenerationControllerTest 复用 StudioAiConcurrencyGuard 覆盖；
 * ⑤ run 记录持久化字段与查询。
 * 20261227-chenweihua
 */
@Tag("local")
class StudioAiGenerationApplicationServiceTest {

    private GenerationTestSupport.Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new GenerationTestSupport.Fixture();
    }

    @Test
    void happyPathRunsAllStagesInOrderAndPersistsRunAndDraft() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        long timeoutMs = 5000L;

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, timeoutMs),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertNull(result.errorCode());
        assertEquals(List.of("run_started", "plan", "delta", "delta", "section", "validation", "diff", "draft", "done"),
                names(events));

        Map<String, Object> started = events.get(0).data();
        assertEquals(result.runId(), started.get("runId"));
        assertEquals("session-1", started.get("sessionId"));
        assertEquals("EDIT_PAGE", started.get("intent"));
        assertEquals(List.of("archetype", "sections", "components", "dataNeeds", "assumptions", "questions"),
                new ArrayList<>(events.get(1).data().keySet()));
        assertEquals("list", events.get(1).data().get("archetype"));
        assertEquals("正在生成页面结构", events.get(2).data().get("text"));
        assertEquals(0, events.get(2).data().get("sectionIndex"));
        assertEquals("模型流片段", events.get(3).data().get("text"));

        Map<String, Object> section = events.get(4).data();
        assertEquals(0, section.get("sectionIndex"));
        assertEquals(2, ((List<?>) section.get("nodes")).size());
        Map<String, Object> validation = events.get(5).data();
        assertEquals(true, validation.get("ok"));
        assertEquals(List.of(), validation.get("errors"));

        Map<String, Object> diff = events.get(6).data();
        assertEquals(List.of("n_text", "n_btn"), diff.get("added"));
        assertEquals(List.of(), diff.get("updated"));
        assertEquals(List.of("n_old"), diff.get("removed"));
        @SuppressWarnings("unchecked")
        Map<String, Object> diffSummary = (Map<String, Object>) diff.get("summary");
        assertEquals(2, diffSummary.get("added"));
        assertEquals(1, diffSummary.get("removed"));
        assertEquals(2, diffSummary.get("nodeCount"));
        assertEquals(1, diffSummary.get("existingNodeCount"));

        Map<String, Object> draftEvent = events.get(7).data();
        assertEquals(555L, draftEvent.get("draftId"));
        assertEquals("PAGE_PATCH", draftEvent.get("targetType"));
        assertEquals(3, draftEvent.get("baseRevision"));
        assertTrue(draftEvent.get("preview") instanceof Map);

        Map<String, Object> done = events.get(8).data();
        assertEquals(result.runId(), done.get("runId"));
        assertEquals("SUCCEEDED", done.get("status"));
        @SuppressWarnings("unchecked")
        Map<String, Object> usage = (Map<String, Object>) done.get("usage");
        assertEquals(30, usage.get("promptTokens"));
        assertEquals(40, usage.get("completionTokens"));
        assertTrue(((Number) usage.get("latencyMs")).longValue() >= 0);

        // 草稿创建：显式身份 + pageId + modelKey + 归一化结果
        ArgumentCaptor<org.flowengine.studio.domain.ai.AiGenerationRequest> requestCaptor =
                ArgumentCaptor.forClass(org.flowengine.studio.domain.ai.AiGenerationRequest.class);
        ArgumentCaptor<AiGenerationResult> resultCaptor = ArgumentCaptor.forClass(AiGenerationResult.class);
        verify(fixture.draftService).createDraft(eq(GenerationTestSupport.TENANT), eq(GenerationTestSupport.USER_ID),
                eq(false), eq(GenerationTestSupport.PAGE_ID), eq("mock:model-a"), requestCaptor.capture(),
                resultCaptor.capture());
        assertEquals("做一个订单列表页面", requestCaptor.getValue().prompt());
        assertEquals(2, resultCaptor.getValue().nodes().size());

        // run 记录：开始落库 + 结束更新，字段与摘要正确且不含 prompt 原文
        assertEquals(1, fixture.repository.rows.size());
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertNull(run.getErrorCode());
        assertEquals(555L, run.getDraftId());
        assertEquals(GenerationTestSupport.PAGE_ID, run.getPageId());
        assertEquals(GenerationTestSupport.PROJECT_ID, run.getProjectId());
        assertEquals("mock:model-a", run.getModelKey());
        assertEquals(30, run.getPromptTokens());
        assertEquals(40, run.getCompletionTokens());
        assertEquals(0, run.getRepairCount());
        assertTrue(run.getLatencyMs() >= 0);
        assertNotNull(run.getRequestSummaryJson());
        assertFalse(run.getRequestSummaryJson().contains("做一个订单列表页面"), "request_summary 不得落 prompt 原文");
        assertTrue(run.getRequestSummaryJson().contains("promptDigest"));
        assertTrue(run.getRequestSummaryJson().contains("\"promptLength\":9"));
        assertNotNull(run.getResultSummaryJson());
        assertTrue(run.getResultSummaryJson().contains("\"ok\":true"));
        assertTrue(run.getResultSummaryJson().contains("\"repairs\":0"));
        assertTrue(run.getResultSummaryJson().contains("\"draftId\":555"));
        assertTrue(run.getResultSummaryJson().contains("\"stages\""));
        assertTrue(run.getResultSummaryJson().contains("plan"));
        assertTrue(run.getResultSummaryJson().contains("generate"));
        assertTrue(run.getResultSummaryJson().contains("validate"));
        assertTrue(run.getResultSummaryJson().contains("diff"));
        assertTrue(run.getResultSummaryJson().contains("draft"));

        // 审计：开始 + 结束两条脱敏摘要
        assertEquals(2, fixture.auditPort.records.size());
        assertEquals("generation.started", fixture.auditPort.records.get(0).action());
        assertEquals("generation.finished", fixture.auditPort.records.get(1).action());
        assertEquals("SUCCEEDED", fixture.auditPort.records.get(1).status());
        assertEquals(555L, fixture.auditPort.records.get(1).draftId());
        for (GenerationAuditPort.AuditRecord audit : fixture.auditPort.records) {
            String rendered = String.valueOf(audit);
            assertFalse(rendered.contains("做一个订单列表页面"), "审计记录不得包含 prompt 原文: " + rendered);
            assertFalse(rendered.contains("sk-"), "审计记录不得包含密钥样式值: " + rendered);
        }
        assertEquals(0, fixture.registry.activeCount());
        assertEquals(1, fixture.pagePortCalls.size());
    }

    @Test
    void validationFailureRepairsOnceThenSucceeds() {
        fixture.modelPort.then("not-json").then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(List.of("run_started", "plan", "delta", "delta", "validation", "repair", "delta", "delta",
                "section", "validation", "diff", "draft", "done"), names(events));
        assertEquals(false, events.get(4).data().get("ok"));
        List<?> repairErrors = (List<?>) events.get(4).data().get("errors");
        assertEquals(1, repairErrors.size());
        assertEquals("INVALID_JSON", ((Map<?, ?>) repairErrors.get(0)).get("code"));
        assertEquals(1, events.get(5).data().get("round"));
        assertEquals(1, ((List<?>) events.get(5).data().get("errors")).size());
        assertEquals(true, events.get(9).data().get("ok"));
        assertEquals("SUCCEEDED", events.get(events.size() - 1).data().get("status"));

        assertEquals(2, fixture.modelPort.requests.size());
        String repairPrompt = fixture.modelPort.requests.get(1).userPrompt();
        assertTrue(repairPrompt.contains("校验错误"));
        assertTrue(repairPrompt.contains("not-json"));
        assertTrue(fixture.modelPort.requests.get(1).cancelToken() != null);
        assertTrue(fixture.modelPort.requests.get(0).systemPrompt().contains("Catalog"));

        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertEquals(1, run.getRepairCount());
        assertEquals(60, run.getPromptTokens(), "两轮模型调用 token 累计");
        assertEquals(80, run.getCompletionTokens());
        verify(fixture.draftService, times(1)).createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(),
                any(), any());
    }

    @Test
    void repairExhaustedFailsWithoutDraft() {
        fixture.modelPort.then("not-json");
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("VALIDATION_FAILED", result.errorCode());
        assertEquals(List.of("run_started", "plan", "delta", "delta", "validation", "repair", "delta", "delta",
                "validation", "repair", "delta", "delta", "validation", "error", "done"), names(events));
        Map<String, Object> error = events.get(events.size() - 2).data();
        assertEquals("VALIDATION_FAILED", error.get("code"));
        assertEquals(false, error.get("retryable"));
        assertEquals("FAILED", events.get(events.size() - 1).data().get("status"));

        assertEquals(3, fixture.modelPort.requests.size(), "初始 1 次 + 修复 2 轮");
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.FAILED.name(), run.getStatus());
        assertEquals("VALIDATION_FAILED", run.getErrorCode());
        assertEquals(StudioAiGenerationApplicationService.MAX_REPAIR_ROUNDS, run.getRepairCount());
        assertNull(run.getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrue(events.stream().noneMatch(e -> "draft".equals(e.name())));
    }

    @Test
    void unsafeOutputAfterRepairsFailsWithUnsafeOutputCode() {
        fixture.modelPort.then(GenerationTestSupport.UNSAFE_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("UNSAFE_OUTPUT", result.errorCode());
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals("UNSAFE_OUTPUT", run.getErrorCode());
        assertEquals(2, run.getRepairCount());
        assertNull(run.getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        List<?> lastErrors = (List<?>) events.get(12).data().get("errors");
        assertEquals("UNSAFE_CONTENT", ((Map<?, ?>) lastErrors.get(0)).get("code"));
    }

    @Test
    void cancelledDuringModelCallMarksRunCancelledWithoutDraft() {
        fixture.modelPort.thenAnswer(request -> {
            request.cancelToken().cancel();
            return new GenerationTestSupport.ScriptedModelPort.GenerateResult(
                    GenerationTestSupport.VALID_CONTENT, "mock:model-a", 10, 12, 5L, "stop", null);
        });
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.CANCELLED, result.status());
        assertEquals("CANCELLED", result.errorCode());
        assertEquals(List.of("run_started", "plan", "delta", "error", "done"), names(events));
        Map<String, Object> error = events.get(3).data();
        assertEquals("CANCELLED", error.get("code"));
        assertEquals(false, error.get("retryable"));
        assertEquals("CANCELLED", events.get(4).data().get("status"));

        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.CANCELLED.name(), run.getStatus());
        assertEquals("CANCELLED", run.getErrorCode());
        assertNull(run.getDraftId());
        assertNull(run.getResultSummaryJson().contains("\"draftId\"") ? "has-draft" : null);
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void timeoutMarksFailedModelTimeoutWithoutDraft() {
        fixture.modelPort.thenAnswer(request -> {
            try {
                Thread.sleep(80L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return new GenerationTestSupport.ScriptedModelPort.GenerateResult(
                    GenerationTestSupport.VALID_CONTENT, "mock:model-a", 10, 12, 80L, "stop", null);
        });
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                new GenerationRunCommand(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID, false,
                        GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID,
                        GenerationTestSupport.PAGE_ID, "session-1", null, null,
                        "做一个订单列表页面", "{}", "{}", 1024, null, null, 20L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_TIMEOUT", result.errorCode());
        assertEquals(List.of("run_started", "plan", "delta", "error", "done"), names(events));
        assertEquals("MODEL_TIMEOUT", events.get(3).data().get("code"));
        assertEquals(true, events.get(3).data().get("retryable"));
        assertEquals("FAILED", events.get(4).data().get("status"));
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.FAILED.name(), run.getStatus());
        assertEquals("MODEL_TIMEOUT", run.getErrorCode());
        assertNull(run.getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void upstreamExceptionMarksFailedWithoutDraft() {
        fixture.modelPort.thenThrow(new GenerationException.Upstream("MODEL_RATE_LIMITED", "模型限流", true));
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_RATE_LIMITED", result.errorCode());
        assertEquals(List.of("run_started", "plan", "delta", "error", "done"), names(events));
        Map<String, Object> error = events.get(3).data();
        assertEquals("MODEL_RATE_LIMITED", error.get("code"));
        assertEquals(true, error.get("retryable"));
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.FAILED.name(), run.getStatus());
        assertEquals("MODEL_RATE_LIMITED", run.getErrorCode());
        assertNull(run.getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void missingPageFailsBeforeModelCallAndNeverCreatesDraft() {
        fixture.pageExists = false;
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("PAGE_UNAVAILABLE", result.errorCode());
        assertEquals(List.of("run_started", "error", "done"), names(events));
        assertTrue(fixture.modelPort.requests.isEmpty(), "页面不可用时不得浪费模型调用");
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertEquals("PAGE_UNAVAILABLE", fixture.repository.rows.get(0).getErrorCode());
    }

    @Test
    void draftCreationFailureMarksFailedWithoutDraftEvent() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        when(fixture.draftService.createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any()))
                .thenThrow(new ServiceException("页面内容已变化，请重新生成预览后再应用"));
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("DRAFT_CREATE_FAILED", result.errorCode());
        assertTrue(names(events).contains("diff"));
        assertFalse(names(events).contains("draft"));
        assertEquals("error", events.get(events.size() - 2).name());
        assertEquals("DRAFT_CREATE_FAILED", events.get(events.size() - 2).data().get("code"));
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.FAILED.name(), run.getStatus());
        assertEquals("DRAFT_CREATE_FAILED", run.getErrorCode());
        assertNull(run.getDraftId());
    }

    @Test
    void withoutPageIdSucceedsWithoutDraft() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(GenerationTestSupport.TENANT,
                GenerationTestSupport.USER_ID, false, GenerationIntent.CREATE_PAGE, null, null,
                null, null, null, "新建一个空白页", "{}", "{}", 1024, null, null, 5000L);

        GenerationRunResult result = fixture.service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(List.of("run_started", "plan", "delta", "delta", "section", "validation", "diff", "done"),
                names(events));
        assertTrue(fixture.pagePortCalls.isEmpty());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertNull(run.getDraftId());
        assertNull(run.getPageId());
        assertTrue(run.getResultSummaryJson().contains("\"existingNodeCount\":0"));
    }

    @Test
    void sinkFailureCancelsAndMarksRunCancelled() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        List<GenerationEvent> seen = new ArrayList<>();
        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), event -> {
                    seen.add(event);
                    if (event.type() == GenerationEventType.DELTA) {
                        throw new IllegalStateException("broken pipe");
                    }
                });

        assertEquals(GenerationStatus.CANCELLED, result.status());
        assertEquals("CANCELLED", result.errorCode());
        // 客户端断开后仍按契约收敛终态事件（sink 只对 delta 抛错，故此用例能看到补发的 error/done；真实断连时由 emitQuietly 吞掉）
        assertEquals(List.of("run_started", "plan", "delta", "error", "done"), names(seen));
        assertEquals("CANCELLED", seen.get(3).data().get("code"));
        assertEquals("CANCELLED", seen.get(4).data().get("status"));
        StudioAiGeneration run = fixture.repository.rows.get(0);
        assertEquals(GenerationStatus.CANCELLED.name(), run.getStatus());
        assertNull(run.getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
    }

    @Test
    void explicitCancelByRunIdPropagatesToWaitingModelCall() throws Exception {
        fixture.modelPort.thenAnswer(request -> {
            long deadline = System.currentTimeMillis() + 3000L;
            while (!request.cancelToken().isCancelled() && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(5L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            throw new GenerationException.Cancelled("生成已取消");
        });
        List<GenerationEvent> events = Collections.synchronizedList(new ArrayList<>());
        AtomicReference<GenerationRunResult> resultRef = new AtomicReference<>();
        Thread worker = new Thread(() -> resultRef.set(fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add)), "studio-ai-gen-test");
        worker.start();
        long deadline = System.currentTimeMillis() + 3000L;
        while (fixture.repository.rows.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(5L);
        }
        assertFalse(fixture.repository.rows.isEmpty(), "run 记录应在 run 开始时即落库（RUNNING）");
        String runId = fixture.repository.rows.get(0).getRunId();
        assertTrue(fixture.service.cancel(runId));
        worker.join(3000L);
        assertFalse(worker.isAlive(), "取消应传播到等待中的模型调用");

        GenerationRunResult result = resultRef.get();
        assertNotNull(result);
        assertEquals(GenerationStatus.CANCELLED, result.status());
        assertEquals("CANCELLED", result.errorCode());
        assertEquals(GenerationStatus.CANCELLED.name(), fixture.repository.rows.get(0).getStatus());
        assertNull(fixture.repository.rows.get(0).getDraftId());
        verify(fixture.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertFalse(fixture.service.cancel("no-such-run"));
    }

    @Test
    void runRecordsAreQueryableByRunIdAndConditions() {
        fixture.modelPort.then(GenerationTestSupport.VALID_CONTENT);
        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), event -> { });

        StudioAiGeneration run = fixture.service.getRun(result.runId());
        assertEquals(result.runId(), run.getRunId());
        assertEquals(GenerationStatus.SUCCEEDED.name(), run.getStatus());
        assertEquals(1, fixture.service.listRuns(GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID,
                "succeeded", 10).size());
        assertTrue(fixture.service.listRuns(999L, null, null, 10).isEmpty());
        assertTrue(fixture.service.listRuns(null, null, "FAILED", 10).isEmpty());
        assertThrows(ServiceException.class, () -> fixture.service.getRun("missing-run"));
        assertThrows(ServiceException.class, () -> fixture.service.getRun(" "));
    }

    @Test
    void runRecordIsInsertedAsRunningBeforePipelineCompletes() {
        fixture.modelPort.thenAnswer(request -> {
            StudioAiGeneration running = fixture.repository.rows.get(0);
            assertEquals(GenerationStatus.RUNNING.name(), running.getStatus());
            assertEquals("RUNNING", running.getStatus());
            assertEquals(0, running.getRepairCount());
            assertNotNull(running.getRunId());
            assertEquals("做一个订单列表页面", request.userPrompt().contains("做一个订单列表页面") ? "做一个订单列表页面" : "");
            return new GenerationTestSupport.ScriptedModelPort.GenerateResult(
                    GenerationTestSupport.VALID_CONTENT, "mock:model-a", 20, 25, 8L, "stop", null);
        });

        GenerationRunResult result = fixture.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), event -> { });

        assertEquals(GenerationStatus.SUCCEEDED, result.status());
        assertEquals(GenerationStatus.SUCCEEDED.name(), fixture.repository.rows.get(0).getStatus());
    }

    private static List<String> names(List<GenerationEvent> events) {
        return events.stream().map(GenerationEvent::name).toList();
    }
}
