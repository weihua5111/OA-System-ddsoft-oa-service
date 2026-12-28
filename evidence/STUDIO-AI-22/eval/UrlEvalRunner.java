import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.ai.generation.StrictGenerationValidatorAdapter;
import org.flowengine.studio.application.ai.url.PlaywrightUrlCaptureClient;
import org.flowengine.studio.application.ai.url.StudioAiUrlApplicationService;
import org.flowengine.studio.application.ai.url.UrlDomSirBuilder;
import org.flowengine.studio.application.ai.url.UrlException;
import org.flowengine.studio.application.ai.url.UrlPolicyService;
import org.flowengine.studio.application.ai.url.UrlRunCommand;
import org.flowengine.studio.application.ai.url.UrlRunRegistry;
import org.flowengine.studio.application.ai.url.UrlRunResult;
import org.flowengine.studio.application.ai.url.UrlSecurityPolicy;
import org.flowengine.studio.application.ai.url.UrlSettings;
import org.flowengine.studio.application.ai.url.UrlVlmEnricher;
import org.flowengine.studio.application.ai.validation.StudioAiOutputValidator;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewHtmlBuilder;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewTokenStore;
import org.flowengine.studio.application.ai.vision.render.Java2DPreviewRenderer;
import org.flowengine.studio.application.ai.vision.render.PlaywrightDraftRenderer;
import org.flowengine.studio.application.ai.vision.sir.ModelGatewayVisionClient;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.integration.WorkAiModelGatewayAdapter;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.service.impl.ModelGatewayActionService;
import org.flowengine.workai.infrastructure.ai.OpenAiCompatibleLlmGateway;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRateLimiter;
import org.flowengine.workai.infrastructure.ai.gateway.GatewayRetryExecutor;
import org.flowengine.workai.infrastructure.ai.gateway.LlmProtocolRegistry;
import org.flowengine.workai.infrastructure.ai.gateway.OpenAiCompatibleProtocol;
import org.flowengine.workai.infrastructure.ai.gateway.ResilientModelClient;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.OutputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 20261227-chenweihua（STUDIO-AI-22）真实 URL 抓取与网页复刻评测 runner。
 *
 * <p>放在 evidence 目录，不进入仓库测试集；形态对齐 STUDIO-AI-21 的 VisionEvalRunner：
 * <ul>
 *   <li>真实 ModelGatewayActionService + WorkAiModelGatewayAdapter + OpenAiCompatibleLlmGateway +
 *       ModelGatewayVisionClient（VISION 能力位），仅挂载 ACTIVE 端点
 *       {@code vision-primary-deepseek-v4.1-flash-1214}（不激活 GRAY 的 qwen 备用端点）；</li>
 *   <li>密钥只从环境变量 WORKAI_AI_API_KEY 解析（经 env:// 引用），绝不打印或落盘；</li>
 *   <li>真实 {@link PlaywrightUrlCaptureClient}（独立 node 子进程 + 本机 ms-playwright Chromium）抓取公网页面；</li>
 *   <li>JDK 内置 HttpServer 提供一次性预览页 {@code /studio/ai/vision/preview/{token}}，
 *       真实 Playwright（ddsoft-oa-web/scripts/studio/render-draft-preview.mjs）截图做视觉 diff；</li>
 *   <li>样本取自 spec/studio/visual-samples/index.json 中 kind=url 的样本（当前 8 个，少于验收要求的 10 个，如实记录缺口）；</li>
 *   <li>逐样本写 SIR / UI Document / 最终渲染 PNG 与指标 JSON，输出 eval-results.json；不改阈值、不剔样本。</li>
 * </ul>
 */
public class UrlEvalRunner {

    private static final ObjectMapper M = new ObjectMapper();
    private static final ObjectMapper PRETTY = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    private static final String BASE_URL = "https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1";
    private static final String TENANT = "000000";
    private static final Long USER_ID = 1L;
    private static final int REQUIRED_URL_SAMPLES = 10;

    private static final String EVIDENCE_DIR = "D:\\dev\\ddsoft-oa-service\\evidence\\STUDIO-AI-22";
    private static final String SAMPLES_DIR = "D:\\dev\\ddsoft-oa-service\\spec\\studio\\visual-samples";
    private static final String PLAYWRIGHT_SCRIPT = "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\render-draft-preview.mjs";
    private static final String CAPTURE_SCRIPT = "D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs";

    public static void main(String[] args) {
        String apiKey = System.getenv("WORKAI_AI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            log("status=BLOCKED reason=WORKAI_AI_API_KEY_MISSING");
            System.exit(2);
            return;
        }
        log("status=START keyPresent=true (key value never printed or written)");

        List<String> requested = new ArrayList<>();
        boolean multiViewport = true;
        boolean vlmEnabled = true;
        // 20261227-chenweihua STOP-STUDIO-AI-22 R1：支持把评测输出写到指定目录/文件名（保留既有 eval-results.json 证据）
        String outDirArg = EVIDENCE_DIR;
        String outFileName = "eval-results.json";
        for (String arg : args) {
            if ("--no-multiviewport".equals(arg)) {
                multiViewport = false;
            } else if ("--no-vlm".equals(arg)) {
                vlmEnabled = false;
            } else if (arg.startsWith("--out-dir=")) {
                outDirArg = arg.substring("--out-dir=".length());
            } else if (arg.startsWith("--out-name=")) {
                outFileName = arg.substring("--out-name=".length());
            } else if (!arg.startsWith("--")) {
                for (String id : arg.split(",")) {
                    if (!id.isBlank()) {
                        requested.add(id.trim());
                    }
                }
            }
        }

        Path outRoot = Path.of(outDirArg);
        Path evalRoot = outRoot.resolve("eval");
        Path sirDir = evalRoot.resolve("sir");
        Path docDir = evalRoot.resolve("document");
        Path renderDir = evalRoot.resolve("render");
        try {
            Files.createDirectories(sirDir);
            Files.createDirectories(docDir);
            Files.createDirectories(renderDir);
        } catch (Exception e) {
            log("status=ABORTED reason=prepare_dirs_failed error=" + safe(e));
            System.exit(3);
            return;
        }

        HttpServer previewServer = null;
        try {
            final AtomicReference<DraftPreviewService> previewRef = new AtomicReference<>();
            previewServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            previewServer.createContext("/", exchange -> {
                try {
                    handlePreview(exchange, previewRef.get());
                } catch (Throwable t) {
                    send(exchange, 500, "text/plain; charset=utf-8", "preview error");
                }
            });
            previewServer.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(2));
            previewServer.start();
            int port = previewServer.getAddress().getPort();
            String previewBaseUrl = "http://127.0.0.1:" + port;

            // ---------------- URL 抓取与复刻配置（默认安全值；不放开内网/不改阈值） ----------------
            UrlSettings urlSettings = new UrlSettings();
            urlSettings.setEnabled(true);
            urlSettings.setDisabledTenants("");
            urlSettings.setAllowedDomains("");
            urlSettings.setInternalAllowlist("");
            urlSettings.setBlockPrivateNetworks(true);
            urlSettings.setAllowedPorts("80,443");
            urlSettings.setMaxRedirects(5);
            urlSettings.setTimeoutMs(30_000L);
            urlSettings.setCaptureProcessTimeoutMs(120_000L);
            urlSettings.setMaxResponseBytes(10L * 1024 * 1024);
            urlSettings.setMaxTotalBytes(96L * 1024 * 1024);
            urlSettings.setMaxSubresourceRequests(300);
            urlSettings.setMaxConcurrentCaptures(2);
            urlSettings.setMaxElements(400);
            urlSettings.setRobotsEnabled(true);
            urlSettings.setLocale("en-US");
            urlSettings.setSettleMs(700L);
            urlSettings.setNetworkIdleMs(12_000L);
            urlSettings.setCaptureScript(CAPTURE_SCRIPT);
            urlSettings.setNodeCommand("node");
            urlSettings.setVlmEnrichEnabled(vlmEnabled);
            urlSettings.setVlmMaxTokens(2048);
            urlSettings.setDiffMaxRounds(3);
            urlSettings.setDiffSsimThreshold(0.85d);
            urlSettings.setDiffMinDelta(0.002d);

            // ---------------- 视觉渲染/diff 配置（与 AI-21 同口径；URL 阈值 0.85） ----------------
            VisionSettings visionSettings = new VisionSettings();
            visionSettings.setPreviewBaseUrl(previewBaseUrl);
            visionSettings.setPreviewTokenTtlMs(120_000L);
            visionSettings.setPlaywrightScript(PLAYWRIGHT_SCRIPT);
            visionSettings.setNodeCommand("node");
            visionSettings.setRenderTimeoutMs(60_000L);
            visionSettings.setRenderJavaFallback(true);
            visionSettings.setChunkHeight(900);
            visionSettings.setChunkMinHeight(260);
            visionSettings.setVlmMaxTokens(8192);
            visionSettings.setVlmTimeoutMs(150_000L);
            visionSettings.setTextAuditEnabled(false);
            visionSettings.setOcrCommand("");
            visionSettings.setDiffMaxRounds(3);
            visionSettings.setDiffSsimThreshold(0.85d);
            visionSettings.setDiffMinDelta(0.002d);

            InMemoryGenerationRepository generationRepository = new InMemoryGenerationRepository();
            DraftPreviewTokenStore tokenStore = new DraftPreviewTokenStore();
            DraftPreviewService previewService = new DraftPreviewService(tokenStore, new DraftPreviewHtmlBuilder(),
                    new PlaywrightDraftRenderer(visionSettings), new Java2DPreviewRenderer(), visionSettings);
            previewRef.set(previewService);

            JsonNode index = M.readTree(Files.readString(Path.of(SAMPLES_DIR, "index.json"), StandardCharsets.UTF_8));
            Map<String, JsonNode> sampleById = new LinkedHashMap<>();
            List<String> allUrlSamples = new ArrayList<>();
            for (JsonNode sample : index.path("samples")) {
                if ("url".equals(sample.path("kind").asText())) {
                    allUrlSamples.add(sample.path("id").asText());
                    sampleById.put(sample.path("id").asText(), sample);
                }
            }
            if (requested.isEmpty()) {
                requested.addAll(allUrlSamples);
            }

            LoginUser user = new LoginUser();
            user.setUserId(1L);
            user.setTenantId(TENANT);
            // 与 AI-21 VisionEvalRunner 一致：ModelGatewayActionService require("portal:layout:query") 校验调用方权限
            user.setMenuPermission(Set.of("portal:layout:query", "system:config:edit",
                    "studio:template:save", "studio:template:list"));

            WorkAiGatewayProperties props = new WorkAiGatewayProperties();
            OpenAiCompatibleProtocol protocol = new OpenAiCompatibleProtocol(props);
            LlmProtocolRegistry registry = new LlmProtocolRegistry(List.of(protocol));
            GatewayRateLimiter rateLimiter = new GatewayRateLimiter(props);
            GatewayRetryExecutor retryExecutor = GatewayRetryExecutor.from(props);
            ResilientModelClient client = new ResilientModelClient(registry, rateLimiter, retryExecutor);
            OpenAiCompatibleLlmGateway gateway = new OpenAiCompatibleLlmGateway(client, props);
            WorkAiModelGatewayAdapter adapter = new WorkAiModelGatewayAdapter(gateway);

            // 仅挂载 DB 中 ACTIVE 的视觉主端点；GRAY 的 vision-backup-qwen3.8-flash 不激活
            SysModelEndpoint visionDeepseek = endpoint(14L, "vision-primary-deepseek-v4.1-flash-1214",
                    "deepseek-v4.1-flash-1214", "[\"vision\"]", 200, BASE_URL);
            AtomicReference<List<SysModelEndpoint>> endpointRef = new AtomicReference<>(List.of(visionDeepseek));
            SysModelEndpointMapper endpointMapper = mapperProxy(SysModelEndpointMapper.class, "endpoint", endpointRef);
            SysModelUsageMapper usageMapper = mapperProxy(SysModelUsageMapper.class, "usage", endpointRef);
            ModelGatewayActionService actionService = new ModelGatewayActionService(endpointMapper, usageMapper, adapter);

            List<Map<String, Object>> results = new ArrayList<>();
            int runtimeFailures = 0;

            try (MockedStatic<LoginHelper> login = Mockito.mockStatic(LoginHelper.class);
                 MockedStatic<TenantHelper> tenant = Mockito.mockStatic(TenantHelper.class)) {
                login.when(LoginHelper::getLoginUser).thenReturn(user);
                login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
                login.when(LoginHelper::getUserId).thenReturn(1L);
                tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

                ModelGatewayVisionClient vlmPort = new ModelGatewayVisionClient(actionService, visionSettings);
                SirCatalogMapper catalogMapper = new SirCatalogMapper();
                UrlPolicyService policyService = new UrlPolicyService(urlSettings);
                UrlSecurityPolicy securityPolicy = new UrlSecurityPolicy(urlSettings);
                PlaywrightUrlCaptureClient capturePort = new PlaywrightUrlCaptureClient(urlSettings);
                UrlDomSirBuilder domSirBuilder = new UrlDomSirBuilder(catalogMapper);
                UrlVlmEnricher vlmEnricher = new UrlVlmEnricher(vlmPort, urlSettings);
                VisionDocumentCompiler compiler = new VisionDocumentCompiler(
                        new StrictGenerationValidatorAdapter(), StudioAiOutputValidator.defaultValidator());
                VisionDiffLoop diffLoop = new VisionDiffLoop();
                VisionFidelityEvaluator fidelityEvaluator = new VisionFidelityEvaluator();
                UrlRunRegistry runRegistry = new UrlRunRegistry();

                StudioAiUrlApplicationService service = new StudioAiUrlApplicationService(
                        urlSettings, policyService, securityPolicy, capturePort, domSirBuilder, vlmEnricher,
                        catalogMapper, compiler, diffLoop, previewService, fidelityEvaluator, runRegistry,
                        vlmPort, visionSettings);
                service.setGenerationRepository(generationRepository);

                for (String sampleId : requested) {
                    JsonNode sample = sampleById.get(sampleId);
                    if (sample == null) {
                        Map<String, Object> missing = new LinkedHashMap<>();
                        missing.put("sampleId", sampleId);
                        missing.put("status", "SAMPLE_NOT_FOUND");
                        results.add(missing);
                        runtimeFailures++;
                        log("sample=" + sampleId + " status=SAMPLE_NOT_FOUND");
                        continue;
                    }
                    Map<String, Object> sampleResult = runSample(service, generationRepository, sample,
                            sirDir, docDir, renderDir, multiViewport);
                    results.add(sampleResult);
                    String status = String.valueOf(sampleResult.get("status"));
                    if (!"SUCCEEDED".equals(status)) {
                        runtimeFailures++;
                    }
                }
            }

            Map<String, Object> aggregate = aggregate(results, allUrlSamples.size());
            Map<String, Object> output = new LinkedHashMap<>();
            output.put("schemaVersion", "studio.ai.url.eval/v1");
            output.put("taskId", "STUDIO-AI-22");
            output.put("stage", "STUDIO-AI-22");
            output.put("generatedAt", OffsetDateTime.now().toString());
            output.put("generator", "evidence/STUDIO-AI-22/eval/UrlEvalRunner.java");
            Map<String, Object> gatewayInfo = new LinkedHashMap<>();
            gatewayInfo.put("capability", "vision");
            gatewayInfo.put("endpointCode", "vision-primary-deepseek-v4.1-flash-1214");
            gatewayInfo.put("model", "deepseek-v4.1-flash-1214");
            gatewayInfo.put("baseUrl", BASE_URL);
            gatewayInfo.put("apiKeyRef", "env://WORKAI_AI_API_KEY");
            gatewayInfo.put("endpointStatus", "ACTIVE");
            gatewayInfo.put("backupEndpointActivated", false);
            gatewayInfo.put("backupNote", "vision-backup-qwen3.8-flash 在 DB 中为 GRAY，本次评测不激活；主备切换由单测覆盖");
            gatewayInfo.put("note", "VLM 仅用于未解析 canvas/svg 图表的类型/标题/系列补充与页面语义（只读经 AI-07 网关 VISION 能力位）；DOM_ONLY 降级时 mode=DOM_ONLY 且 degraded=true");
            output.put("gateway", gatewayInfo);
            Map<String, Object> captureInfo = new LinkedHashMap<>();
            captureInfo.put("engine", "node subprocess (scripts/studio/url-capture.mjs) + ms-playwright Chromium");
            captureInfo.put("script", CAPTURE_SCRIPT);
            captureInfo.put("readOnlyGetOnly", true);
            captureInfo.put("robotsRespected", true);
            captureInfo.put("noCredentialFill", true);
            captureInfo.put("noExternalHotlink", true);
            captureInfo.put("ssrfPrivateBlocked", true);
            captureInfo.put("internalAllowlistConfigured", false);
            captureInfo.put("allowedPorts", "80,443");
            captureInfo.put("maxRedirects", 5);
            captureInfo.put("timeoutMs", 30_000);
            captureInfo.put("maxResponseBytes", 10_485_760);
            captureInfo.put("maxTotalBytes", 100_663_296);
            captureInfo.put("maxConcurrentCaptures", 2);
            captureInfo.put("maxElements", 400);
            captureInfo.put("viewports", List.of("1440x900", "768x900", "390x900"));
            captureInfo.put("vlmEnrichEnabled", vlmEnabled);
            output.put("capture", captureInfo);
            Map<String, Object> renderInfo = new LinkedHashMap<>();
            renderInfo.put("mode", "backend-playwright");
            renderInfo.put("script", PLAYWRIGHT_SCRIPT);
            renderInfo.put("viewport", "1440x900@1x");
            renderInfo.put("reference", "captured desktop 1440x900 screenshot (URL worker)");
            renderInfo.put("animationsDisabled", true);
            renderInfo.put("multiViewportRequested", multiViewport);
            renderInfo.put("javaFallbackEnabled", true);
            renderInfo.put("diffMaxRounds", 3);
            renderInfo.put("diffSsimThreshold", 0.85);
            output.put("render", renderInfo);
            Map<String, Object> sampleSet = new LinkedHashMap<>();
            sampleSet.put("availableUrlSamples", allUrlSamples.size());
            sampleSet.put("allUrlSampleIds", allUrlSamples);
            sampleSet.put("requiredUrlSamples", REQUIRED_URL_SAMPLES);
            sampleSet.put("gap", Math.max(0, REQUIRED_URL_SAMPLES - allUrlSamples.size()));
            sampleSet.put("note", allUrlSamples.size() < REQUIRED_URL_SAMPLES
                    ? "AI-24 spec/studio/visual-samples/index.json 当前仅登记 " + allUrlSamples.size()
                    + " 个 kind=url 样本，少于 STUDIO-AI-22 验收要求的 10 个；本次用全部可用样本真实评测，不伪造样本、不改阈值"
                    : "样本数满足要求");
            output.put("sampleSet", sampleSet);
            output.put("samplesRequested", requested);
            output.put("results", results);
            output.put("aggregate", aggregate);
            Map<String, Object> thresholds = new LinkedHashMap<>();
            thresholds.put("url", thresholdsMap("url"));
            thresholds.put("note", "阈值来自 VisionFidelityEvaluator.Thresholds.forKind(\"url\")，与 spec/studio/vision-protocol/v1.json#fidelity.thresholds.url 一致，未放宽");
            output.put("thresholds", thresholds);
            output.put("metricDefinitions", metricDefinitions());
            List<String> limitations = new ArrayList<>();
            if (allUrlSamples.size() < REQUIRED_URL_SAMPLES) {
                limitations.add("样本缺口：index.json 仅 " + allUrlSamples.size() + " 个 kind=url 样本，验收要求 10 个（缺 "
                        + (REQUIRED_URL_SAMPLES - allUrlSamples.size()) + " 个），未自行新增样本");
            }
            limitations.add("R1 已对齐 URL 期望词表：新增 sidebar/toc、sidebar/nav、code-block、biz-calendar/calendar 别名，"
                    + "chart(canvas)/chart(canvas/svg) 等渲染载体限定按泛 chart 命中；真实图表类型限定（line/bar/pie 等）仍要求精确命中，阈值未放宽");
            limitations.add("样本 expectedChartTypes 均为空数组；若页面实际识别出 chart 节点（如 bootstrap 的真实 Chart.js 图表），"
                    + "chartRecognition 按现有 F1 口径为 0.0；未改指标口径");
            limitations.add("部分 live 页面物理缺失期望内容（antd 无 tabs；httpbin 无原生 select；bootstrap 无 stats-row 与 Overview/Weekly/Monthly 文本；"
                    + "element-plus 无 'Basic usage'；playwright 无 'Documentation'），对应指标上限受页面实际内容限制，未修改期望清单");
            limitations.add("真实外网页面内容随时间变化/加载超时（AI-24 记录 element-plus 两样本 loadTimedOut=true）可能影响抓取与 SSIM");
            output.put("limitations", limitations);

            Path outFile = outRoot.resolve(outFileName);
            PRETTY.writeValue(outFile.toFile(), output);

            log("status=SUMMARY samples=" + results.size() + " runtimeFailures=" + runtimeFailures
                    + " succeeded=" + aggregate.get("succeeded")
                    + " allPass=" + aggregate.get("allPassCount")
                    + " belowThreshold=" + aggregate.get("belowThresholdSamples")
                    + " degraded=" + aggregate.get("degradedCount"));

            if (runtimeFailures == 0) {
                log("status=COMPLETED output=" + outFile.toAbsolutePath());
                System.exit(0);
            } else {
                log("status=COMPLETED_WITH_RUNTIME_FAILURES failures=" + runtimeFailures);
                System.exit(1);
            }
        } catch (Throwable t) {
            log("status=ABORTED error=" + safe(t));
            System.exit(4);
        } finally {
            if (previewServer != null) {
                previewServer.stop(0);
            }
        }
    }

    private static Map<String, Object> runSample(StudioAiUrlApplicationService service,
                                                 InMemoryGenerationRepository generationRepository,
                                                 JsonNode sample,
                                                 Path sirDir, Path docDir, Path renderDir,
                                                 boolean multiViewport) {
        String sampleId = sample.path("id").asText();
        String kind = sample.path("kind").asText("url");
        String archetype = sample.path("archetype").asText("");
        String sourceUrl = sample.path("sourceUrl").asText("");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sampleId", sampleId);
        out.put("name", sample.path("name").asText(""));
        out.put("kind", kind);
        out.put("archetype", archetype);
        out.put("sourceUrl", sourceUrl);
        out.put("fixtureRef", sample.path("fixtureRef").asText(""));
        out.put("thresholds", thresholdsMap(kind));
        try {
            VisionFidelityEvaluator.ExpectedSpec expected = new VisionFidelityEvaluator.ExpectedSpec(
                    sampleId, kind,
                    stringList(sample.path("expectedComponents")),
                    stringList(sample.path("expectedTexts")),
                    stringList(sample.path("expectedChartTypes")));
            String instruction = sample.hasNonNull("instruction") ? sample.get("instruction").asText() : null;
            UrlRunCommand command = new UrlRunCommand(TENANT, USER_ID, false, null, null, sourceUrl,
                    instruction, true, multiViewport, expected, "eval-" + sampleId, null);

            long started = System.currentTimeMillis();
            UrlRunResult result = service.run(command);
            long wallMs = System.currentTimeMillis() - started;

            out.put("status", result.status());
            out.put("runId", result.runId());
            out.put("requestedUrl", result.requestedUrl());
            out.put("finalUrl", result.finalUrl());
            out.put("modelKey", result.modelKey());
            out.put("endpoint", result.endpoint());
            out.put("model", result.model());
            out.put("mode", result.mode());
            out.put("degraded", result.degraded());
            out.put("latencyMs", result.latencyMs());
            out.put("wallMs", wallMs);
            out.put("nodeCount", result.nodes().size());
            out.put("compileRepairRounds", result.compileRepairRounds());
            out.put("compileRepaired", result.compileRepaired());
            out.put("metrics", fidelityMap(result.fidelity()));
            out.put("judge", result.fidelityJudge());
            out.put("diff", diffMap(result.diffOutcome()));
            out.put("multiViewport", result.multiViewport());
            out.put("perception", result.perceptionSummary());
            out.put("usage", result.usage());
            out.put("mapping", mappingMap(result.mapping()));

            Map<String, Object> artifacts = new LinkedHashMap<>();
            Path sirFile = sirDir.resolve(sampleId + ".sir.json");
            PRETTY.writeValue(sirFile.toFile(), result.sir());
            artifacts.put("sir", relative(sirFile));
            Path docFile = docDir.resolve(sampleId + ".document.json");
            PRETTY.writeValue(docFile.toFile(), result.compiledDocument());
            artifacts.put("document", relative(docFile));
            if (result.diffOutcome() != null && result.diffOutcome().finalPng() != null
                    && result.diffOutcome().finalPng().length > 0) {
                String method = result.diffOutcome().lastRender() == null
                        ? "unknown" : result.diffOutcome().lastRender().method();
                Path renderFile = renderDir.resolve(sampleId + "-desktop-" + method + ".png");
                Files.write(renderFile, result.diffOutcome().finalPng());
                artifacts.put("renderDesktop", relative(renderFile));
            }
            out.put("artifacts", artifacts);

            StudioAiGeneration run = generationRepository.selectByRunId(result.runId());
            out.put("runRecord", runRecordMap(run));

            @SuppressWarnings("unchecked")
            Map<String, Object> judge = (Map<String, Object>) result.fidelityJudge();
            boolean allPass = Boolean.TRUE.equals(judge == null ? null : judge.get("allPass"));
            out.put("allPass", allPass);
            List<String> failedChecks = new ArrayList<>();
            if (judge != null && judge.get("checks") instanceof Map<?, ?> checks) {
                for (Map.Entry<?, ?> entry : checks.entrySet()) {
                    if (entry.getValue() instanceof Map<?, ?> check
                            && !Boolean.TRUE.equals(check.get("pass"))) {
                        failedChecks.add(String.valueOf(entry.getKey()));
                    }
                }
            }
            out.put("failedChecks", failedChecks);

            log("sample=" + sampleId + " status=SUCCEEDED finalUrl=" + result.finalUrl()
                    + " mode=" + result.mode() + " degraded=" + result.degraded()
                    + " modelKey=" + result.modelKey()
                    + " nodes=" + result.nodes().size()
                    + " componentMappingCoverage=" + result.fidelity().componentMappingCoverage()
                    + " expectedComponents=" + result.fidelity().expectedComponentMatched()
                    + "/" + result.fidelity().expectedComponentCount()
                    + " sirMappingCoverage=" + result.fidelity().sirMappingCoverage()
                    + " textAccuracy=" + result.fidelity().textAccuracy()
                    + " chartRecognition=" + result.fidelity().chartRecognition()
                    + " blockStructure=" + result.fidelity().blockStructureConsistency()
                    + " ssim=" + result.fidelity().ssim()
                    + " rounds=" + result.fidelity().diffRounds()
                    + " converged=" + result.fidelity().converged()
                    + " renderMethod=" + result.fidelity().renderMethod()
                    + " allPass=" + allPass + " failedChecks=" + failedChecks
                    + " latencyMs=" + result.latencyMs());
            return out;
        } catch (UrlException e) {
            out.put("status", "FAILED");
            out.put("errorCode", e.code());
            out.put("errorMessage", safeText(e.getMessage()));
            out.put("allPass", false);
            log("sample=" + sampleId + " status=FAILED errorCode=" + e.code()
                    + " error=" + safeText(e.getMessage()));
            return out;
        } catch (Throwable t) {
            out.put("status", "ERROR");
            out.put("errorMessage", safe(t));
            out.put("allPass", false);
            log("sample=" + sampleId + " status=ERROR error=" + safe(t));
            return out;
        }
    }

    private static void handlePreview(HttpExchange exchange, DraftPreviewService previewService) {
        try {
            String path = exchange.getRequestURI().getPath();
            String prefix = "/studio/ai/vision/preview/";
            if (path != null && path.startsWith(prefix) && previewService != null) {
                String token = path.substring(prefix.length());
                DraftPreviewService.PageResponse page = previewService.serve(token);
                if (page.found()) {
                    exchange.getResponseHeaders().set("Content-Security-Policy",
                            "default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src 'none'");
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");
                    send(exchange, 200, "text/html; charset=utf-8", page.html());
                    return;
                }
            }
            send(exchange, 404, "text/plain; charset=utf-8", "not found");
        } finally {
            exchange.close();
        }
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) {
        try {
            byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        } catch (Exception ignored) {
            // 响应中断不影响主流程
        }
    }

    private static Map<String, Object> aggregate(List<Map<String, Object>> results, int availableUrlSamples) {
        Map<String, Object> agg = new LinkedHashMap<>();
        int total = results.size();
        int succeeded = 0;
        int allPassCount = 0;
        int playwrightRenders = 0;
        int java2dRenders = 0;
        int convergedCount = 0;
        int degradedCount = 0;
        int domPlusVlmCount = 0;
        int domOnlyCount = 0;
        List<String> below = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        List<Double> mappingCoverage = new ArrayList<>();
        List<Double> sirMappingCoverage = new ArrayList<>();
        int expectedComponentsTotal = 0;
        int expectedComponentsMatched = 0;
        int totalVlmCalls = 0;
        long totalPromptTokens = 0L;
        long totalCompletionTokens = 0L;
        List<Double> textAccuracy = new ArrayList<>();
        List<Double> chartRecognition = new ArrayList<>();
        List<Double> blockStructure = new ArrayList<>();
        List<Double> ssim = new ArrayList<>();
        List<Double> rounds = new ArrayList<>();
        Map<String, int[]> checkStats = new LinkedHashMap<>();

        for (Map<String, Object> r : results) {
            String sampleId = String.valueOf(r.get("sampleId"));
            if (!"SUCCEEDED".equals(r.get("status"))) {
                failed.add(sampleId);
                continue;
            }
            succeeded++;
            if (Boolean.TRUE.equals(r.get("allPass"))) {
                allPassCount++;
            } else {
                below.add(sampleId);
            }
            if (Boolean.TRUE.equals(r.get("degraded"))) {
                degradedCount++;
            }
            if ("DOM_PLUS_VLM".equals(r.get("mode"))) {
                domPlusVlmCount++;
            } else if ("DOM_ONLY".equals(r.get("mode"))) {
                domOnlyCount++;
            }
            if (r.get("metrics") instanceof Map<?, ?> m) {
                addNum(mappingCoverage, m.get("componentMappingCoverage"));
                addNum(sirMappingCoverage, m.get("sirMappingCoverage"));
                if (m.get("expectedComponentCount") instanceof Number n) {
                    expectedComponentsTotal += n.intValue();
                }
                if (m.get("expectedComponentMatched") instanceof Number n) {
                    expectedComponentsMatched += n.intValue();
                }
                addNum(textAccuracy, m.get("textAccuracy"));
                addNum(chartRecognition, m.get("chartRecognition"));
                addNum(blockStructure, m.get("blockStructureConsistency"));
                addNum(ssim, m.get("ssim"));
                addNum(rounds, m.get("diffRounds"));
                if (Boolean.TRUE.equals(m.get("converged"))) {
                    convergedCount++;
                }
                if ("playwright".equals(m.get("renderMethod"))) {
                    playwrightRenders++;
                } else if ("java2d-fallback".equals(m.get("renderMethod"))) {
                    java2dRenders++;
                }
            }
            if (r.get("usage") instanceof Map<?, ?> u) {
                if (u.get("vlmCalls") instanceof Number n) {
                    totalVlmCalls += n.intValue();
                }
                if (u.get("promptTokens") instanceof Number n) {
                    totalPromptTokens += n.longValue();
                }
                if (u.get("completionTokens") instanceof Number n) {
                    totalCompletionTokens += n.longValue();
                }
            }
            if (r.get("judge") instanceof Map<?, ?> judge && judge.get("checks") instanceof Map<?, ?> checks) {
                for (Map.Entry<?, ?> entry : checks.entrySet()) {
                    String name = String.valueOf(entry.getKey());
                    int[] stat = checkStats.computeIfAbsent(name, k -> new int[2]);
                    stat[1]++;
                    if (entry.getValue() instanceof Map<?, ?> check && Boolean.TRUE.equals(check.get("pass"))) {
                        stat[0]++;
                    }
                }
            }
        }

        agg.put("total", total);
        agg.put("succeeded", succeeded);
        agg.put("failedSamples", failed);
        agg.put("allPassCount", allPassCount);
        agg.put("belowThresholdSamples", below);
        agg.put("degradedCount", degradedCount);
        agg.put("domPlusVlmCount", domPlusVlmCount);
        agg.put("domOnlyCount", domOnlyCount);
        agg.put("meanComponentMappingCoverage", mean(mappingCoverage));
        agg.put("meanSirMappingCoverage", mean(sirMappingCoverage));
        agg.put("expectedComponentMatchedTotal", expectedComponentsMatched);
        agg.put("expectedComponentCountTotal", expectedComponentsTotal);
        agg.put("expectedComponentHitRate", expectedComponentsTotal == 0 ? null
                : Math.round((double) expectedComponentsMatched / expectedComponentsTotal * 10000d) / 10000d);
        agg.put("totalVlmCalls", totalVlmCalls);
        agg.put("totalPromptTokens", totalPromptTokens);
        agg.put("totalCompletionTokens", totalCompletionTokens);
        agg.put("meanTextAccuracy", mean(textAccuracy));
        agg.put("meanChartRecognition", mean(chartRecognition));
        agg.put("meanBlockStructureConsistency", mean(blockStructure));
        agg.put("meanSsim", mean(ssim));
        agg.put("meanDiffRounds", mean(rounds));
        agg.put("convergedCount", convergedCount);
        agg.put("playwrightRenderCount", playwrightRenders);
        agg.put("java2dFallbackCount", java2dRenders);
        agg.put("availableUrlSamples", availableUrlSamples);
        agg.put("requiredUrlSamples", REQUIRED_URL_SAMPLES);
        agg.put("sampleGap", Math.max(0, REQUIRED_URL_SAMPLES - availableUrlSamples));
        Map<String, Object> checkPass = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> e : checkStats.entrySet()) {
            Map<String, Object> stat = new LinkedHashMap<>();
            stat.put("passed", e.getValue()[0]);
            stat.put("total", e.getValue()[1]);
            checkPass.put(e.getKey(), stat);
        }
        agg.put("checkPassCounts", checkPass);
        return agg;
    }

    private static Map<String, Object> fidelityMap(VisionFidelityEvaluator.FidelityReport f) {
        if (f == null) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sampleId", f.sampleId());
        m.put("kind", f.kind());
        m.put("componentMappingCoverage", f.componentMappingCoverage());
        m.put("sirMappingCoverage", f.sirMappingCoverage());
        m.put("totalElements", f.totalElements());
        m.put("mappedElements", f.mappedElements());
        m.put("expectedComponentCount", f.expectedComponentCount());
        m.put("expectedComponentMatched", f.expectedComponentMatched());
        m.put("missingExpectedComponents", f.missingExpectedComponents());
        m.put("textAccuracy", f.textAccuracy());
        m.put("expectedTextCount", f.expectedTextCount());
        m.put("matchedTextCount", f.matchedTextCount());
        m.put("missingExpectedTexts", f.missingExpectedTexts());
        m.put("chartRecognition", f.chartRecognition());
        m.put("expectedChartTypes", f.expectedChartTypes());
        m.put("actualChartTypes", f.actualChartTypes());
        m.put("blockStructureConsistency", f.blockStructureConsistency());
        m.put("ssim", f.ssim());
        m.put("pixelDiffRatio", f.pixelDiffRatio());
        m.put("diffRounds", f.diffRounds());
        m.put("converged", f.converged());
        m.put("stopReason", f.stopReason());
        m.put("renderPlaywrightUsed", f.renderPlaywrightUsed());
        m.put("renderMethod", f.renderMethod());
        m.put("details", f.details());
        return m;
    }

    private static Map<String, Object> diffMap(VisionDiffLoop.DiffOutcome d) {
        if (d == null) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("initialSsim", d.initialSsim());
        m.put("finalSsim", d.finalSsim());
        m.put("rounds", d.rounds());
        m.put("converged", d.converged());
        m.put("stabilized", d.stabilized());
        m.put("stopReason", d.stopReason());
        List<Map<String, Object>> records = new ArrayList<>();
        for (VisionDiffLoop.RoundRecord r : d.roundRecords()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("round", r.round());
            item.put("ssim", r.ssim());
            item.put("delta", r.delta());
            item.put("pixelDiffRatio", r.pixelDiffRatio());
            item.put("patchedNodeIds", r.patchedNodeIds());
            item.put("accepted", r.accepted());
            item.put("renderMethod", r.renderMethod());
            item.put("worstTiles", r.worstTiles());
            records.add(item);
        }
        m.put("roundRecords", records);
        if (d.lastRender() != null) {
            m.put("renderMethod", d.lastRender().method());
            m.put("renderPlaywrightUsed", d.lastRender().playwrightUsed());
            m.put("renderOk", d.lastRender().ok());
            m.put("renderMetadata", d.lastRender().metadata());
        }
        return m;
    }

    private static Map<String, Object> mappingMap(SirCatalogMapper.MappingOutcome mapping) {
        if (mapping == null) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalElements", mapping.totalElements());
        m.put("mappedElements", mapping.mappedElements());
        m.put("mappingCoverage", mapping.mappingCoverage());
        m.put("typeCounts", mapping.typeCounts());
        m.put("truncatedTexts", mapping.truncatedTexts());
        List<Map<String, Object>> unmapped = new ArrayList<>();
        for (SirCatalogMapper.UnmappedElement u : mapping.unmapped()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("elementId", u.elementId());
            item.put("catalogType", u.catalogType());
            item.put("reason", u.reason());
            item.put("suggestion", u.suggestion());
            unmapped.add(item);
        }
        m.put("unmapped", unmapped);
        return m;
    }

    private static Map<String, Object> runRecordMap(StudioAiGeneration run) {
        if (run == null) {
            return null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("runId", run.getRunId());
        m.put("intent", run.getIntent());
        m.put("status", run.getStatus());
        m.put("referenceType", run.getReferenceType());
        m.put("referenceRef", run.getReferenceRef());
        m.put("modelKey", run.getModelKey());
        m.put("promptTokens", run.getPromptTokens());
        m.put("completionTokens", run.getCompletionTokens());
        m.put("latencyMs", run.getLatencyMs());
        m.put("repairCount", run.getRepairCount());
        m.put("errorCode", run.getErrorCode());
        m.put("requestSummary", parseOrNull(run.getRequestSummaryJson()));
        m.put("resultSummary", parseOrNull(run.getResultSummaryJson()));
        m.put("fidelity", parseOrNull(run.getFidelityJson()));
        boolean base64Free = true;
        boolean secretFree = true;
        for (String json : List.of(String.valueOf(run.getRequestSummaryJson()),
                String.valueOf(run.getResultSummaryJson()), String.valueOf(run.getFidelityJson()))) {
            String lower = json.toLowerCase();
            if (json.contains("data:image") || json.contains("base64") || json.contains("iVBOR")) {
                base64Free = false;
            }
            if (lower.contains("set-cookie") || lower.contains("authorization:") || lower.contains("bearer ")) {
                secretFree = false;
            }
        }
        m.put("base64Free", base64Free);
        m.put("secretFree", secretFree);
        return m;
    }

    private static Object parseOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return M.readTree(raw);
        } catch (Exception e) {
            return raw;
        }
    }

    private static Map<String, Object> thresholdsMap(String kind) {
        VisionFidelityEvaluator.Thresholds t = VisionFidelityEvaluator.Thresholds.forKind(kind);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("componentMappingCoverage", t.componentMappingCoverage());
        m.put("textAccuracy", t.textAccuracy());
        m.put("chartRecognition", t.chartRecognition());
        m.put("blockStructureConsistency", t.blockStructureConsistency());
        m.put("ssim", t.ssim());
        m.put("diffConvergence", t.diffConvergence());
        return m;
    }

    private static Map<String, Object> metricDefinitions() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("componentMappingCoverage",
                "夹具口径：生成的 UI Document 节点命中期望组件清单数 / 期望组件总数（期望组件按 raw 去重，"
                        + "page-shell→frame、header→pageHeader、row/stack/stats-row/legend→flex（按 name 区分）、"
                        + "grid(Ncol)→grid、two-column(split)→split、widget:biz-calendar→biz-calendar、chart(type)→chart(chartType)）；"
                        + "阈值不放宽");
        m.put("sirMappingCoverage", "诊断字段：映射成功到 Catalog 可生成类型的 SIR 元素数 / SIR 元素总数");
        m.put("expectedComponentCount", "期望组件总数（去重后）");
        m.put("expectedComponentMatched", "命中的期望组件数");
        m.put("textAccuracy", "期望文本召回率（归一化去空白后出现在 SIR/节点文本池，含嵌套 children 与 props 文本）");
        m.put("chartRecognition", "期望图表类型与识别图表类型的 F1");
        m.put("blockStructureConsistency",
                "tree-preorder-block-signature-lcs/v1：参考区块签名（期望组件序列中的布局区块级 token 首次出现去重序列）"
                        + "与生成区块签名（UI Document 树按 parentId 子节点 top,left,id 排序 DFS 前序的区块级 token 首次出现去重序列）"
                        + "的 LCS / 参考区块序列长度；区块级词表=page-shell/header/stats-row/legend/grid(Ncol)/two-column(split)/"
                        + "card/chart(type)/table/tabs/timeline/tree/steps/widget:biz-calendar");
        m.put("ssim", "抓取参考截图与最终渲染图灰度 SSIM（8×8 窗口；尺寸不一致先双线性缩放对齐并标注 scaled/scaleFactor）");
        m.put("diffConvergence", "finalSsim >= 阈值（URL 0.85）即视为收敛；判定要求 converged=true");
        m.put("interactiveElementMapping", "DOM 可交互元素被 SIR 映射为可映射 Catalog 节点的比例（写入 SIR.perception 与 run perception.dom）");
        return m;
    }

    private static SysModelEndpoint endpoint(long id, String code, String model, String capabilities,
                                             int priority, String baseUrl) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id);
        e.setTenantId(TENANT);
        e.setCode(code);
        e.setProvider("aliyun-dashscope");
        e.setModel(model);
        e.setCapabilities(capabilities);
        e.setPriority(priority);
        e.setWeight(100);
        e.setStatus("ACTIVE");
        e.setApiKeyRef("env://WORKAI_AI_API_KEY");
        e.setBaseUrl(baseUrl);
        e.setQuotaTokens(200000);
        e.setCostPer1k(new BigDecimal("0.01"));
        e.setDataRegion("CN");
        return e;
    }

    @SuppressWarnings("unchecked")
    private static <T> T mapperProxy(Class<T> type, String kind, AtomicReference<List<SysModelEndpoint>> endpointRef) {
        InvocationHandler handler = (proxy, method, args) -> {
            String n = method.getName();
            if ("selectList".equals(n)) {
                return "endpoint".equals(kind) ? new ArrayList<>(endpointRef.get()) : new ArrayList<>();
            }
            if ("insert".equals(n) || "updateById".equals(n)) {
                return 1;
            }
            if ("selectCount".equals(n)) {
                return 0L;
            }
            if ("toString".equals(n)) {
                return kind + "MapperProxy";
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

    private static List<String> stringList(JsonNode array) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                out.add(item.asText());
            }
        }
        return out;
    }

    private static void addNum(List<Double> list, Object value) {
        if (value instanceof Number n) {
            list.add(n.doubleValue());
        }
    }

    private static Double mean(List<Double> values) {
        if (values.isEmpty()) {
            return null;
        }
        double sum = 0d;
        for (Double v : values) {
            sum += v;
        }
        return Math.round(sum / values.size() * 10000d) / 10000d;
    }

    private static String relative(Path path) {
        try {
            return Path.of(EVIDENCE_DIR).relativize(path).toString().replace('\\', '/');
        } catch (Exception e) {
            return path.toString().replace('\\', '/');
        }
    }

    private static String safeText(String message) {
        if (message == null) {
            return "";
        }
        String cleaned = message.replaceAll("data:image/[a-zA-Z0-9.+-]+;base64,[A-Za-z0-9+/=]+", "[image]")
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****")
                .replaceAll("(?i)(token|cookie|password|secret|apikey|api_key)=([^&\\s]+)", "$1=[redacted]")
                .replace("\r", " ").replace("\n", " ");
        return cleaned.length() > 300 ? cleaned.substring(0, 300) : cleaned;
    }

    private static String safe(Throwable t) {
        String msg = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        msg = safeText(msg);
        return t.getClass().getSimpleName() + "(" + msg + ")";
    }

    private static void log(String s) {
        System.out.println("[EVAL] " + s);
    }

    /** 内存版生成 run 仓储（记录 run 摘要与 fidelityJson，用于证据输出）。 */
    static class InMemoryGenerationRepository implements StudioAiGenerationRepository {
        private final AtomicLong ids = new AtomicLong(500);
        private final Map<String, StudioAiGeneration> byRunId = new LinkedHashMap<>();

        @Override
        public int insert(StudioAiGeneration generation) {
            if (generation.getId() == null) {
                generation.setId(ids.incrementAndGet());
            }
            byRunId.put(generation.getRunId(), generation);
            return 1;
        }

        @Override
        public int updateRun(StudioAiGeneration generation) {
            if (generation.getRunId() != null) {
                byRunId.put(generation.getRunId(), generation);
            }
            return 1;
        }

        @Override
        public StudioAiGeneration selectById(Long id) {
            return byRunId.values().stream()
                    .filter(r -> id != null && id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public StudioAiGeneration selectByRunId(String runId) {
            return byRunId.get(runId);
        }

        @Override
        public List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
            List<StudioAiGeneration> out = new ArrayList<>();
            for (StudioAiGeneration run : byRunId.values()) {
                if (status != null && !status.equals(run.getStatus())) {
                    continue;
                }
                out.add(run);
            }
            out.sort(Comparator.comparing(StudioAiGeneration::getCreateTime,
                    Comparator.nullsLast(Comparator.reverseOrder())));
            return out.subList(0, Math.min(limit, out.size()));
        }
    }
}
