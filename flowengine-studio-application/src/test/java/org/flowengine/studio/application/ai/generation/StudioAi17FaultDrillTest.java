package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.observability.GenerationTraceStep;
import org.flowengine.studio.application.ai.observability.LoggingGenerationTraceAdapter;
import org.flowengine.studio.application.ai.observability.StudioAiRuntimeMetrics;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * STUDIO-AI-17 故障注入演练（隔离夹具：内存仓储 + 脚本化模型端口 + mock 草稿服务，不连接数据库/真实租户数据）：
 * ① 模型超时；② 模型限流；③ 模型上游 500；④ 部分 chunk 失败；⑤ DB 版本冲突（revision 变化）；
 * ⑥ 显式取消；⑦ 多任务同时运行隔离。每个场景断言终态/错误码/不落草稿 + 逐步 trace（runId/step/token/耗时/错误码）。
 * 演练结果写入 target/ai17-evidence/fault-drill.json（可用 -Dstudio.ai17.drill.out 覆盖）。
 * 20261228-chenweihua STUDIO-AI-17
 */
@Tag("local")
class StudioAi17FaultDrillTest {

    private static final List<Map<String, Object>> SCENARIOS =
            Collections.synchronizedList(new ArrayList<>());

    private static final String VALID_STYLE_OPS = """
            {"baseRevision":3,"ops":[{"op":"style","id":"n_old","style":{"fontSize":18,"color":"#ff0000"}}]}""";

    @BeforeAll
    static void clearScenarios() {
        SCENARIOS.clear();
    }

    @AfterAll
    static void writeDrill() {
        Map<String, Object> isolation = new LinkedHashMap<>();
        isolation.put("persistence", "in-memory repository + mock draft service (no database writes)");
        isolation.put("model", "scripted model port (no external network / real model calls)");
        isolation.put("productionDataTouched", false);
        isolation.put("tenantDataTouched", false);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schema", "studio.ai17-fault-drill/v1");
        payload.put("generatedAt", java.time.OffsetDateTime.now().toString());
        payload.put("isolation", isolation);
        payload.put("scenarios", new ArrayList<>(SCENARIOS));
        String target = System.getProperty("studio.ai17.drill.out");
        Path out = (target == null || target.isBlank())
                ? Path.of("target", "ai17-evidence", "fault-drill.json")
                : Path.of(target);
        try {
            if (out.getParent() != null) {
                Files.createDirectories(out.getParent());
            }
            Files.writeString(out, toJson(payload), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("写入故障演练证据失败: " + out, e);
        }
    }

    private static StudioAiRuntimeMetrics bindTrace(StudioAiGenerationApplicationService service) {
        StudioAiRuntimeMetrics metrics = new StudioAiRuntimeMetrics();
        service.bindTracePort(new LoggingGenerationTraceAdapter(metrics));
        return metrics;
    }

    private static List<GenerationTraceStep> assertTrace(StudioAiRuntimeMetrics metrics, String runId,
                                                         String expectedStatus, String expectedErrorCode) {
        List<GenerationTraceStep> steps = metrics.stepsForRun(runId);
        assertFalse(steps.isEmpty(), "应记录逐步 trace");
        for (int i = 0; i < steps.size(); i++) {
            assertEquals(i, steps.get(i).seq(), "trace seq 应连续递增");
            assertEquals(runId, steps.get(i).runId());
            assertNotNull(steps.get(i).step());
        }
        assertEquals("run", steps.get(0).step());
        assertEquals("RUNNING", steps.get(0).status());
        GenerationTraceStep terminal = steps.get(steps.size() - 1);
        assertTrue(terminal.terminal(), "最后一步应为终态 trace");
        assertEquals(expectedStatus, terminal.status());
        assertEquals(expectedErrorCode, terminal.errorCode());
        List<StudioAiRuntimeMetrics.RunOutcome> outcomes = metrics.outcomes().stream()
                .filter(outcome -> runId.equals(outcome.runId())).toList();
        assertEquals(1, outcomes.size(), "每个 run 应记录一条终态观测");
        assertEquals(expectedStatus, outcomes.get(0).status());
        assertEquals(expectedErrorCode, outcomes.get(0).errorCode());
        return steps;
    }

    private static Map<String, Object> traceSummary(StudioAiRuntimeMetrics metrics, String runId) {
        List<GenerationTraceStep> steps = metrics.stepsForRun(runId);
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("stepCount", steps.size());
        summary.put("steps", steps.stream().map(GenerationTraceStep::toMap).collect(Collectors.toList()));
        if (!steps.isEmpty()) {
            summary.put("terminalTrace", steps.get(steps.size() - 1).toMap());
        }
        return summary;
    }

    private static void recordScenario(String id, String title, Map<String, Object> observed) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("title", title);
        item.put("status", "passed");
        item.put("observed", observed);
        SCENARIOS.add(item);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void modelTimeoutFailsWithModelTimeoutAndTerminalTrace() {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        StudioAiRuntimeMetrics metrics = bindTrace(f.service);
        f.modelPort.thenAnswer(request -> {
            sleep(1200L);
            return new StudioGenerationModelPort.GenerateResult(GenerationTestSupport.VALID_CONTENT,
                    "mock:model-a", 10, 12, 1200L, "stop", null);
        });
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = f.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 600L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_TIMEOUT", result.errorCode());
        assertNull(result.draftId());
        assertEquals(1, f.modelPort.requests.size());
        assertEquals("MODEL_TIMEOUT", errorEvent(events).get("code"));
        assertEquals(true, errorEvent(events).get("retryable"));
        verify(f.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        List<GenerationTraceStep> steps = assertTrace(metrics, result.runId(), "FAILED", "MODEL_TIMEOUT");
        assertTrue(steps.stream().anyMatch(step -> "plan".equals(step.step())));

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, result.runId()));
        recordScenario("MODEL_TIMEOUT", "模型超时（整 run 超时阈值 600ms 触发）", observed);
    }

    @Test
    void modelRateLimitedFailsWithRateLimitedCodeAndTerminalTrace() {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        StudioAiRuntimeMetrics metrics = bindTrace(f.service);
        f.modelPort.thenThrow(new GenerationException.Upstream("MODEL_RATE_LIMITED", "模型限流（HTTP 429）", true));
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = f.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_RATE_LIMITED", result.errorCode());
        assertNull(result.draftId());
        assertEquals("MODEL_RATE_LIMITED", errorEvent(events).get("code"));
        assertEquals(true, errorEvent(events).get("retryable"));
        verify(f.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrace(metrics, result.runId(), "FAILED", "MODEL_RATE_LIMITED");

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("retryable", true);
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, result.runId()));
        recordScenario("MODEL_RATE_LIMITED", "模型限流（HTTP 429 上游异常映射）", observed);
    }

    @Test
    void modelUpstream500MapsToUpstreamErrorAndTerminalTrace() {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        StudioAiRuntimeMetrics metrics = bindTrace(f.service);
        f.modelPort.thenThrow(new IllegalStateException("upstream HTTP 500 internal error"));
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = f.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_UPSTREAM_ERROR", result.errorCode());
        assertNull(result.draftId());
        assertEquals("MODEL_UPSTREAM_ERROR", errorEvent(events).get("code"));
        assertEquals(true, errorEvent(events).get("retryable"));
        verify(f.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrace(metrics, result.runId(), "FAILED", "MODEL_UPSTREAM_ERROR");

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("retryable", true);
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, result.runId()));
        recordScenario("MODEL_UPSTREAM_500", "模型上游 500 异常映射为 MODEL_UPSTREAM_ERROR", observed);
    }

    @Test
    void partialChunkFailureFailsWithoutDraftAndTerminalTrace() {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        StudioAiRuntimeMetrics metrics = bindTrace(f.service);
        f.modelPort.thenAnswer(request -> {
            request.onDelta().accept("第一段增量");
            request.onDelta().accept("第二段增量");
            throw new IllegalStateException("stream reset after partial chunks");
        });
        List<GenerationEvent> events = new ArrayList<>();

        GenerationRunResult result = f.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("MODEL_UPSTREAM_ERROR", result.errorCode());
        assertNull(result.draftId());
        assertEquals(1, f.modelPort.requests.size(), "流中途失败不进入修复轮");
        assertEquals("MODEL_UPSTREAM_ERROR", errorEvent(events).get("code"));
        assertFalse(eventNames(events).contains("draft"));
        assertFalse(eventNames(events).contains("section"));
        verify(f.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrace(metrics, result.runId(), "FAILED", "MODEL_UPSTREAM_ERROR");

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("chunksSentToCoalescer", 2);
        observed.put("clientDeltaEvents", events.stream()
                .filter(event -> event.type() == GenerationEventType.DELTA).count());
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, result.runId()));
        recordScenario("PARTIAL_CHUNK_FAILURE", "模型流部分 chunk 后失败（不补发缓冲、不落草稿）", observed);
    }

    @Test
    void revisionConflictDuringGenerationRejectsDraftWithTerminalTrace() {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        AtomicInteger pageLoads = new AtomicInteger();
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) -> {
            int call = pageLoads.incrementAndGet();
            int revision = call == 1 ? 3 : 4;
            return Optional.of(new StudioGenerationPagePort.PageSnapshot(pageId,
                    GenerationTestSupport.PROJECT_ID, revision, GenerationTestSupport.EXISTING_PAGE_CONTENT));
        };
        StudioAiGenerationApplicationService service = new StudioAiGenerationApplicationService(
                f.repository, f.modelPort, new DefaultGenerationValidatorAdapter(), pagePort,
                f.draftService, f.auditPort, f.registry);
        StudioAiRuntimeMetrics metrics = bindTrace(service);
        f.modelPort.then(VALID_STYLE_OPS);
        List<GenerationEvent> events = new ArrayList<>();
        GenerationRunCommand command = new GenerationRunCommand(
                GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID, false, GenerationIntent.EDIT_PAGE,
                GenerationTestSupport.PROJECT_ID, GenerationTestSupport.PAGE_ID, "s-drill-conflict", null, null,
                "调整标题样式", "{}", "{}", 1024, null, null, 30_000L, null, null, null, null, null, 3);

        GenerationRunResult result = service.run(command, new GenerationCancelToken(), events::add);

        assertEquals(GenerationStatus.FAILED, result.status());
        assertEquals("REVISION_CONFLICT", result.errorCode());
        assertNull(result.draftId());
        assertEquals(2, pageLoads.get(), "调用前校验一次 + 落草稿前复核一次");
        assertEquals(1, f.modelPort.requests.size(), "模型生成完成后才发现 revision 变化");
        assertTrue(result.run().getResultSummaryJson().contains("\"latestRevision\":4"),
                result.run().getResultSummaryJson());
        verify(f.draftService, never()).createPatchDraft(any(), any(), anyBoolean(), any(), any(), any(), any(),
                any());
        assertTrace(metrics, result.runId(), "FAILED", "REVISION_CONFLICT");

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("pageLoads", pageLoads.get());
        observed.put("baseRevision", 3);
        observed.put("latestRevision", 4);
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, result.runId()));
        recordScenario("DB_REVISION_CONFLICT", "DB 版本冲突（生成期间页面 revision 3→4，落草稿前拒绝）", observed);
    }

    @Test
    void explicitCancelDuringModelCallMarksCancelledWithTerminalTrace() throws Exception {
        GenerationTestSupport.Fixture f = new GenerationTestSupport.Fixture();
        StudioAiRuntimeMetrics metrics = bindTrace(f.service);
        f.modelPort.thenAnswer(request -> {
            long deadline = System.currentTimeMillis() + 3000L;
            while (!request.cancelToken().isCancelled() && System.currentTimeMillis() < deadline) {
                sleep(5L);
            }
            throw new GenerationException.Cancelled("生成已取消");
        });
        List<GenerationEvent> events = Collections.synchronizedList(new ArrayList<>());
        AtomicReference<GenerationRunResult> resultRef = new AtomicReference<>();
        Thread worker = new Thread(() -> resultRef.set(f.service.run(
                GenerationTestSupport.editCommand(GenerationTestSupport.PAGE_ID, 5000L),
                new GenerationCancelToken(), events::add)), "ai17-cancel-drill");
        worker.start();
        long deadline = System.currentTimeMillis() + 3000L;
        while (f.repository.rows.isEmpty() && System.currentTimeMillis() < deadline) {
            sleep(5L);
        }
        assertFalse(f.repository.rows.isEmpty(), "run 记录应在 run 开始时即落库");
        String runId = f.repository.rows.get(0).getRunId();
        long cancelStart = System.nanoTime();
        assertTrue(f.service.cancel(runId));
        worker.join(3000L);
        long cancelToFinishMs = (System.nanoTime() - cancelStart) / 1_000_000L;
        assertFalse(worker.isAlive(), "取消应传播到等待中的模型调用");

        GenerationRunResult result = resultRef.get();
        assertNotNull(result);
        assertEquals(GenerationStatus.CANCELLED, result.status());
        assertEquals("CANCELLED", result.errorCode());
        assertNull(result.draftId());
        assertEquals("CANCELLED", f.repository.rows.get(0).getStatus());
        verify(f.draftService, never()).createDraft(any(), any(), anyBoolean(), any(), any(), any(), any());
        assertTrace(metrics, runId, "CANCELLED", "CANCELLED");

        Map<String, Object> observed = new LinkedHashMap<>();
        observed.put("runStatus", result.status().name());
        observed.put("errorCode", result.errorCode());
        observed.put("draftCreated", false);
        observed.put("cancelToFinishMs", cancelToFinishMs);
        observed.put("workerAliveAfterJoin", false);
        observed.put("modelCalls", f.modelPort.requests.size());
        observed.put("eventNames", eventNames(events));
        observed.put("trace", traceSummary(metrics, runId));
        recordScenario("EXPLICIT_CANCEL", "显式取消运行中的 run（传播到等待中的模型调用）", observed);
    }

    @Test
    void concurrentRunsAreIsolatedAndAllSucceedWithTraces() throws Exception {
        ConcurrentRepository repository = new ConcurrentRepository();
        StudioAiDraftApplicationService draftService = mock(StudioAiDraftApplicationService.class);
        AtomicLong draftSequence = new AtomicLong(500L);
        when(draftService.createDraft(any(), anyLong(), anyBoolean(), anyLong(), any(), any(), any()))
                .thenAnswer(inv -> new StudioAiDraft()
                        .setId(draftSequence.incrementAndGet())
                        .setProjectId(GenerationTestSupport.PROJECT_ID)
                        .setPageId(inv.getArgument(3))
                        .setBaseRevision(3)
                        .setStatus("DRAFT")
                        .setPreviewJson(GenerationTestSupport.PREVIEW_JSON)
                        .setResultJson("{}")
                        .setCreateTime(LocalDateTime.now()));
        AtomicInteger modelCalls = new AtomicInteger();
        StudioGenerationModelPort modelPort = request -> {
            modelCalls.incrementAndGet();
            if (request.onDelta() != null) {
                request.onDelta().accept("并行增量-" + request.runId().substring(0, 8));
            }
            return new StudioGenerationModelPort.GenerateResult(GenerationTestSupport.VALID_CONTENT,
                    "mock:model-a", 30, 40, 5L, "stop", null);
        };
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) ->
                Optional.of(new StudioGenerationPagePort.PageSnapshot(pageId,
                        GenerationTestSupport.PROJECT_ID, 3, GenerationTestSupport.EXISTING_PAGE_CONTENT));
        AtomicInteger audited = new AtomicInteger();
        GenerationAuditPort auditPort = record -> audited.incrementAndGet();
        GenerationRunRegistry registry = new GenerationRunRegistry();
        StudioAiGenerationApplicationService service = new StudioAiGenerationApplicationService(
                repository, modelPort, new DefaultGenerationValidatorAdapter(), pagePort, draftService,
                auditPort, registry);
        StudioAiRuntimeMetrics metrics = bindTrace(service);

        int tasks = 8;
        ExecutorService pool = Executors.newFixedThreadPool(tasks);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<GenerationRunResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < tasks; i++) {
                final int index = i;
                futures.add(pool.submit(() -> {
                    gate.await(3, TimeUnit.SECONDS);
                    List<GenerationEvent> events = Collections.synchronizedList(new ArrayList<>());
                    GenerationRunResult result = service.run(
                            new GenerationRunCommand(GenerationTestSupport.TENANT, GenerationTestSupport.USER_ID,
                                    false, GenerationIntent.EDIT_PAGE, GenerationTestSupport.PROJECT_ID,
                                    GenerationTestSupport.PAGE_ID, "s-concurrent-" + index, null, null,
                                    "并行生成订单页 " + index, "{}", "{}", 1024, null, null, 5000L),
                            new GenerationCancelToken(), events::add);
                    return result;
                }));
            }
            gate.countDown();
            List<GenerationRunResult> results = new ArrayList<>();
            for (Future<GenerationRunResult> future : futures) {
                results.add(future.get(15, TimeUnit.SECONDS));
            }
            assertEquals(tasks, results.size());
            long succeeded = results.stream().filter(r -> r.status() == GenerationStatus.SUCCEEDED).count();
            assertEquals(tasks, succeeded);
            long uniqueRunIds = results.stream().map(GenerationRunResult::runId).distinct().count();
            assertEquals(tasks, uniqueRunIds);
            assertEquals(tasks, repository.rows.size());
            assertTrue(repository.rows.stream().allMatch(row -> "SUCCEEDED".equals(row.getStatus())));
            assertTrue(repository.rows.stream().allMatch(row -> row.getDraftId() != null));
            assertEquals(0, registry.activeCount());
            assertEquals(tasks, modelCalls.get());
            assertEquals(tasks * 2, audited.get(), "每个 run 开始+结束各一条审计");
            int tracesComplete = 0;
            for (GenerationRunResult result : results) {
                assertTrace(metrics, result.runId(), "SUCCEEDED", null);
                List<GenerationTraceStep> steps = metrics.stepsForRun(result.runId());
                GenerationTraceStep terminal = steps.get(steps.size() - 1);
                assertEquals(30, terminal.promptTokens());
                assertEquals(40, terminal.completionTokens());
                tracesComplete++;
            }
            assertEquals(tasks, tracesComplete);

            Map<String, Object> observed = new LinkedHashMap<>();
            observed.put("tasks", tasks);
            observed.put("succeeded", succeeded);
            observed.put("uniqueRunIds", uniqueRunIds);
            observed.put("rowsPersisted", repository.rows.size());
            observed.put("registryActiveAfter", registry.activeCount());
            observed.put("modelCalls", modelCalls.get());
            observed.put("auditRecords", audited.get());
            observed.put("traceTerminalPerRun", tracesComplete);
            observed.put("perRunTokens", "prompt=30,completion=40");
            observed.put("sampleRunIds", results.stream().map(GenerationRunResult::runId).limit(3).toList());
            recordScenario("CONCURRENT_RUNS", "多任务同时运行（8 个 run 并行执行，runId/草稿/trace 相互隔离）", observed);
        } finally {
            pool.shutdownNow();
        }
    }

    private static Map<String, Object> errorEvent(List<GenerationEvent> events) {
        return events.stream()
                .filter(event -> event.type() == GenerationEventType.ERROR)
                .reduce((first, second) -> second)
                .map(GenerationEvent::data)
                .orElseThrow(() -> new AssertionError("应包含 error 终态事件"));
    }

    private static List<String> eventNames(List<GenerationEvent> events) {
        return events.stream().map(GenerationEvent::name).toList();
    }

    private static final class ConcurrentRepository implements StudioAiGenerationRepository {
        final CopyOnWriteArrayList<StudioAiGeneration> rows = new CopyOnWriteArrayList<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public int insert(StudioAiGeneration generation) {
            generation.setId(sequence.incrementAndGet());
            rows.add(generation);
            return 1;
        }

        @Override
        public int updateRun(StudioAiGeneration generation) {
            for (int i = 0; i < rows.size(); i++) {
                if (Objects.equals(rows.get(i).getId(), generation.getId())) {
                    rows.set(i, generation);
                    return 1;
                }
            }
            return 0;
        }

        @Override
        public StudioAiGeneration selectById(Long id) {
            return rows.stream().filter(row -> Objects.equals(row.getId(), id)).findFirst().orElse(null);
        }

        @Override
        public StudioAiGeneration selectByRunId(String runId) {
            return rows.stream().filter(row -> Objects.equals(row.getRunId(), runId)).findFirst().orElse(null);
        }

        @Override
        public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
            return rows.stream()
                    .filter(row -> projectId == null || Objects.equals(projectId, row.getProjectId()))
                    .filter(row -> pageId == null || Objects.equals(pageId, row.getPageId()))
                    .filter(row -> status == null || Objects.equals(status, row.getStatus()))
                    .sorted(Comparator.comparing(StudioAiGeneration::getId).reversed())
                    .limit(Math.max(1, limit))
                    .collect(Collectors.toList());
        }
    }

    private static String toJson(Object value) {
        StringBuilder out = new StringBuilder();
        writeJson(out, value);
        return out.toString();
    }

    private static void writeJson(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else if (value instanceof String text) {
            out.append('"');
            for (char c : text.toCharArray()) {
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
            out.append('"');
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeJson(out, String.valueOf(entry.getKey()));
                out.append(':');
                writeJson(out, entry.getValue());
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            boolean first = true;
            for (Object item : list) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeJson(out, item);
            }
            out.append(']');
        } else {
            writeJson(out, String.valueOf(value));
        }
    }
}
