package org.flowengine.studio.application.ai.vision.run;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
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
import org.flowengine.studio.application.ai.vision.sir.VisionSirPipeline;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.flowengine.studio.application.ai.vision.upload.VisionImageType;
import org.flowengine.studio.application.ai.vision.upload.VisionPolicyService;
import org.flowengine.studio.application.ai.vision.upload.VisionUploadService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.GenerationIntent;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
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

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉复刻主编排应用服务。
 * <p>
 * 链路：受控图片资产（上传已做魔数/病毒/EXIF 剥离/像素上限/租户隔离）→ OCR+VLM 分块感知生成 SIR →
 * SIR → Catalog 映射 → AI-11 校验修复（≤2 轮）+ 严格编译为 UI Document v2 → 后端 Playwright 草稿预览 +
 * SSIM 驱动定点 patch（≤3 轮）→ 多视口检查 → 保真度指标与 run 记录（`studio_ai_generation`，intent=CLONE_IMAGE）。
 * <p>
 * 约束：只产出 SIR 与 UI Document（禁止 HTML/脚本/代码进入文档）；传入 pageId 时仅新增标准草稿
 * （studio_ai_draft，待人工经 Action Mesh 确认后应用），不直接修改页面/版本；
 * 日志与摘要不含原图 base64 与密钥；模型名/端点来自网关闭环结果并写入 run.modelKey。
 */
@Slf4j
@Service
public class StudioAiVisionApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final VisionUploadService uploadService;
    private final VisionPolicyService policyService;
    private final VisionSirPipeline sirPipeline;
    private final VisionVlmPort vlmPort;
    private final SirCatalogMapper catalogMapper;
    private final VisionDocumentCompiler documentCompiler;
    private final VisionSettings settings;
    private final VisionDiffLoop diffLoop;
    private final DraftPreviewService previewService;
    private final VisionFidelityEvaluator fidelityEvaluator;

    /** 可选：生产环境由 Spring 注入；单测/独立评测可缺省（不阻断主链路）。 */
    private StudioAiGenerationRepository generationRepository;

    /**
     * 20261228-chenweihua STUDIO-AI-21 OI-1：可选注入草稿服务。
     * 传入 pageId 时把复刻结果落入标准 studio_ai_draft（PAGE_PATCH/整页 replace），供人工经 Action Mesh 应用/回滚；
     * 缺省（单测/评测）保持原「只产出结果不落草稿」行为。
     */
    private StudioAiDraftApplicationService draftApplicationService;

    public StudioAiVisionApplicationService(VisionUploadService uploadService,
                                            VisionPolicyService policyService,
                                            VisionSirPipeline sirPipeline,
                                            VisionVlmPort vlmPort,
                                            SirCatalogMapper catalogMapper,
                                            VisionDocumentCompiler documentCompiler,
                                            VisionSettings settings,
                                            VisionDiffLoop diffLoop,
                                            DraftPreviewService previewService,
                                            VisionFidelityEvaluator fidelityEvaluator) {
        this.uploadService = uploadService;
        this.policyService = policyService;
        this.sirPipeline = sirPipeline;
        this.vlmPort = vlmPort;
        this.catalogMapper = catalogMapper;
        this.documentCompiler = documentCompiler;
        this.settings = settings;
        this.diffLoop = diffLoop;
        this.previewService = previewService;
        this.fidelityEvaluator = fidelityEvaluator;
    }

    @Autowired(required = false)
    public void setGenerationRepository(StudioAiGenerationRepository generationRepository) {
        this.generationRepository = generationRepository;
    }

    @Autowired(required = false)
    public void setDraftApplicationService(StudioAiDraftApplicationService draftApplicationService) {
        this.draftApplicationService = draftApplicationService;
    }

    public VisionRunResult run(VisionRunCommand command) {
        if (command == null || command.tenantId() == null || command.tenantId().isBlank()) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "tenantId 不能为空");
        }
        if (command.assetId() == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "assetId 不能为空，请先上传图片");
        }
        String tenantId = command.tenantId().trim();
        long startedNanos = System.nanoTime();
        policyService.requireTenantEnabled(tenantId);
        StudioVisionAsset asset = uploadService.requireAsset(tenantId, command.assetId());
        byte[] imageBytes = uploadService.loadBytes(asset);
        VisionImageType type = VisionImageType.detect(imageBytes);
        if (type == null) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "受管资产图片格式无法识别");
        }
        int width = asset.getWidth() == null ? 0 : asset.getWidth();
        int height = asset.getHeight() == null ? 0 : asset.getHeight();
        if (width <= 0 || height <= 0) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "受管资产缺少有效像素尺寸");
        }
        String runId = UUID.randomUUID().toString();
        StudioAiGeneration run = insertRun(command, tenantId, runId, asset);
        String modelKey = null;
        int promptTokens = 0;
        int completionTokens = 0;
        int repairCount = 0;
        try {
            String instruction = command.instruction() == null ? null : command.instruction().trim();
            if (instruction != null && instruction.length() > 2000) {
                instruction = instruction.substring(0, 2000);
            }
            VisionSirPipeline.PerceptionOutcome perception = sirPipeline.perceive(
                    imageBytes, type, width, height, String.valueOf(asset.getId()), asset.getSha256(), instruction);
            modelKey = perception.modelKey();
            promptTokens = perception.promptTokens();
            completionTokens = perception.completionTokens();
            repairCount = perception.truncationRetries() + perception.repairedCount();
            SirDocument sir = perception.sir();

            SirCatalogMapper.MappingOutcome mapping = catalogMapper.map(sir, width, height);
            if (mapping.nodes().isEmpty()) {
                throw new VisionException(VisionConstants.ERR_VALIDATION_FAILED,
                        "SIR 映射后无可用 Catalog 节点（unmapped=" + mapping.unmapped().size() + "）");
            }
            String dataUrl = imageDataUrl(type, imageBytes);
            VlmRepairProposal repairProposal = new VlmRepairProposal(
                    vlmPort, settings, List.of(dataUrl), "vision-repair-" + runId, "vision");
            VisionDocumentCompiler.CompileOutcome compileOutcome = documentCompiler.compile(mapping.nodes(), repairProposal);
            repairCount += compileOutcome.repairRounds();
            if (!compileOutcome.ok()) {
                List<String> errors = compileOutcome.errors();
                String detail = errors.isEmpty() ? "未知校验错误"
                        : String.join("; ", errors.subList(0, Math.min(3, errors.size())));
                throw new VisionException(VisionConstants.ERR_VALIDATION_FAILED, "UI Document 编译/校验失败: " + detail);
            }
            List<AiGeneratedNode> finalNodes = new ArrayList<>(compileOutcome.nodes());
            JsonNode document = compileOutcome.compiledDocument();

            boolean referenceDecodable = VisionImageMetrics.decode(imageBytes) != null;
            VisionDiffLoop.DiffOutcome diffOutcome = null;
            if (command.generatePreview()) {
                if (referenceDecodable) {
                    diffOutcome = diffLoop.iterate(runId, imageBytes, finalNodes,
                            (round, nodesForRound) -> previewService.render(tenantId, runId + ":r" + round,
                                    "desktop", nodesForRound, VisionViewport.desktop()),
                            settings);
                    finalNodes = new ArrayList<>(diffOutcome.nodes());
                } else {
                    DraftRenderResult render = previewService.render(tenantId, runId + ":r0", "desktop",
                            finalNodes, VisionViewport.desktop());
                    diffOutcome = new VisionDiffLoop.DiffOutcome(finalNodes,
                            render == null ? null : render.png(), 0d, 0d, 0, false, true,
                            "reference-undecodable", List.of(), render);
                }
            }

            Map<String, Object> multiViewport = null;
            if (command.multiViewport() && command.generatePreview()) {
                multiViewport = renderMultiViewports(tenantId, runId, finalNodes, imageBytes, referenceDecodable);
            }

            VisionImageMetrics.SsimResult finalSsim = null;
            if (diffOutcome != null && diffOutcome.finalPng() != null && referenceDecodable) {
                try {
                    finalSsim = VisionImageMetrics.ssim(imageBytes, diffOutcome.finalPng());
                } catch (RuntimeException e) {
                    log.warn("[StudioAiVision][run] 最终 SSIM 计算失败: {}", safe(e.getMessage()));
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
            Map<String, Object> judge = fidelityEvaluator.judge(fidelity, null);
            long latencyMs = elapsedMs(startedNanos);
            Map<String, Object> perceptionSummary = new LinkedHashMap<>();
            perceptionSummary.put("sir", sir.getPerception());
            perceptionSummary.put("vlmCalls", perception.vlmCalls());
            perceptionSummary.put("truncationRetries", perception.truncationRetries());
            perceptionSummary.put("splitCount", perception.splitCount());
            perceptionSummary.put("repairedCount", perception.repairedCount());
            perceptionSummary.put("chunkingDegraded", perception.chunkingDegraded());
            perceptionSummary.put("ocrEngine", perception.ocrEngine());
            perceptionSummary.put("ocrDegraded", perception.ocrDegraded());
            perceptionSummary.put("ocrNote", perception.ocrNote());
            perceptionSummary.put("warnings", perception.warnings());
            Map<String, Object> usage = new LinkedHashMap<>();
            usage.put("promptTokens", promptTokens);
            usage.put("completionTokens", completionTokens);
            usage.put("vlmCalls", perception.vlmCalls());
            usage.put("repairCount", repairCount);
            usage.put("latencyMs", latencyMs);

            // 20261228-chenweihua STUDIO-AI-21 OI-1：传 pageId 时落标准草稿 + 签发并排预览可重复 token；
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
                                draftPrompt(instruction, "视觉复刻（图片）"), "{}", "{}", 8192);
                        AiGenerationResult draftResult = new AiGenerationResult(
                                AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, List.copyOf(finalNodes), List.of());
                        StudioAiDraft draft = draftApplicationService.createDraft(
                                tenantId,
                                command.userId() == null ? 0L : command.userId(),
                                command.admin(),
                                command.pageId(),
                                draftProviderId(modelKey, "vision-clone"),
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
                    log.warn("[StudioAiVision][run] 落库草稿失败 runId={} pageId={}: {}",
                            runId, command.pageId(), draftError);
                }
                if (previewService != null) {
                    try {
                        DraftPreviewService.PreviewSession preview = previewService.publishForUi(
                                tenantId, finalNodes, VisionViewport.desktop());
                        previewToken = preview.token();
                    } catch (RuntimeException e) {
                        log.warn("[StudioAiVision][run] 签发并排预览 token 失败 runId={}: {}",
                                runId, safe(e.getMessage()));
                    }
                }
            }

            VisionRunResult result = new VisionRunResult(runId, "SUCCEEDED", String.valueOf(asset.getId()),
                    modelKey, perception.endpoint(), perception.model(), sir, mapping, List.copyOf(finalNodes),
                    document, compileOutcome.repairRounds(), compileOutcome.repaired(), diffOutcome,
                    multiViewport, fidelity, judge, perceptionSummary, usage, latencyMs,
                    draftId, previewToken, draftError);
            finishRunSuccess(run, result, promptTokens, completionTokens, repairCount, latencyMs);
            log.info("[StudioAiVision][run] 完成 runId={} assetId={} model={} nodes={} ssim={} rounds={} converged={} method={} latency={}ms",
                    runId, asset.getId(), modelKey, finalNodes.size(),
                    diffOutcome == null ? null : diffOutcome.finalSsim(),
                    diffOutcome == null ? null : diffOutcome.rounds(),
                    diffOutcome == null ? null : diffOutcome.converged(),
                    lastRender == null ? "not-rendered" : lastRender.method(), latencyMs);
            return result;
        } catch (VisionException e) {
            finishRunFailure(run, e.code(), modelKey, promptTokens, completionTokens, repairCount,
                    elapsedMs(startedNanos));
            throw e;
        } catch (RuntimeException e) {
            finishRunFailure(run, VisionConstants.ERR_INTERNAL, modelKey, promptTokens, completionTokens,
                    repairCount, elapsedMs(startedNanos));
            log.warn("[StudioAiVision][run] 视觉复刻异常: {}", safe(e.getMessage()));
            throw new VisionException(VisionConstants.ERR_INTERNAL, "视觉复刻失败: " + safe(e.getMessage()));
        }
    }

    /**
     * 20261228-chenweihua STUDIO-AI-15：按 runId 查询视觉复刻 run 记录（只读摘要）。
     * 必须显式校验租户、intent=CLONE_IMAGE 与归属（非管理员仅可读本人发起的 run），
     * 越权/跨租户/非本 intent 一律按不存在处理（不泄露记录是否存在）。
     */
    public Map<String, Object> getRunOwned(String tenantId, Long userId, boolean admin, String runId) {
        if (runId == null || runId.isBlank()) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "runId 不能为空");
        }
        if (userId == null) {
            throw new VisionException(VisionConstants.ERR_BAD_REQUEST, "缺少当前用户身份");
        }
        if (generationRepository == null) {
            throw new VisionException(VisionConstants.ERR_RUN_NOT_FOUND, "运行记录服务不可用");
        }
        StudioAiGeneration run = generationRepository.selectByRunId(runId.trim());
        if (run == null || !GenerationIntent.CLONE_IMAGE.name().equals(run.getIntent())) {
            throw new VisionException(VisionConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
        String runTenant = extractTenant(run.getRequestSummaryJson());
        if (tenantId != null && !tenantId.isBlank() && runTenant != null && !tenantId.trim().equals(runTenant)) {
            throw new VisionException(VisionConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
        if (!admin && !isRunOwner(run, userId)) {
            throw new VisionException(VisionConstants.ERR_RUN_NOT_FOUND, "运行记录不存在或无权访问");
        }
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
        out.put("createTime", run.getCreateTime() == null ? null : run.getCreateTime().toString());
        out.put("updateTime", run.getUpdateTime() == null ? null : run.getUpdateTime().toString());
        return out;
    }

    private static boolean isRunOwner(StudioAiGeneration run, Long userId) {
        String uid = String.valueOf(userId);
        return uid.equals(run.getCreatedBy()) || uid.equals(run.getUserId());
    }

    private static String extractTenant(String requestSummaryJson) {
        if (requestSummaryJson == null || requestSummaryJson.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(requestSummaryJson);
            JsonNode tenant = node == null ? null : node.get("tenantId");
            if (tenant == null || tenant.isNull()) {
                return null;
            }
            String value = tenant.asText("");
            return value.isBlank() ? null : value.trim();
        } catch (Exception e) {
            return null;
        }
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

    private Map<String, Object> renderMultiViewports(String tenantId, String runId, List<AiGeneratedNode> nodes,
                                                     byte[] referenceImage, boolean referenceDecodable) {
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
                } else if (render.png() != null && referenceDecodable) {
                    try {
                        VisionImageMetrics.SsimResult scaled = VisionImageMetrics.ssim(referenceImage, render.png());
                        info.put("ssim", round4(scaled.ssim()));
                        info.put("pixelDiffRatio", round4(scaled.pixelDiffRatio()));
                        info.put("scaled", scaled.scaled());
                        info.put("scaleFactor", round4(scaled.scaleFactor()));
                    } catch (RuntimeException e) {
                        info.put("ssimError", safe(e.getMessage()));
                    }
                }
            }
            out.put(vp.label(), info);
        }
        return out;
    }

    private StudioAiGeneration insertRun(VisionRunCommand command, String tenantId, String runId,
                                         StudioVisionAsset asset) {
        if (generationRepository == null) {
            return null;
        }
        Map<String, Object> requestSummary = new LinkedHashMap<>();
        requestSummary.put("tenantId", tenantId);
        requestSummary.put("source", "image");
        requestSummary.put("assetId", String.valueOf(asset.getId()));
        requestSummary.put("format", asset.getFormat());
        requestSummary.put("width", asset.getWidth());
        requestSummary.put("height", asset.getHeight());
        requestSummary.put("sha256", asset.getSha256());
        String instruction = command.instruction() == null ? "" : command.instruction();
        requestSummary.put("instructionDigest", sha256Hex(instruction));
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
                .setIntent(GenerationIntent.CLONE_IMAGE.name())
                .setStatus("RUNNING")
                .setReferenceType("IMAGE")
                .setReferenceRef(String.valueOf(asset.getId()))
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
            log.warn("[StudioAiVision][run] run 记录插入失败（不阻断主流程）: {}", safe(e.getMessage()));
            return null;
        }
    }

    private void finishRunSuccess(StudioAiGeneration run, VisionRunResult result, int promptTokens,
                                  int completionTokens, int repairCount, long latencyMs) {
        if (run == null || generationRepository == null) {
            return;
        }
        Map<String, Object> resultSummary = new LinkedHashMap<>();
        resultSummary.put("nodeCount", result.nodes().size());
        resultSummary.put("compileRepairRounds", result.compileRepairRounds());
        resultSummary.put("compileRepaired", result.compileRepaired());
        resultSummary.put("perception", result.perceptionSummary());
        if (result.diffOutcome() != null) {
            Map<String, Object> diff = new LinkedHashMap<>();
            diff.put("initialSsim", result.diffOutcome().initialSsim());
            diff.put("finalSsim", result.diffOutcome().finalSsim());
            diff.put("rounds", result.diffOutcome().rounds());
            diff.put("converged", result.diffOutcome().converged());
            diff.put("stabilized", result.diffOutcome().stabilized());
            diff.put("stopReason", result.diffOutcome().stopReason());
            if (result.diffOutcome().lastRender() != null) {
                diff.put("renderMethod", result.diffOutcome().lastRender().method());
                diff.put("renderPlaywrightUsed", result.diffOutcome().lastRender().playwrightUsed());
            }
            resultSummary.put("diff", diff);
        }
        resultSummary.put("multiViewport", result.multiViewport());
        if (result.draftId() != null && !result.draftId().isBlank()) {
            resultSummary.put("draftId", result.draftId());
        }
        try {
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
            log.warn("[StudioAiVision][run] run 成功状态回写失败（不阻断返回）: {}", safe(e.getMessage()));
        }
    }

    private void finishRunFailure(StudioAiGeneration run, String errorCode, String modelKey, int promptTokens,
                                  int completionTokens, int repairCount, long latencyMs) {
        if (run == null || generationRepository == null) {
            return;
        }
        try {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("stage", "failed");
            summary.put("errorCode", errorCode);
            run.setStatus("FAILED")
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
            log.warn("[StudioAiVision][run] run 失败状态回写失败: {}", safe(e.getMessage()));
        }
    }

    private static String imageDataUrl(VisionImageType type, byte[] bytes) {
        return "data:" + type.mimeType() + ";base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "unavailable";
        }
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
        String cleaned = message.replaceAll("data:image/[A-Za-z0-9.+-]+;base64,[A-Za-z0-9+/=]+", "[image]")
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._-]+", "Bearer [redacted]");
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }
}
