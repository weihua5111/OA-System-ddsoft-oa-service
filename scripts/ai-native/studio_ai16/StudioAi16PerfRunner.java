package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.context.ContextAssemblyRequest;
import org.flowengine.studio.application.ai.context.ContextAssemblyResult;
import org.flowengine.studio.application.ai.context.ContextProperties;
import org.flowengine.studio.application.ai.context.GenerationCache;
import org.flowengine.studio.application.ai.context.JsonOutputConstraintAssembler;
import org.flowengine.studio.application.ai.context.PageSummaryBuilder;
import org.flowengine.studio.application.ai.context.PromptVersionRegistry;
import org.flowengine.studio.application.ai.context.StudioContextAssembler;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.integration.WorkAiModelGatewayAdapter;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.workai.infrastructure.ai.OpenAiCompatibleLlmGateway;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.mockito.Mockito;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 20261228-AI16：真实模型流式生成性能压测 runner（放在 scripts/ai-native/studio_ai16，不进仓库测试集）。
 * <p>
 * 复用生产类：OpenAiCompatibleLlmGateway → WorkAiModelGatewayAdapter → ModelGatewayStudioGenerationModelAdapter
 * → StudioAiGenerationApplicationService（含 AI-11 StrictGenerationValidatorAdapter、AI-13 上下文装配/提示词版本），
 * 只把 DB/草稿落库换成内存/桩实现，用于采集真实「首 token 延迟 / 单页端到端延迟 / 增量帧合并 / 取消传播」。
 * 另含纯本地基准：上下文装配、1000 节点页面摘要、生成缓存 put/get。
 * 密钥只来自环境变量 WORKAI_AI_API_KEY（经 env:// 引用），绝不打印/落盘。
 */
public class StudioAi16PerfRunner {

    private static final ObjectMapper M = new ObjectMapper();
    private static final String DEFAULT_BASE_URL = "https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1";
    private static final String DEFAULT_MODEL = "deepseek-v4.1-flash-1214";
    private static final long TIMEOUT_MS = 120_000L;
    /** 与工作台 generationClient 默认输出预算一致（WORKBENCH_MAX_OUTPUT_TOKENS=32768，推理模型 8192 会被截断）。 */
    private static final int PAGE_MAX_OUTPUT_TOKENS = 32_768;
    private static final String PAGE_PROMPT =
            "生成一个订单管理列表页：顶部标题栏「订单管理」；查询区包含订单号输入框、状态下拉框、查询按钮、重置按钮；"
                    + "下方是订单表格（订单号、客户名称、金额、状态、创建时间列），带状态标签与查看/编辑操作列；"
                    + "表格下方是分页；页面右上角有「新建订单」「批量导出」按钮。节点总数控制在 40 个以内。";

    public static void main(String[] args) throws Exception {
        String outPath = args.length > 0 ? args[0] : "studio-ai16-live.json";
        int streamRuns = args.length > 1 ? Integer.parseInt(args[1]) : 10;
        String baseUrl = envOr("WORKAI_AI_BASE_URL", DEFAULT_BASE_URL);
        String model = envOr("WORKAI_AI_MODEL", DEFAULT_MODEL);
        String key = System.getenv("WORKAI_AI_API_KEY");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("schemaVersion", "studio.ai16-live-perf/v1");
        out.put("generatedAt", OffsetDateTime.now().toString());
        out.put("runner", "scripts/ai-native/studio_ai16/StudioAi16PerfRunner.java");
        out.put("model", model);
        out.put("baseUrl", baseUrl);
        out.put("keyPresent", key != null && !key.isBlank());
        out.put("pagePrompt", PAGE_PROMPT);
        out.put("maxOutputTokens", PAGE_MAX_OUTPUT_TOKENS);

        Runtime rt = Runtime.getRuntime();
        long heapBeforeLocal = usedHeapBytes(rt);
        out.put("localPerf", localPerf());
        long heapAfterLocal = usedHeapBytes(rt);

        if (key == null || key.isBlank()) {
            Map<String, Object> blocked = new LinkedHashMap<>();
            blocked.put("status", "BLOCKED");
            blocked.put("reason", "WORKAI_AI_API_KEY_MISSING");
            out.put("live", blocked);
            out.put("jvmMemory", memorySnapshot(rt, heapBeforeLocal, heapAfterLocal, heapAfterLocal));
            write(out, outPath);
            System.out.println("[AI16] key missing: wrote BLOCKED result to " + outPath);
            System.exit(2);
            return;
        }

        out.put("live", livePerf(baseUrl, model, streamRuns));
        long heapAfterLive = usedHeapBytes(rt);
        out.put("jvmMemory", memorySnapshot(rt, heapBeforeLocal, heapAfterLocal, heapAfterLive));
        write(out, outPath);
        Map<?, ?> live = (Map<?, ?>) out.get("live");
        List<?> runs = (List<?>) live.get("runs");
        System.out.println("[AI16] wrote " + outPath + " streamRuns=" + (runs == null ? 0 : runs.size())
                + " slowConsumer=" + live.get("slowConsumerStatus")
                + " cancelProbe=" + live.get("cancelProbeStatus"));
    }

    /** 粗粒度堆占用探针：连续 GC 后取已用堆，用于观察 20 次真实生成前后有无明显堆增长（不是泄漏判定器）。 */
    private static long usedHeapBytes(Runtime rt) {
        for (int i = 0; i < 3; i++) {
            System.gc();
            try {
                Thread.sleep(60L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return rt.totalMemory() - rt.freeMemory();
    }

    private static Map<String, Object> memorySnapshot(Runtime rt, long beforeLocal, long afterLocal,
                                                      long afterLive) {
        Map<String, Object> mem = new LinkedHashMap<>();
        mem.put("heapBeforeLocalBytes", beforeLocal);
        mem.put("heapAfterLocalBytes", afterLocal);
        mem.put("heapAfterLiveBytes", afterLive);
        mem.put("heapMaxBytes", rt.maxMemory());
        mem.put("localDeltaBytes", afterLocal - beforeLocal);
        mem.put("liveDeltaBytes", afterLive - afterLocal);
        mem.put("note", "System.gc() 后 usedHeap 快照；只作内存趋势佐证，非泄漏判定器（泄漏以 FE-08 runtimePerf 堆门禁为准）");
        return mem;
    }

    // ------------------------------------------------------------------ local perf

    private static Map<String, Object> localPerf() {
        Map<String, Object> local = new LinkedHashMap<>();
        ContextProperties props = new ContextProperties();
        StudioContextAssembler assembler = new StudioContextAssembler(props);
        String query = "创建一个销售数据仪表盘，包含 KPI 指标卡、折线图、筛选栏和数据表格";
        for (int i = 0; i < 10; i++) {
            assembler.assemble(ContextAssemblyRequest.query(query));
        }
        long[] samples = new long[100];
        ContextAssemblyResult last = null;
        for (int i = 0; i < samples.length; i++) {
            long t0 = System.nanoTime();
            last = assembler.assemble(ContextAssemblyRequest.query(query));
            samples[i] = System.nanoTime() - t0;
        }
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("iterations", samples.length);
        ctx.put("query", query);
        putLatency(ctx, samples, 1_000_000.0);
        ctx.put("promptFragmentChars", last.promptFragment().length());
        ctx.put("totalChars", last.totalChars());
        ctx.put("totalBudgetChars", last.totalBudgetChars());
        ctx.put("withinBudget", last.withinBudget());
        ctx.put("trimCount", last.trims().size());
        local.put("contextAssembly", ctx);

        String page1000 = thousandNodePageJson(1000);
        PageSummaryBuilder summaryBuilder = new PageSummaryBuilder();
        for (int i = 0; i < 5; i++) {
            summaryBuilder.build(page1000, 1800);
        }
        int summaryIterations = 50;
        long[] summarySamples = new long[summaryIterations];
        PageSummaryBuilder.PageSummary summary = null;
        for (int i = 0; i < summaryIterations; i++) {
            long t0 = System.nanoTime();
            summary = summaryBuilder.build(page1000, 1800);
            summarySamples[i] = System.nanoTime() - t0;
        }
        Map<String, Object> ps = new LinkedHashMap<>();
        ps.put("pageNodes", 1000);
        ps.put("iterations", summaryIterations);
        putLatency(ps, summarySamples, 1_000_000.0);
        ps.put("summaryNodeCount", summary.nodeCount());
        ps.put("summaryTruncated", summary.truncated());
        ps.put("summaryMaxNodes", PageSummaryBuilder.MAX_NODES);
        ps.put("renderedChars", summary.rendered().length());
        local.put("pageSummary1000", ps);

        for (int i = 0; i < 5; i++) {
            assembler.assemble(ContextAssemblyRequest.forPageEdit(query, page1000, List.of("n0"), "{}"));
        }
        int pageCtxIterations = 50;
        long[] pageCtxSamples = new long[pageCtxIterations];
        ContextAssemblyResult pageCtx = null;
        for (int i = 0; i < pageCtxIterations; i++) {
            long t0 = System.nanoTime();
            pageCtx = assembler.assemble(ContextAssemblyRequest.forPageEdit(query, page1000, List.of("n0"), "{}"));
            pageCtxSamples[i] = System.nanoTime() - t0;
        }
        Map<String, Object> pctx = new LinkedHashMap<>();
        pctx.put("iterations", pageCtxIterations);
        pctx.put("pageNodes", 1000);
        putLatency(pctx, pageCtxSamples, 1_000_000.0);
        pctx.put("promptFragmentChars", pageCtx.promptFragment().length());
        pctx.put("withinBudget", pageCtx.withinBudget());
        pctx.put("trimCount", pageCtx.trims().size());
        local.put("contextAssemblyWith1000NodePage", pctx);

        GenerationCache cache = new GenerationCache(true, 60, 64, java.time.Clock.systemUTC());
        int cacheIterations = 500;
        long[] putSamples = new long[cacheIterations];
        long[] getSamples = new long[cacheIterations];
        for (int i = 0; i < cacheIterations; i++) {
            String instruction = "page-" + i;
            long p0 = System.nanoTime();
            cache.put("000000", 7L, "{\"nodes\":[]}", instruction, "v1",
                    "{\"nodes\":[{\"id\":\"n1\"}]}");
            putSamples[i] = System.nanoTime() - p0;
            long g0 = System.nanoTime();
            cache.get("000000", 7L, "{\"nodes\":[]}", instruction, "v1");
            getSamples[i] = System.nanoTime() - g0;
        }
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("enabled", cache.enabled());
        c.put("iterations", cacheIterations);
        c.put("size", cache.size());
        putLatency(c, putSamples, 1_000_000.0, "put");
        putLatency(c, getSamples, 1_000_000.0, "get");
        local.put("generationCache", c);
        return local;
    }

    private static String thousandNodePageJson(int count) {
        StringBuilder sb = new StringBuilder(160_000);
        sb.append("{\"nodes\":[");
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"id\":\"n").append(i).append("\",\"type\":\"rect\",\"name\":\"R").append(i)
                    .append("\",\"left\":").append((i % 40) * 60).append(",\"top\":").append((i / 40) * 60)
                    .append(",\"width\":40,\"height\":40,\"props\":{\"text\":\"T").append(i).append("\"}}");
        }
        sb.append("]}");
        return sb.toString();
    }

    // ------------------------------------------------------------------ live perf

    private static Map<String, Object> livePerf(String baseUrl, String model, int streamRuns) throws Exception {
        WorkAiGatewayProperties gwProps = new WorkAiGatewayProperties();
        OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(gwProps);
        LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(protocol));
        GatewayRateLimiter rateLimiter = new GatewayRateLimiter(gwProps);
        GatewayRetryExecutor retryExecutor = GatewayRetryExecutor.from(gwProps);
        ResilientModelClient client = new ResilientModelClient(registry, rateLimiter, retryExecutor);
        OpenAiCompatibleLlmGateway gateway = new OpenAiCompatibleLlmGateway(client, gwProps);
        WorkAiModelGatewayAdapter gatewayAdapter = new WorkAiModelGatewayAdapter(gateway);

        AtomicReference<List<SysModelEndpoint>> endpointRef = new AtomicReference<>(List.of());
        SysModelEndpointMapper endpointMapper = mapperProxy(SysModelEndpointMapper.class, endpointRef);
        SysModelEndpoint endpoint = endpoint("ai16-chat-deepseek", model, "[\"chat\"]", 100, baseUrl);
        endpointRef.set(List.of(endpoint));
        ModelGatewayStudioGenerationModelAdapter modelAdapter =
                new ModelGatewayStudioGenerationModelAdapter(gatewayAdapter, endpointMapper);

        StudioAiDraftApplicationService draftService = Mockito.mock(StudioAiDraftApplicationService.class);
        when(draftService.createTargetDraft(any(), anyLong(), anyBoolean(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    System.out.println("[AI16] draftService.createTargetDraft invoked argc="
                            + inv.getArguments().length + " targetType=" + inv.getArgument(3)
                            + " projectId=" + inv.getArgument(4));
                    try {
                        return new StudioAiDraft()
                                .setId(9001L)
                                .setTargetType(inv.getArgument(3))
                                .setProjectId(inv.getArgument(4))
                                .setBaseRevision(0)
                                .setStatus("DRAFT")
                                .setPreviewJson("{\"targetType\":\"NEW_PAGE\",\"nodeCount\":1}")
                                .setResultJson("{}")
                                .setCreateTime(LocalDateTime.now());
                    } catch (RuntimeException ex) {
                        System.out.println("[AI16] draft stub threw " + ex);
                        throw ex;
                    }
                });
        when(draftService.createTargetDraftWithProtocol(any(), anyLong(), anyBoolean(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    System.out.println("[AI16] draftService.createTargetDraftWithProtocol invoked argc="
                            + inv.getArguments().length + " targetType=" + inv.getArgument(3)
                            + " projectId=" + inv.getArgument(4));
                    try {
                        return new StudioAiDraft()
                                .setId(9002L)
                                .setTargetType(inv.getArgument(3))
                                .setProjectId(inv.getArgument(4))
                                .setBaseRevision(0)
                                .setStatus("DRAFT")
                                .setPreviewJson("{\"targetType\":\"NEW_PAGE\",\"nodeCount\":1}")
                                .setResultJson("{}")
                                .setCreateTime(LocalDateTime.now());
                    } catch (RuntimeException ex) {
                        System.out.println("[AI16] draft protocol stub threw " + ex);
                        throw ex;
                    }
                });

        ContextProperties contextProperties = new ContextProperties();
        StudioContextAssembler assembler = new StudioContextAssembler(contextProperties);
        PromptVersionRegistry promptRegistry = new PromptVersionRegistry(contextProperties);
        JsonOutputConstraintAssembler jsonAssembler = new JsonOutputConstraintAssembler(promptRegistry);

        Map<String, Object> live = new LinkedHashMap<>();
        List<Map<String, Object>> runs = new ArrayList<>();
        for (int i = 1; i <= streamRuns; i++) {
            UpstreamRecordingPort upstream = new UpstreamRecordingPort(gatewayAdapter);
            ModelGatewayStudioGenerationModelAdapter perRunAdapter =
                    new ModelGatewayStudioGenerationModelAdapter(upstream, endpointMapper);
            RecordingModelPort recording = new RecordingModelPort(perRunAdapter, null);
            StudioAiGenerationApplicationService service = buildService(recording, draftService);
            service.bindContextAssembler(assembler);
            service.bindPromptVersionRegistry(promptRegistry);
            service.bindJsonOutputConstraintAssembler(jsonAssembler);
            GenerationRunCommand command = pageCommand(i);
            EventCollector events = new EventCollector();
            long t0 = System.nanoTime();
            events.startNanos = t0;
            GenerationRunResult result = service.run(command, new GenerationCancelToken(), events);
            long totalNanos = System.nanoTime() - t0;
            Map<String, Object> row = describeRun(i, result, events, recording, upstream, totalNanos);
            runs.add(row);
            System.out.println("[AI16] run " + i + "/" + streamRuns + " status=" + row.get("status")
                    + " totalMs=" + row.get("totalMs") + " firstTokenMs=" + row.get("firstTokenMs")
                    + " nodes=" + row.get("nodeCount") + " modelCalls=" + recording.records.size());
        }
        live.put("status", "COMPLETED");
        live.put("pagePrompt", PAGE_PROMPT);
        live.put("runs", runs);
        live.put("runCount", runs.size());

        // 慢消费者背压探针：sink 对每个 delta 事件阻塞 80ms，仍应完整成功（内容不丢、不越界堆积）
        UpstreamRecordingPort slowUpstream = new UpstreamRecordingPort(gatewayAdapter);
        ModelGatewayStudioGenerationModelAdapter slowAdapter =
                new ModelGatewayStudioGenerationModelAdapter(slowUpstream, endpointMapper);
        RecordingModelPort slowRecording = new RecordingModelPort(slowAdapter, null);
        StudioAiGenerationApplicationService slowService = buildService(slowRecording, draftService);
        slowService.bindContextAssembler(assembler);
        slowService.bindPromptVersionRegistry(promptRegistry);
        slowService.bindJsonOutputConstraintAssembler(jsonAssembler);
        EventCollector slowEvents = new EventCollector();
        long slowStart = System.nanoTime();
        slowEvents.startNanos = slowStart;
        long slowSleepNanos = 80_000_000L;
        GenerationRunResult slowResult = slowService.run(pageCommand(9901), new GenerationCancelToken(), event -> {
            slowEvents.accept(event);
            if (event.type() == GenerationEventType.DELTA) {
                sleepNanos(slowSleepNanos);
            }
        });
        long slowTotal = System.nanoTime() - slowStart;
        Map<String, Object> slow = describeRun(9901, slowResult, slowEvents, slowRecording, slowUpstream, slowTotal);
        slow.put("sinkSleepMsPerDelta", 80);
        slow.put("sinkDelayMs", countOf(slowEvents.events, GenerationEventType.DELTA) * 80);
        live.put("slowConsumer", slow);
        live.put("slowConsumerStatus", slowResult.status().name());

        // 取消探针：收到第一段模型增量后立即 cancel，验证上游读取停止、run 收敛 CANCELLED、不落草稿
        UpstreamRecordingPort cancelUpstream = new UpstreamRecordingPort(gatewayAdapter);
        ModelGatewayStudioGenerationModelAdapter cancelAdapter =
                new ModelGatewayStudioGenerationModelAdapter(cancelUpstream, endpointMapper);
        RecordingModelPort cancelRecording = new RecordingModelPort(cancelAdapter, null);
        StudioAiGenerationApplicationService cancelService = buildService(cancelRecording, draftService);
        cancelService.bindContextAssembler(assembler);
        cancelService.bindPromptVersionRegistry(promptRegistry);
        cancelService.bindJsonOutputConstraintAssembler(jsonAssembler);
        GenerationCancelToken cancelToken = new GenerationCancelToken();
        AtomicReference<Long> cancelAtNanos = new AtomicReference<>(0L);
        cancelRecording.onFirstFragment = () -> {
            if (cancelAtNanos.compareAndSet(0L, System.nanoTime())) {
                cancelToken.cancel();
            }
        };
        EventCollector cancelEvents = new EventCollector();
        long cancelStart = System.nanoTime();
        cancelEvents.startNanos = cancelStart;
        GenerationRunResult cancelResult = cancelService.run(pageCommand(9902), cancelToken, cancelEvents);
        long cancelTotal = System.nanoTime() - cancelStart;
        Map<String, Object> cancel = describeRun(9902, cancelResult, cancelEvents, cancelRecording, cancelUpstream,
                cancelTotal);
        long cancelAt = cancelAtNanos.get();
        cancel.put("cancelAtMs", cancelAt > 0 ? round3((cancelAt - cancelStart) / 1_000_000.0) : null);
        cancel.put("cancelToEndMs", cancelAt > 0
                ? round3((cancelStart + cancelTotal - cancelAt) / 1_000_000.0) : null);
        long emittedAfterCancel = 0;
        for (int i = 0; i < cancelEvents.events.size(); i++) {
            if (cancelEvents.events.get(i).type() == GenerationEventType.DELTA
                    && cancelEvents.nanos.get(i) > cancelAt) {
                emittedAfterCancel++;
            }
        }
        cancel.put("emittedAfterCancel", emittedAfterCancel);
        cancel.put("draftCreated", cancelResult.draftId() != null);
        live.put("cancelProbe", cancel);
        live.put("cancelProbeStatus", cancelResult.status().name());
        return live;
    }

    private static StudioAiGenerationApplicationService buildService(RecordingModelPort modelPort,
                                                                      StudioAiDraftApplicationService draftService) {
        GenerationTestSupport.InMemoryRepository repository = new GenerationTestSupport.InMemoryRepository();
        GenerationTestSupport.RecordingAuditPort audit = new GenerationTestSupport.RecordingAuditPort();
        StudioGenerationPagePort pagePort = (tenantId, userId, admin, pageId) -> Optional.empty();
        return new StudioAiGenerationApplicationService(
                repository,
                modelPort,
                new StrictGenerationValidatorAdapter(),
                pagePort,
                draftService,
                audit,
                new GenerationRunRegistry());
    }

    private static GenerationRunCommand pageCommand(int index) {
        return new GenerationRunCommand(
                "000000", 1001L, false, GenerationIntent.CREATE_PAGE, 7L, null,
                "ai16-session-" + index, null, null, PAGE_PROMPT, "{}", "{}", PAGE_MAX_OUTPUT_TOKENS,
                null, null, TIMEOUT_MS, "NEW_PAGE", "AI16 性能页", "design", null, null);
    }

    private static Map<String, Object> describeRun(int index, GenerationRunResult result,
                                                   EventCollector sink, RecordingModelPort recording,
                                                   UpstreamRecordingPort upstream,
                                                   long totalNanos) throws Exception {
        List<GenerationEvent> events = sink.events;
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("index", index);
        row.put("status", result.status().name());
        row.put("errorCode", result.errorCode());
        row.put("totalMs", round3(totalNanos / 1_000_000.0));
        row.put("serviceLatencyMs", result.run() == null ? null : result.run().getLatencyMs());
        row.put("repairCount", result.run() == null ? null : result.run().getRepairCount());
        row.put("promptTokens", result.run() == null ? null : result.run().getPromptTokens());
        row.put("completionTokens", result.run() == null ? null : result.run().getCompletionTokens());
        row.put("draftId", result.draftId());
        row.put("nodeCount", result.result() == null ? 0 : result.result().nodes().size());
        long deltaEvents = countOf(events, GenerationEventType.DELTA);
        row.put("sseDeltaEvents", deltaEvents);
        row.put("sseDeltaChars", events.stream()
                .filter(e -> e.type() == GenerationEventType.DELTA)
                .map(e -> e.data() == null ? "" : String.valueOf(e.data().getOrDefault("text", "")))
                .mapToInt(String::length)
                .sum());
        row.put("eventTypes", events.stream().map(e -> e.name()).toList());
        List<Map<String, Object>> errorEvents = new ArrayList<>();
        for (GenerationEvent e : events) {
            if (e.type() == GenerationEventType.ERROR) {
                errorEvents.add(e.data() == null ? Map.of() : new LinkedHashMap<>(e.data()));
            }
        }
        row.put("errorEvents", errorEvents);
        // 校验失败事件携带的 errors（定位为何进入修复轮 / 影响单页端到端时延）
        List<Map<String, Object>> validationFailures = new ArrayList<>();
        for (GenerationEvent e : events) {
            if (e.type() == GenerationEventType.VALIDATION && e.data() != null
                    && Boolean.FALSE.equals(e.data().get("ok"))) {
                Object errs = e.data().get("errors");
                Map<String, Object> item = new LinkedHashMap<>();
                if (errs instanceof List<?> list) {
                    item.put("errorCount", list.size());
                    item.put("errors", list.size() > 12 ? new ArrayList<>(list.subList(0, 12)) : new ArrayList<>(list));
                } else {
                    item.put("errors", errs);
                }
                validationFailures.add(item);
            }
        }
        row.put("validationFailures", validationFailures);
        List<Map<String, Object>> calls = new ArrayList<>();
        double firstTokenMs = -1;
        for (RecordingModelPort.CallRecord rec : recording.records) {
            Map<String, Object> call = new LinkedHashMap<>();
            call.put("firstDeltaMs", rec.firstDeltaNanos == 0 ? null : round3((rec.firstDeltaNanos - rec.startNanos) / 1_000_000.0));
            call.put("lastDeltaMs", rec.lastDeltaNanos == 0 ? null : round3((rec.lastDeltaNanos - rec.startNanos) / 1_000_000.0));
            call.put("totalMs", rec.endNanos == 0 ? null : round3((rec.endNanos - rec.startNanos) / 1_000_000.0));
            call.put("rawFragments", rec.rawFragments);
            call.put("rawChars", rec.rawChars);
            call.put("promptTokens", rec.promptTokens);
            call.put("completionTokens", rec.completionTokens);
            call.put("finishReason", rec.finishReason);
            call.put("error", rec.error);
            calls.add(call);
            if (firstTokenMs < 0 && rec.firstDeltaNanos > 0) {
                firstTokenMs = round3((rec.firstDeltaNanos - rec.startNanos) / 1_000_000.0);
            }
        }
        row.put("modelCalls", calls);
        row.put("firstTokenMs", firstTokenMs < 0 ? null : firstTokenMs);
        List<Map<String, Object>> upstreamCalls = new ArrayList<>();
        for (UpstreamRecordingPort.UpstreamCall rec : upstream.calls) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("firstUpstreamEventMs", rec.firstEventNanos == 0 ? null
                    : round3((rec.firstEventNanos - rec.startNanos) / 1_000_000.0));
            c.put("firstReasoningMs", rec.firstReasoningNanos == 0 ? null
                    : round3((rec.firstReasoningNanos - rec.startNanos) / 1_000_000.0));
            c.put("firstContentDeltaMs", rec.firstDeltaNanos == 0 ? null
                    : round3((rec.firstDeltaNanos - rec.startNanos) / 1_000_000.0));
            c.put("reasoningEvents", rec.reasoningEvents);
            c.put("deltaEvents", rec.deltaEvents);
            c.put("totalMs", rec.endNanos == 0 ? null : round3((rec.endNanos - rec.startNanos) / 1_000_000.0));
            c.put("error", rec.error);
            upstreamCalls.add(c);
        }
        row.put("upstreamCalls", upstreamCalls);
        // 服务边界首帧「内容」DELTA 事件时间：跳过服务预置的提示帧（「正在生成…」「正在修正…」），
        // 与模型首分片 firstTokenMs 对照（合并器首帧在首分片到达时即触发，不额外等待时间窗）。
        double firstDeltaEventMs = -1;
        int hintDeltaEvents = 0;
        for (int i = 0; i < events.size(); i++) {
            GenerationEvent e = events.get(i);
            if (e.type() != GenerationEventType.DELTA) {
                continue;
            }
            String text = e.data() == null ? "" : String.valueOf(e.data().getOrDefault("text", ""));
            if (text.startsWith("正在")) {
                hintDeltaEvents++;
                continue;
            }
            if (firstDeltaEventMs < 0) {
                firstDeltaEventMs = round3((sink.nanos.get(i) - sink.startNanos) / 1_000_000.0);
            }
        }
        row.put("hintDeltaEvents", hintDeltaEvents);
        row.put("firstDeltaEventMs", firstDeltaEventMs < 0 ? null : firstDeltaEventMs);
        return row;
    }

    /** 采集服务边界事件及到达时间（纳秒），用于测算首帧 DELTA 下发延迟。 */
    static final class EventCollector implements java.util.function.Consumer<GenerationEvent> {
        final List<GenerationEvent> events = new ArrayList<>();
        final List<Long> nanos = new ArrayList<>();
        long startNanos;

        @Override
        public void accept(GenerationEvent event) {
            events.add(event);
            nanos.add(System.nanoTime());
        }
    }

    private static long countOf(List<GenerationEvent> events, GenerationEventType type) {
        return events.stream().filter(e -> e.type() == type).count();
    }

    private static void sleepNanos(long nanos) {
        long end = System.nanoTime() + nanos;
        while (System.nanoTime() < end) {
            try {
                long left = end - System.nanoTime();
                if (left <= 0) {
                    break;
                }
                Thread.sleep(Math.max(1L, left / 1_000_000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    // ------------------------------------------------------------------ recording model port

    /**
     * 上游流式事件观测端口：包在 WorkAiModelGatewayAdapter 外层，记录 reasoning / delta 首事件时间，
     * 再原样透传给生产适配器（不改变生产行为，仅给压测补充 «上游首个 token 事件» 口径）。
     */
    static final class UpstreamRecordingPort implements ModelGatewayInvocationPort {
        final ModelGatewayInvocationPort delegate;
        final List<UpstreamCall> calls = new ArrayList<>();

        UpstreamRecordingPort(ModelGatewayInvocationPort delegate) {
            this.delegate = delegate;
        }

        @Override
        public InvocationResult invoke(InvocationRequest request) {
            return delegate.invoke(request);
        }

        @Override
        public InvocationResult invoke(InvocationRequest request, StreamListener listener) {
            UpstreamCall rec = new UpstreamCall();
            rec.startNanos = System.nanoTime();
            ModelGatewayInvocationPort.StreamListener wrapped = new ModelGatewayInvocationPort.StreamListener() {
                @Override
                public void onEvent(StreamEvent event) {
                    if (event != null) {
                        long now = System.nanoTime();
                        boolean relevant = false;
                        if ("reasoning".equals(event.type())) {
                            rec.reasoningEvents++;
                            if (rec.firstReasoningNanos == 0) {
                                rec.firstReasoningNanos = now;
                            }
                            relevant = true;
                        } else if ("delta".equals(event.type())) {
                            rec.deltaEvents++;
                            if (rec.firstDeltaNanos == 0) {
                                rec.firstDeltaNanos = now;
                            }
                            relevant = true;
                        }
                        if (relevant && rec.firstEventNanos == 0) {
                            rec.firstEventNanos = now;
                        }
                    }
                    if (listener != null) {
                        listener.onEvent(event);
                    }
                }

                @Override
                public boolean cancelled() {
                    return listener != null && listener.cancelled();
                }
            };
            try {
                return delegate.invoke(request, wrapped);
            } catch (RuntimeException e) {
                rec.error = e.getClass().getSimpleName() + ":" + e.getMessage();
                throw e;
            } finally {
                rec.endNanos = System.nanoTime();
                calls.add(rec);
            }
        }

        @Override
        public List<String> rankEndpoints(List<InvocationRequest> candidates) {
            return delegate.rankEndpoints(candidates);
        }

        @Override
        public void reportEndpointHealth(String endpointCode, boolean success) {
            delegate.reportEndpointHealth(endpointCode, success);
        }

        static final class UpstreamCall {
            long startNanos;
            long firstEventNanos;
            long firstReasoningNanos;
            long firstDeltaNanos;
            long endNanos;
            int reasoningEvents;
            int deltaEvents;
            String error;
        }
    }

    static final class RecordingModelPort implements StudioGenerationModelPort {
        final StudioGenerationModelPort delegate;
        final List<CallRecord> records = new ArrayList<>();
        Runnable onFirstFragment;

        RecordingModelPort(StudioGenerationModelPort delegate, Runnable onFirstFragment) {
            this.delegate = delegate;
            this.onFirstFragment = onFirstFragment;
        }

        @Override
        public GenerateResult generate(GenerateRequest request) {
            CallRecord rec = new CallRecord();
            long start = System.nanoTime();
            rec.startNanos = start;
            RecordingModelPort outer = this;
            GenerateRequest wrapped = new GenerateRequest(
                    request.runId(), request.tenantId(), request.intent(), request.modelKey(),
                    request.systemPrompt(), request.userPrompt(), request.maxOutputTokens(),
                    request.temperature(),
                    fragment -> {
                        long now = System.nanoTime();
                        if (rec.firstDeltaNanos == 0L) {
                            rec.firstDeltaNanos = now;
                        }
                        rec.lastDeltaNanos = now;
                        if (fragment != null) {
                            rec.rawFragments++;
                            rec.rawChars += fragment.length();
                        }
                        Runnable hook = outer.onFirstFragment;
                        if (hook != null && rec.firstDeltaNanos == now) {
                            hook.run();
                        }
                        if (request.onDelta() != null) {
                            request.onDelta().accept(fragment);
                        }
                    },
                    request.cancelToken());
            try {
                GenerateResult result = delegate.generate(wrapped);
                rec.endNanos = System.nanoTime();
                if (result != null) {
                    rec.promptTokens = result.promptTokens();
                    rec.completionTokens = result.completionTokens();
                    rec.finishReason = result.finishReason();
                }
                return result;
            } catch (RuntimeException e) {
                rec.endNanos = System.nanoTime();
                rec.error = e.getClass().getSimpleName() + ":" + e.getMessage();
                throw e;
            } finally {
                records.add(rec);
            }
        }

        static final class CallRecord {
            long startNanos;
            long firstDeltaNanos;
            long lastDeltaNanos;
            long endNanos;
            int rawFragments;
            int rawChars;
            int promptTokens;
            int completionTokens;
            String finishReason;
            String error;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static SysModelEndpoint endpoint(String code, String model, String capabilities, int priority, String baseUrl) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(16L);
        e.setTenantId("000000");
        e.setCode(code);
        e.setProvider("aliyun-dashscope");
        e.setModel(model);
        e.setCapabilities(capabilities);
        e.setPriority(priority);
        e.setWeight(100);
        e.setStatus("ACTIVE");
        e.setApiKeyRef("env://WORKAI_AI_API_KEY");
        e.setBaseUrl(baseUrl);
        e.setQuotaTokens(2_000_000);
        e.setCostPer1k(new BigDecimal("0.01"));
        e.setDataRegion("CN");
        return e;
    }

    @SuppressWarnings("unchecked")
    private static <T> T mapperProxy(Class<T> type, AtomicReference<List<SysModelEndpoint>> endpointRef) {
        InvocationHandler handler = (proxy, method, args) -> {
            String n = method.getName();
            if ("selectList".equals(n)) {
                return new ArrayList<>(endpointRef.get());
            }
            if ("insert".equals(n) || "updateById".equals(n)) {
                return 1;
            }
            if ("selectCount".equals(n)) {
                return 0L;
            }
            if ("toString".equals(n)) {
                return "SysModelEndpointMapperProxy";
            }
            if ("hashCode".equals(n)) {
                return System.identityHashCode(proxy);
            }
            if ("equals".equals(n)) {
                return proxy == args[0];
            }
            Class<?> rt = method.getReturnType();
            if (rt == boolean.class) return false;
            if (rt == int.class) return 0;
            if (rt == long.class) return 0L;
            if (rt == double.class) return 0d;
            if (rt.isPrimitive()) return 0;
            return null;
        };
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    private static void putLatency(Map<String, Object> target, long[] samplesNanos, double divisor) {
        putLatency(target, samplesNanos, divisor, null);
    }

    private static void putLatency(Map<String, Object> target, long[] samplesNanos, double divisor, String prefix) {
        double[] ms = new double[samplesNanos.length];
        for (int i = 0; i < samplesNanos.length; i++) {
            ms[i] = samplesNanos[i] / divisor;
        }
        Arrays.sort(ms);
        String p = prefix == null ? "" : prefix + ".";
        target.put(p + "p50Ms", round3(percentile(ms, 0.50)));
        target.put(p + "p95Ms", round3(percentile(ms, 0.95)));
        target.put(p + "p99Ms", round3(percentile(ms, 0.99)));
        target.put(p + "maxMs", round3(ms.length == 0 ? 0 : ms[ms.length - 1]));
    }

    /** nearest-rank 百分位（与 Python/JS 侧一致：取升序第 ceil(p*n)-1 个）。 */
    static double percentile(double[] sortedAsc, double p) {
        if (sortedAsc.length == 0) {
            return 0;
        }
        int rank = (int) Math.ceil(p * sortedAsc.length);
        int idx = Math.max(0, Math.min(sortedAsc.length - 1, rank - 1));
        return sortedAsc[idx];
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private static String envOr(String name, String fallback) {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    private static void write(Map<String, Object> data, String path) throws Exception {
        Path target = Path.of(path);
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        Files.writeString(target, M.writerWithDefaultPrettyPrinter().writeValueAsString(data) + "\n",
                StandardCharsets.UTF_8);
    }
}
