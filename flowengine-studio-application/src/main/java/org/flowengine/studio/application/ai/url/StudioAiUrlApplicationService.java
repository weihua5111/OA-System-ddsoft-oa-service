package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.validation.RepairProposalPort;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.compile.VisionDocumentCompiler;
import org.flowengine.studio.application.ai.vision.compile.VlmRepairProposal;
import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.metrics.VisionImageMetrics;
import org.flowengine.studio.application.ai.vision.render.DraftPreviewService;
import org.flowengine.studio.application.ai.vision.render.DraftRenderResult;
import org.flowengine.studio.application.ai.vision.render.VisionViewport;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.GenerationStatus;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Semaphore;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取与网页复刻主编排应用服务。
 * <p>
 * 链路：受控 URL 校验（SSRF/协议/端口/域名/内网拦截，Java 侧先行校验，node worker 侧强制执行）→
 * 独立 node 子进程抓取（只读 GET、robots.txt、重定向逐跳校验、流量/超时/并发限制、多视口截图 + DOM/样式/布局/无障碍树）→
 * DOM 为主构建 SIR（iframe/shadow DOM/隐藏重复文本/canvas/pseudo 文本显式标记并入 unmapped）→
 * 可选 VLM 语义/图表补充（经 AI-07 网关 VISION 能力位；不可用时真实降级 DOM_ONLY 并如实标注）→
 * AI-21 公共 SirCatalogMapper → VisionDocumentCompiler（AI-11 严格校验 + ≤2 轮修复）→
 * VisionDiffLoop（后端 Playwright 草稿预览渲染 + 定点 patch，≤3 轮）→ 多视口检查 →
 * VisionFidelityEvaluator 指标/判定 → run 记录（{@code studio_ai_generation}，intent=CLONE_URL、referenceType=URL、referenceRef 脱敏）。
 * <p>
 * 约束：不直接修改页面/版本；传入 pageId 时仅新增标准草稿（studio_ai_draft，待人工经 Action Mesh 确认后应用）；
 * 日志与摘要不含响应原文、cookie、token、密钥或截图 base64；外部图片/图标占位不热链。
 */
@Slf4j
@Service
public class StudioAiUrlApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_REFERENCE_REF_LENGTH = 500;

    private final UrlSettings settings;
    private final UrlPolicyService policyService;
    private final UrlSecurityPolicy securityPolicy;
    private final UrlCapturePort capturePort;
    private final UrlDomSirBuilder domSirBuilder;
    private final UrlVlmEnricher vlmEnricher;
    private final SirCatalogMapper catalogMapper;
    private final VisionDocumentCompiler documentCompiler;
    private final VisionDiffLoop diffLoop;
    private final DraftPreviewService previewService;
    private final VisionFidelityEvaluator fidelityEvaluator;
    private final UrlRunRegistry runRegistry;
    private final VisionVlmPort vlmPort;
    private final VisionSettings visionSettings;
    private final Semaphore captureSlots;

    /** 可选：生产环境由 Spring 注入；单测/独立评测可缺省（不阻断主链路）。 */
    private StudioAiGenerationRepository generationRepository;

    /**
     * 20261228-chenweihua STUDIO-AI-22 OI-1：可选注入草稿服务。
     * 传入 pageId 时把复刻结果落入标准 studio_ai_draft（PAGE_PATCH/整页 replace），供人工经 Action Mesh 应用/回滚；
     * 缺省（单测/评测）保持原「只产出结果不落草稿」行为。
     */
    private StudioAiDraftApplicationService draftApplicationService;

    @Autowired
    public StudioAiUrlApplicationService(UrlSettings settings,
                                         UrlPolicyService policyService,
                                         UrlSecurityPolicy securityPolicy,
                                         UrlCapturePort capturePort,
                                         UrlDomSirBuilder domSirBuilder,
                                         UrlVlmEnricher vlmEnricher,
                                         SirCatalogMapper catalogMapper,
                                         VisionDocumentCompiler documentCompiler,
                                         VisionDiffLoop diffLoop,
                                         DraftPreviewService previewService,
                                         VisionFidelityEvaluator fidelityEvaluator,
                                         UrlRunRegistry runRegistry,
                                         ObjectProvider<VisionVlmPort> vlmPortProvider,
                                         VisionSettings visionSettings) {
        this(settings, policyService, securityPolicy, capturePort, domSirBuilder, vlmEnricher, catalogMapper,
                documentCompiler, diffLoop, previewService, fidelityEvaluator, runRegistry,
                vlmPortProvider == null ? null : vlmPortProvider.getIfAvailable(), visionSettings);
    }

    public StudioAiUrlApplicationService(UrlSettings settings,
                                         UrlPolicyService policyService,
                                         UrlSecurityPolicy securityPolicy,
                                         UrlCapturePort capturePort,
                                         UrlDomSirBuilder domSirBuilder,
                                         UrlVlmEnricher vlmEnricher,
                                         SirCatalogMapper catalogMapper,
                                         VisionDocumentCompiler documentCompiler,
                                         VisionDiffLoop diffLoop,
                                         DraftPreviewService previewService,
                                         VisionFidelityEvaluator fidelityEvaluator,
                                         UrlRunRegistry runRegistry,
                                         VisionVlmPort vlmPort,
                                         VisionSettings visionSettings) {
        this.settings = settings == null ? new UrlSettings() : settings;
        this.policyService = policyService == null ? new UrlPolicyService(this.settings) : policyService;
        this.securityPolicy = securityPolicy == null ? new UrlSecurityPolicy(this.settings) : securityPolicy;
        this.capturePort = capturePort;
        this.domSirBuilder = domSirBuilder == null ? new UrlDomSirBuilder(catalogMapper) : domSirBuilder;
        this.vlmEnricher = vlmEnricher;
        this.catalogMapper = catalogMapper == null ? new SirCatalogMapper() : catalogMapper;
        this.documentCompiler = documentCompiler;
        this.diffLoop = diffLoop;
        this.previewService = previewService;
        this.fidelityEvaluator = fidelityEvaluator == null ? new VisionFidelityEvaluator() : fidelityEvaluator;
        this.runRegistry = runRegistry == null ? new UrlRunRegistry() : runRegistry;
        this.vlmPort = vlmPort;
        this.visionSettings = visionSettings == null ? new VisionSettings() : visionSettings;
        this.captureSlots = new Semaphore(this.settings.safeMaxConcurrentCaptures(), true);
    }

    @Autowired(required = false)
    public void setGenerationRepository(StudioAiGenerationRepository generationRepository) {
        this.generationRepository = generationRepository;
    }

    @Autowired(required = false)
    public void setDraftApplicationService(StudioAiDraftApplicationService draftApplicationService) {
        this.draftApplicationService = draftApplicationService;
    }

    public UrlRunResult run(UrlRunCommand command) {
        if (command == null || command.tenantId() == null || command.tenantId().isBlank()) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "tenantId 不能为空");
        }
        if (command.url() == null || command.url().isBlank()) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "url 不能为空");
        }
        if (capturePort == null) {
            throw new UrlException(UrlConstants.ERR_CAPTURE_FAILED, "URL 抓取端口不可用");
        }
        String tenantId = command.tenantId().trim();
        long startedNanos = System.nanoTime();
        policyService.requireTenantEnabled(tenantId);
        String runId = UUID.randomUUID().toString();
        String sanitizedUrl = UrlSecurityPolicy.sanitizeUrlForAudit(command.url().trim());
        UrlCancelHandle cancelHandle = runRegistry.register(runId);
        StudioAiGeneration run = null;
        boolean slotAcquired = false;
        String modelKey = null;
        int promptTokens = 0;
        int completionTokens = 0;
        int repairCount = 0;
        try {
            run = insertRun(command, tenantId, runId, sanitizedUrl);
            UrlSecurityPolicy.Target target = securityPolicy.validate(command.url().trim());
            if (!captureSlots.tryAcquire()) {
                throw new UrlException(UrlConstants.ERR_BUSY, "URL 抓取并发已达上限，请稍后重试", true);
            }
            slotAcquired = true;
            cancelHandle.throwIfCancelled();
            UrlCaptureResult capture = capturePort.capture(
                    new UrlCaptureRequest(runId, tenantId, command.userId(), target.normalizedUrl()), cancelHandle);
            cancelHandle.throwIfCancelled();

            byte[] primaryScreenshot = capture.primaryScreenshot();
            UrlDomSirBuilder.BuildOutcome build = domSirBuilder.build(capture,
                    UrlConstants.VIEWPORT_WIDTH, UrlConstants.VIEWPORT_HEIGHT);
            SirDocument sir = build.sir();

            UrlVlmEnricher.EnrichOutcome enrich = vlmEnricher == null
                    ? UrlVlmEnricher.EnrichOutcome.domOnly("未启用 VLM 补充组件（DOM_ONLY 模式）", "VLM_DISABLED")
                    : vlmEnricher.enrich(sir, capture, primaryScreenshot, runId);
            modelKey = enrich.modelKey();
            promptTokens = enrich.promptTokens();
            completionTokens = enrich.completionTokens();
            cancelHandle.throwIfCancelled();

            SirCatalogMapper.MappingOutcome mapping = catalogMapper.map(sir,
                    UrlConstants.VIEWPORT_WIDTH, UrlConstants.VIEWPORT_HEIGHT);
            if (mapping.nodes().isEmpty()) {
                throw new UrlException(UrlConstants.ERR_VALIDATION_FAILED,
                        "SIR 映射后无可用 Catalog 节点（unmapped=" + mapping.unmapped().size() + "）");
            }

            RepairProposalPort repairPort = buildRepairPort(enrich, primaryScreenshot, runId);
            VisionDocumentCompiler.CompileOutcome compileOutcome = documentCompiler.compile(mapping.nodes(), repairPort);
            repairCount = compileOutcome.repairRounds();
            if (!compileOutcome.ok()) {
                List<String> errors = compileOutcome.errors();
                String detail = errors.isEmpty() ? "未知校验错误"
                        : String.join("; ", errors.subList(0, Math.min(3, errors.size())));
                throw new UrlException(UrlConstants.ERR_VALIDATION_FAILED, "UI Document 编译/校验失败: " + detail);
            }
            List<AiGeneratedNode> finalNodes = new ArrayList<>(compileOutcome.nodes());
            JsonNode document = compileOutcome.compiledDocument();
            cancelHandle.throwIfCancelled();

            boolean referenceDecodable = primaryScreenshot != null && primaryScreenshot.length > 0
                    && VisionImageMetrics.decode(primaryScreenshot) != null;
            VisionDiffLoop.DiffOutcome diffOutcome = null;
            if (command.generatePreview() && previewService != null) {
                if (referenceDecodable) {
                    diffOutcome = diffLoop.iterate(runId, primaryScreenshot, finalNodes,
                            (round, nodesForRound) -> previewService.render(tenantId, runId + ":r" + round,
                                    "desktop", nodesForRound, VisionViewport.desktop()),
                            settings.toVisionDiffSettings());
                    finalNodes = new ArrayList<>(diffOutcome.nodes());
                } else {
                    DraftRenderResult render = previewService.render(tenantId, runId + ":r0", "desktop",
                            finalNodes, VisionViewport.desktop());
                    diffOutcome = new VisionDiffLoop.DiffOutcome(finalNodes,
                            render == null ? null : render.png(), 0d, 0d, 0, false, true,
                            primaryScreenshot == null ? "reference-missing" : "reference-undecodable",
                            List.of(), render);
                }
            }

            Map<String, Object> multiViewport = null;
            if (command.multiViewport() && command.generatePreview() && previewService != null) {
                multiViewport = renderMultiViewports(tenantId, runId, finalNodes, capture);
            }

            VisionImageMetrics.SsimResult finalSsim = null;
            if (diffOutcome != null && diffOutcome.finalPng() != null && referenceDecodable) {
                try {
                    finalSsim = VisionImageMetrics.ssim(primaryScreenshot, diffOutcome.finalPng());
                } catch (RuntimeException e) {
                    log.warn("[StudioAiUrl][run] 最终 SSIM 计算失败: {}", safe(e.getMessage()));
                }
            }

            DraftRenderResult lastRender = diffOutcome == null ? null : diffOutcome.lastRender();
            VisionFidelityEvaluator.FidelityReport fidelity = fidelityEvaluator.evaluate(
                    command.expected(), sir, catalogMapper, mapping, finalSsim,
                    diffOutcome == null ? null : diffOutcome.rounds(),
                    diffOutcome == null ? null : diffOutcome.converged(),
                    diffOutcome == null ? null : diffOutcome.stopReason(),
                    lastRender == null ? "not-rendered" : lastRender.method(),
                    lastRender != null && lastRender.playwrightUsed());
            Map<String, Object> judge;
            if (command.expected() != null) {
                judge = fidelityEvaluator.judge(fidelity, null);
            } else {
                judge = new LinkedHashMap<>();
                judge.put("evaluated", false);
                judge.put("note", "非评测运行未提供 expected 标注（AI-24 期望组件/文本/图表），未做阈值判定；fidelity 给出映射覆盖率与可用指标");
            }

            long latencyMs = elapsedMs(startedNanos);
            String finalUrl = UrlSecurityPolicy.sanitizeUrlForAudit(capture.finalUrl());
            Map<String, Object> perceptionSummary = new LinkedHashMap<>();
            perceptionSummary.put("dom", build.summary());
            perceptionSummary.put("mode", enrich.mode());
            perceptionSummary.put("degraded", enrich.degraded());
            perceptionSummary.put("vlmNote", enrich.note());
            perceptionSummary.put("vlmErrorCode", enrich.errorCode());
            perceptionSummary.put("vlmCalls", enrich.vlmCalls());
            perceptionSummary.put("sirPerception", sir.getPerception());
            Map<String, Object> usage = new LinkedHashMap<>();
            usage.put("promptTokens", promptTokens);
            usage.put("completionTokens", completionTokens);
            usage.put("vlmCalls", enrich.vlmCalls());
            usage.put("compileRepairRounds", compileOutcome.repairRounds());
            usage.put("captureDurationMs", capture.durationMs());
            usage.put("latencyMs", latencyMs);

            // 20261228-chenweihua STUDIO-AI-22 OI-1：传 pageId 时落标准草稿 + 签发并排预览可重复 token；
            // 草稿/预览失败不影响复刻结果返回，但如实带回 draftError，绝不伪造 draftId。
            String draftId = null;
            String previewToken = null;
            String draftError = null;
            if (command.pageId() != null) {
                try {
                    if (draftApplicationService == null) {
                        draftError = "草稿服务不可用";
                    } else {
                        AiGenerationRequest draftRequest = new AiGenerationRequest(
                                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE,
                                draftPrompt(command.instruction(), "URL 复刻：" + sanitizedUrl), "{}", "{}", 8192);
                        AiGenerationResult draftResult = new AiGenerationResult(
                                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.copyOf(finalNodes), List.of());
                        StudioAiDraft draft = draftApplicationService.createDraft(
                                tenantId,
                                command.userId() == null ? 0L : command.userId(),
                                command.admin(),
                                command.pageId(),
                                draftProviderId(enrich.modelKey(), "url-clone"),
                                draftRequest,
                                draftResult);
                        if (draft != null && draft.getId() != null) {
                            draftId = String.valueOf(draft.getId());
                            if (run != null) {
                                run.setDraftId(draft.getId());
                            }
                        }
                    }
                } catch (RuntimeException e) {
                    draftError = safe(e.getMessage());
                    log.warn("[StudioAiUrl][run] 落库草稿失败 runId={} pageId={}: {}",
                            runId, command.pageId(), draftError);
                }
                if (previewService != null) {
                    try {
                        DraftPreviewService.PreviewSession preview = previewService.publishForUi(
                                tenantId, finalNodes, VisionViewport.desktop());
                        previewToken = preview.token();
                    } catch (RuntimeException e) {
                        log.warn("[StudioAiUrl][run] 签发并排预览 token 失败 runId={}: {}",
                                runId, safe(e.getMessage()));
                    }
                }
            }

            UrlRunResult result = new UrlRunResult(runId, "SUCCEEDED", sanitizedUrl, finalUrl,
                    enrich.modelKey(), enrich.endpoint(), enrich.model(), enrich.mode(), enrich.degraded(),
                    sir, mapping, List.copyOf(finalNodes), document,
                    compileOutcome.repairRounds(), compileOutcome.repaired(),
                    diffOutcome, multiViewport, fidelity, judge, perceptionSummary, usage, latencyMs,
                    draftId, previewToken, draftError);
            finishRunSuccess(run, result, promptTokens, completionTokens, repairCount, latencyMs);
            log.info("[StudioAiUrl][run] 完成 runId={} url={} mode={} nodes={} ssim={} rounds={} converged={} method={} latency={}ms",
                    runId, finalUrl, enrich.mode(), finalNodes.size(),
                    diffOutcome == null ? null : diffOutcome.finalSsim(),
                    diffOutcome == null ? null : diffOutcome.rounds(),
                    diffOutcome == null ? null : diffOutcome.converged(),
                    lastRender == null ? "not-rendered" : lastRender.method(), latencyMs);
            return result;
        } catch (UrlException e) {
            finishRunFailure(run, e.code(), modelKey, promptTokens, completionTokens, repairCount,
                    elapsedMs(startedNanos));
            throw e;
        } catch (VisionException e) {
            String mapped = mapVisionCode(e.code());
            finishRunFailure(run, mapped, modelKey, promptTokens, completionTokens, repairCount,
                    elapsedMs(startedNanos));
            throw new UrlException(mapped, "URL 复刻链路失败: " + safe(e.getMessage()), e);
        } catch (RuntimeException e) {
            finishRunFailure(run, UrlConstants.ERR_INTERNAL, modelKey, promptTokens, completionTokens,
                    repairCount, elapsedMs(startedNanos));
            log.warn("[StudioAiUrl][run] URL 复刻异常: {}", safe(e.getMessage()));
            throw new UrlException(UrlConstants.ERR_INTERNAL, "URL 复刻失败: " + safe(e.getMessage()), e);
        } finally {
            if (slotAcquired) {
                captureSlots.release();
            }
            cancelHandle.clearCancelActions();
            runRegistry.remove(runId);
        }
    }

    /** 按 runId 查询 URL 复刻 run 记录（只读摘要；校验 intent=CLONE_URL 与租户归属，跨租户按不存在处理）。 */
    public Map<String, Object> getRun(String tenantId, String runId) {
        if (runId == null || runId.isBlank()) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "runId 不能为空");
        }
        if (generationRepository == null) {
            throw new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录服务不可用");
        }
        String id = runId.trim();
        StudioAiGeneration run = generationRepository.selectByRunId(id);
        requireUrlRun(run, tenantId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", run.getRunId());
        out.put("intent", run.getIntent());
        out.put("status", run.getStatus());
        out.put("modelKey", run.getModelKey());
        out.put("referenceType", run.getReferenceType());
        out.put("referenceRef", run.getReferenceRef());
        out.put("projectId", run.getProjectId() == null ? null : String.valueOf(run.getProjectId()));
        out.put("pageId", run.getPageId() == null ? null : String.valueOf(run.getPageId()));
        out.put("draftId", run.getDraftId() == null ? null : String.valueOf(run.getDraftId()));
        out.put("promptTokens", run.getPromptTokens());
        out.put("completionTokens", run.getCompletionTokens());
        out.put("latencyMs", run.getLatencyMs());
        out.put("repairCount", run.getRepairCount());
        out.put("errorCode", run.getErrorCode());
        out.put("requestSummary", parseJsonOrNull(run.getRequestSummaryJson()));
        out.put("resultSummary", parseJsonOrNull(run.getResultSummaryJson()));
        out.put("fidelity", parseJsonOrNull(run.getFidelityJson()));
        out.put("cancellable", runRegistry.get(id) != null);
        out.put("createTime", run.getCreateTime() == null ? null : run.getCreateTime().toString());
        out.put("updateTime", run.getUpdateTime() == null ? null : run.getUpdateTime().toString());
        return out;
    }

    /** 取消 URL 复刻 run：命中本地活动任务则终止抓取子进程并置取消标记；否则按记录状态返回/标记 CANCELLED。 */
    public Map<String, Object> cancel(String tenantId, String runId) {
        if (runId == null || runId.isBlank()) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "runId 不能为空");
        }
        String id = runId.trim();
        if (generationRepository == null) {
            throw new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
        // 先按 run 记录校验租户与 intent，再触碰本地活动任务注册表：
        // 否则任意登录用户凭 runId 可在跨租户校验之前终止他人运行中的抓取子进程。
        StudioAiGeneration run = generationRepository.selectByRunId(id);
        requireUrlRun(run, tenantId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", id);
        if (runRegistry.cancel(id)) {
            out.put("cancelled", true);
            out.put("status", "CANCELLING");
            out.put("note", "已向运行中的抓取/复刻任务发出取消信号（终止抓取子进程）");
            return out;
        }
        String status = run.getStatus();
        if (GenerationStatus.RUNNING.name().equals(status)) {
            try {
                Map<String, Object> summary = parseMap(run.getResultSummaryJson());
                summary.put("stage", "cancelled");
                summary.put("errorCode", UrlConstants.ERR_CANCELLED);
                run.setStatus(GenerationStatus.CANCELLED.name())
                        .setErrorCode(UrlConstants.ERR_CANCELLED)
                        .setResultSummaryJson(toJson(summary))
                        .setUpdateTime(LocalDateTime.now());
                generationRepository.updateRun(run);
                status = GenerationStatus.CANCELLED.name();
                out.put("cancelled", false);
                out.put("note", "本地未找到运行中任务，已将运行记录标记为 CANCELLED");
            } catch (RuntimeException e) {
                log.warn("[StudioAiUrl][cancel] 标记取消失败: {}", safe(e.getMessage()));
                out.put("cancelled", false);
                out.put("note", "本地未找到运行中任务，标记取消状态失败");
            }
        } else {
            out.put("cancelled", false);
            out.put("note", "任务已结束或不在运行中，无需取消");
        }
        out.put("status", status);
        return out;
    }

    private void requireUrlRun(StudioAiGeneration run, String tenantId) {
        if (run == null || !GenerationIntent.CLONE_URL.name().equals(run.getIntent())) {
            throw new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
        String runTenant = extractTenant(run.getRequestSummaryJson());
        if (tenantId != null && !tenantId.isBlank() && runTenant != null && !tenantId.trim().equals(runTenant)) {
            throw new UrlException(UrlConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
    }

    private RepairProposalPort buildRepairPort(UrlVlmEnricher.EnrichOutcome enrich, byte[] primaryScreenshot,
                                               String runId) {
        if (vlmPort == null || enrich == null || !enrich.used()) {
            return null;
        }
        List<String> imageDataUrls = new ArrayList<>();
        if (primaryScreenshot != null && primaryScreenshot.length > 0) {
            imageDataUrls.add("data:image/png;base64," + Base64.getEncoder().encodeToString(primaryScreenshot));
        }
        return new VlmRepairProposal(vlmPort, visionSettings, imageDataUrls, "url-repair-" + runId, "vision");
    }

    private Map<String, Object> renderMultiViewports(String tenantId, String runId, List<AiGeneratedNode> nodes,
                                                     UrlCaptureResult capture) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (VisionViewport vp : List.of(VisionViewport.tablet(), VisionViewport.mobile())) {
            DraftRenderResult render;
            try {
                render = previewService.render(tenantId, runId + ":" + vp.label(), vp.label(), nodes, vp);
            } catch (RuntimeException e) {
                render = DraftRenderResult.failure("multi-viewport", safe(e.getMessage()), 0);
            }
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("viewport", vp.width() + "x" + vp.height());
            info.put("dpr", vp.dpr());
            info.put("animationsDisabled", vp.disableAnimations());
            boolean ok = render != null && render.ok();
            info.put("ok", ok);
            if (render != null) {
                info.put("method", render.method());
                info.put("playwrightUsed", render.playwrightUsed());
                info.put("durationMs", render.durationMs());
                if (render.metadata() != null && !render.metadata().isEmpty()) {
                    info.put("metadata", render.metadata());
                }
                if (!ok) {
                    info.put("error", render.error());
                } else if (render.png() != null) {
                    byte[] reference = capture == null ? null : capture.screenshot(String.valueOf(vp.width()));
                    if (reference != null && reference.length > 0) {
                        try {
                            VisionImageMetrics.SsimResult scaled = VisionImageMetrics.ssim(reference, render.png());
                            info.put("ssim", round4(scaled.ssim()));
                            info.put("pixelDiffRatio", round4(scaled.pixelDiffRatio()));
                            info.put("scaled", scaled.scaled());
                            info.put("scaleFactor", round4(scaled.scaleFactor()));
                        } catch (RuntimeException e) {
                            info.put("ssimError", safe(e.getMessage()));
                        }
                    }
                }
            }
            out.put(vp.label(), info);
        }
        return out;
    }

    private StudioAiGeneration insertRun(UrlRunCommand command, String tenantId, String runId, String sanitizedUrl) {
        if (generationRepository == null) {
            return null;
        }
        String instruction = command.instruction() == null ? "" : command.instruction().trim();
        if (instruction.length() > 2000) {
            instruction = instruction.substring(0, 2000);
        }
        Map<String, Object> requestSummary = new LinkedHashMap<>();
        requestSummary.put("source", "url");
        requestSummary.put("tenantId", tenantId);
        requestSummary.put("url", sanitizedUrl);
        requestSummary.put("urlSha256", UrlSecurityPolicy.sha256Hex(command.url().trim()));
        requestSummary.put("instructionDigest", UrlSecurityPolicy.sha256Hex(instruction));
        requestSummary.put("instructionLength", instruction.length());
        requestSummary.put("generatePreview", command.generatePreview());
        requestSummary.put("multiViewport", command.multiViewport());
        LocalDateTime now = LocalDateTime.now();
        Long userId = command.userId() == null ? 0L : command.userId();
        StudioAiGeneration run = new StudioAiGeneration()
                .setRunId(runId)
                .setProjectId(command.projectId())
                .setPageId(command.pageId())
                .setSessionId(blankToNull(command.sessionId()))
                .setWorkaiRunId(blankToNull(command.workaiRunId()))
                .setUserId(String.valueOf(userId))
                .setIntent(GenerationIntent.CLONE_URL.name())
                .setStatus("RUNNING")
                .setReferenceType("URL")
                .setReferenceRef(truncate(sanitizedUrl, MAX_REFERENCE_REF_LENGTH))
                .setPromptTokens(0)
                .setCompletionTokens(0)
                .setLatencyMs(0)
                .setRepairCount(0)
                .setRequestSummaryJson(toJson(requestSummary))
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now)
                .setDelFlag(0);
        try {
            generationRepository.insert(run);
            return run;
        } catch (RuntimeException e) {
            log.warn("[StudioAiUrl][run] run 记录插入失败（不阻断主流程）: {}", safe(e.getMessage()));
            return null;
        }
    }

    private void finishRunSuccess(StudioAiGeneration run, UrlRunResult result, int promptTokens,
                                  int completionTokens, int repairCount, long latencyMs) {
        if (run == null || generationRepository == null) {
            return;
        }
        try {
            Map<String, Object> resultSummary = new LinkedHashMap<>(result.toMap());
            resultSummary.remove("fidelity");
            run.setStatus("SUCCEEDED")
                    .setErrorCode(null)
                    .setModelKey(blankToNull(result.modelKey()))
                    .setPromptTokens(promptTokens)
                    .setCompletionTokens(completionTokens)
                    .setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs))
                    .setRepairCount(repairCount)
                    .setFidelityJson(toJson(result.fidelity()))
                    .setResultSummaryJson(toJson(resultSummary))
                    .setUpdateTime(LocalDateTime.now());
            generationRepository.updateRun(run);
        } catch (RuntimeException e) {
            log.warn("[StudioAiUrl][run] run 成功状态回写失败（不阻断返回）: {}", safe(e.getMessage()));
        }
    }

    private void finishRunFailure(StudioAiGeneration run, String errorCode, String modelKey, int promptTokens,
                                  int completionTokens, int repairCount, long latencyMs) {
        if (run == null || generationRepository == null) {
            return;
        }
        try {
            boolean cancelled = UrlConstants.ERR_CANCELLED.equals(errorCode);
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("stage", cancelled ? "cancelled" : "failed");
            summary.put("errorCode", errorCode);
            run.setStatus(cancelled ? "CANCELLED" : "FAILED")
                    .setErrorCode(errorCode)
                    .setModelKey(blankToNull(modelKey))
                    .setPromptTokens(promptTokens)
                    .setCompletionTokens(completionTokens)
                    .setLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs))
                    .setRepairCount(repairCount)
                    .setResultSummaryJson(toJson(summary))
                    .setUpdateTime(LocalDateTime.now());
            generationRepository.updateRun(run);
        } catch (RuntimeException e) {
            log.warn("[StudioAiUrl][run] run 失败状态回写失败: {}", safe(e.getMessage()));
        }
    }

    private static String mapVisionCode(String visionCode) {
        if (visionCode == null) {
            return UrlConstants.ERR_INTERNAL;
        }
        return switch (visionCode) {
            case VisionConstants.ERR_VALIDATION_FAILED -> UrlConstants.ERR_VALIDATION_FAILED;
            case VisionConstants.ERR_SIR_INVALID, VisionConstants.ERR_SIR_TRUNCATED -> UrlConstants.ERR_SIR_INVALID;
            case VisionConstants.ERR_UNSAFE_OUTPUT -> UrlConstants.ERR_UNSAFE_OUTPUT;
            case VisionConstants.ERR_RENDER_FAILED -> UrlConstants.ERR_RENDER_FAILED;
            case VisionConstants.ERR_MODEL_UNAVAILABLE, VisionConstants.ERR_MODEL_TRUNCATED -> UrlConstants.ERR_INTERNAL;
            default -> UrlConstants.ERR_INTERNAL;
        };
    }

    private static String extractTenant(String requestSummaryJson) {
        if (requestSummaryJson == null || requestSummaryJson.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(requestSummaryJson);
            if (node != null && node.isObject() && node.path("tenantId").isTextual()) {
                return node.path("tenantId").asText();
            }
        } catch (Exception ignored) {
            // 摘要非法按无租户信息处理
        }
        return null;
    }

    private static Object parseJsonOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return MAPPER.readTree(raw);
        } catch (Exception e) {
            return raw;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseMap(String raw) {
        if (raw == null || raw.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node != null && node.isObject()) {
                return MAPPER.convertValue(node, LinkedHashMap.class);
            }
        } catch (Exception ignored) {
            // 忽略非法 JSON
        }
        return new LinkedHashMap<>();
    }

    private static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 草稿提示词：优先用户指令，缺省用来源摘要；截断到 AiGenerationRequest 上限（20000）。 */
    private static String draftPrompt(String instruction, String fallback) {
        String text = instruction == null || instruction.isBlank() ? fallback : instruction.trim();
        return text.length() > 20000 ? text.substring(0, 20000) : text;
    }

    /** 草稿 providerId 列宽 64：超出截断，空则用来源兜底标识。 */
    private static String draftProviderId(String modelKey, String fallback) {
        String value = modelKey == null || modelKey.isBlank() ? fallback : modelKey.trim();
        return value.length() > 64 ? value.substring(0, 64) : value;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, Math.max(0, max - 3)) + "..." : value;
    }

    private static long elapsedMs(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }

    private static double round4(double v) {
        return Math.round(v * 10000d) / 10000d;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        String cleaned = message
                .replaceAll("data:image/[A-Za-z0-9.+-]+;base64,[A-Za-z0-9+/=]+", "[image]")
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._-]+", "Bearer [redacted]")
                .replaceAll("(?i)(token|cookie|password|secret|apikey|api_key)=([^&\\s]+)", "$1=[redacted]")
                .replaceAll("(?i)(set-cookie|authorization):\\s*[^\\r\\n]+", "$1: [redacted]");
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }
}
