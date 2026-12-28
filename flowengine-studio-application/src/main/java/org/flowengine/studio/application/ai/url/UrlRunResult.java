package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import org.flowengine.studio.application.ai.vision.diff.VisionDiffLoop;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.metrics.VisionFidelityEvaluator;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 复刻运行结果（结构化摘要；不含响应原文/cookie/密钥/data URL）。
 */
public record UrlRunResult(
        String runId,
        String status,
        String requestedUrl,
        String finalUrl,
        String modelKey,
        String endpoint,
        String model,
        String mode,
        boolean degraded,
        SirDocument sir,
        SirCatalogMapper.MappingOutcome mapping,
        List<AiGeneratedNode> nodes,
        JsonNode compiledDocument,
        int compileRepairRounds,
        boolean compileRepaired,
        VisionDiffLoop.DiffOutcome diffOutcome,
        Map<String, Object> multiViewport,
        VisionFidelityEvaluator.FidelityReport fidelity,
        Map<String, Object> fidelityJudge,
        Map<String, Object> perceptionSummary,
        Map<String, Object> usage,
        long latencyMs,
        /** 20261228-chenweihua STUDIO-AI-22 OI-1：clone 落库草稿 id（未传 pageId/草稿失败时为空）。 */
        String draftId,
        /** 20261228-chenweihua STUDIO-AI-22 OI-1：并排预览可重复 token（仅 API 响应返回，绝不入库/摘要）。 */
        String previewToken,
        /** 20261228-chenweihua STUDIO-AI-22 OI-1：草稿创建失败的脱敏原因（仅用于诊断，不伪造成功）。 */
        String draftError
) {

    /** 兼容既有 22 参构造（不落草稿/无附加预览上下文，供单测与评测脚本复用）。 */
    public UrlRunResult(String runId, String status, String requestedUrl, String finalUrl, String modelKey,
                        String endpoint, String model, String mode, boolean degraded, SirDocument sir,
                        SirCatalogMapper.MappingOutcome mapping, List<AiGeneratedNode> nodes,
                        JsonNode compiledDocument, int compileRepairRounds, boolean compileRepaired,
                        VisionDiffLoop.DiffOutcome diffOutcome, Map<String, Object> multiViewport,
                        VisionFidelityEvaluator.FidelityReport fidelity, Map<String, Object> fidelityJudge,
                        Map<String, Object> perceptionSummary, Map<String, Object> usage, long latencyMs) {
        this(runId, status, requestedUrl, finalUrl, modelKey, endpoint, model, mode, degraded, sir, mapping,
                nodes, compiledDocument, compileRepairRounds, compileRepaired, diffOutcome, multiViewport,
                fidelity, fidelityJudge, perceptionSummary, usage, latencyMs, null, null, null);
    }

    /** 结果摘要（写入 run.resultSummaryJson / API 响应；绝不含响应原文、cookie、token、预览 token 或截图 base64）。 */
    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", runId);
        out.put("status", status);
        out.put("requestedUrl", requestedUrl);
        out.put("finalUrl", finalUrl);
        out.put("modelKey", modelKey);
        out.put("endpoint", endpoint);
        out.put("model", model);
        out.put("mode", mode);
        out.put("degraded", degraded);
        out.put("latencyMs", latencyMs);
        out.put("nodeCount", nodes == null ? 0 : nodes.size());
        out.put("compileRepairRounds", compileRepairRounds);
        out.put("compileRepaired", compileRepaired);
        out.put("perception", perceptionSummary);
        out.put("usage", usage);
        if (mapping != null) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("totalElements", mapping.totalElements());
            map.put("mappedElements", mapping.mappedElements());
            map.put("mappingCoverage", mapping.mappingCoverage());
            map.put("typeCounts", mapping.typeCounts());
            map.put("unmapped", mapping.unmapped().stream().map(u -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("elementId", u.elementId());
                item.put("catalogType", u.catalogType());
                item.put("reason", u.reason());
                item.put("suggestion", u.suggestion());
                return item;
            }).toList());
            out.put("mapping", map);
        }
        if (diffOutcome != null) {
            Map<String, Object> diff = new LinkedHashMap<>();
            diff.put("initialSsim", diffOutcome.initialSsim());
            diff.put("finalSsim", diffOutcome.finalSsim());
            diff.put("rounds", diffOutcome.rounds());
            diff.put("converged", diffOutcome.converged());
            diff.put("stabilized", diffOutcome.stabilized());
            diff.put("stopReason", diffOutcome.stopReason());
            List<Map<String, Object>> rounds = new ArrayList<>();
            for (VisionDiffLoop.RoundRecord record : diffOutcome.roundRecords()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("round", record.round());
                item.put("ssim", record.ssim());
                item.put("delta", record.delta());
                item.put("pixelDiffRatio", record.pixelDiffRatio());
                item.put("patchedNodeIds", record.patchedNodeIds());
                item.put("accepted", record.accepted());
                item.put("renderMethod", record.renderMethod());
                item.put("worstTiles", record.worstTiles());
                rounds.add(item);
            }
            diff.put("roundRecords", rounds);
            if (diffOutcome.lastRender() != null) {
                diff.put("renderMethod", diffOutcome.lastRender().method());
                diff.put("renderPlaywrightUsed", diffOutcome.lastRender().playwrightUsed());
                diff.put("renderOk", diffOutcome.lastRender().ok());
                diff.put("renderMetadata", diffOutcome.lastRender().metadata());
            }
            out.put("diff", diff);
        }
        out.put("multiViewport", multiViewport);
        if (fidelity != null) {
            out.put("fidelity", fidelity);
        }
        out.put("fidelityJudge", fidelityJudge);
        if (draftId != null && !draftId.isBlank()) {
            out.put("draftId", draftId);
        }
        return out;
    }
}
