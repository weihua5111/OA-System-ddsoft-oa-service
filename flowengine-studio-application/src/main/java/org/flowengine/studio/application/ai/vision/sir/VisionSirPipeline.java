package org.flowengine.studio.application.ai.vision.sir;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionConstants;
import org.flowengine.studio.application.ai.vision.VisionException;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.application.ai.vision.upload.VisionImageType;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP2：OCR + VLM 分块感知管线 → SIR。
 * <ul>
 *   <li>OCR（PaddleOCR/EasyOCR 可插拔）优先，VLM 做组件/图表语义与文本校验补漏；</li>
 *   <li>长图/整页按纵轴分块后逐块请求 VLM，合并时偏移 bbox 与 id；</li>
 *   <li>截断检测：finishReason=length / 不完整 JSON 触发分片重试（二分块）或修复重试，仍失败抛 SIR_TRUNCATED/SIR_INVALID_JSON；</li>
 *   <li>请求/摘要/日志不保存原图 base64。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VisionSirPipeline {

    private final VisionVlmPort vlmPort;
    private final VisionOcrPort ocrPort;
    private final VisionSettings settings;

    public record PerceptionOutcome(
            SirDocument sir,
            String modelKey,
            String endpoint,
            String model,
            int vlmCalls,
            int promptTokens,
            int completionTokens,
            int truncationRetries,
            int splitCount,
            int repairedCount,
            boolean chunkingDegraded,
            String ocrEngine,
            boolean ocrDegraded,
            String ocrNote,
            List<String> warnings,
            List<Map<String, Object>> chunkInfos
    ) {
    }

    public PerceptionOutcome perceive(byte[] imageBytes, VisionImageType type, int imageWidth, int imageHeight,
                                      String assetId, String sha256, String instruction) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new VisionException(VisionConstants.ERR_CORRUPT_IMAGE, "待识别图片为空");
        }
        Accumulator acc = new Accumulator();
        acc.imageWidth = imageWidth;
        acc.imageHeight = imageHeight;
        acc.type = type;
        acc.originalBytes = imageBytes;
        acc.instruction = instruction;
        acc.correlationId = assetId == null ? "vision" : "vision-" + assetId;
        int chunkHeight = settings.getChunkHeight() <= 0 ? imageHeight : Math.min(imageHeight, settings.getChunkHeight());
        boolean needsMulti = imageHeight > chunkHeight;
        boolean canSlice = VisionImageSlicer.canSlice(type);
        List<SirDocument.Section> sections;
        List<SirDocument.Unmapped> unmapped = new ArrayList<>();
        String title = null;
        String archetype = null;
        List<SirDocument.Tokens> tokenList = new ArrayList<>();
        if (needsMulti && !canSlice) {
            acc.chunkingDegraded = true;
            acc.warnings.add("当前格式 " + type.name() + " 不支持服务端长图切片（JDK 无内置解码器），按单块整图请求 VLM");
            ChunkOutcome only = processRange(0, imageHeight, "c0", 0, acc);
            sections = only.sections;
            unmapped = only.unmapped;
            title = only.pageTitle;
            archetype = only.pageArchetype;
            tokenList = only.tokensList;
        } else if (!needsMulti) {
            ChunkOutcome only = processRange(0, imageHeight, "c0", 0, acc);
            sections = only.sections;
            unmapped = only.unmapped;
            title = only.pageTitle;
            archetype = only.pageArchetype;
            tokenList = only.tokensList;
        } else {
            sections = new ArrayList<>();
            int chunkIndex = 0;
            int totalChunks = (int) Math.ceil((double) imageHeight / chunkHeight);
            for (int y = 0; y < imageHeight; y += chunkHeight) {
                int yEnd = Math.min(imageHeight, y + chunkHeight);
                ChunkOutcome part = processRange(y, yEnd, "c" + chunkIndex, 0, acc);
                sections.addAll(part.sections);
                unmapped.addAll(part.unmapped);
                if (title == null) {
                    title = part.pageTitle;
                }
                if (archetype == null) {
                    archetype = part.pageArchetype;
                }
                tokenList.addAll(part.tokensList);
                acc.chunkInfos.get(acc.chunkInfos.size() - 1).put("ofChunks", totalChunks);
                chunkIndex++;
            }
        }
        if (sections.isEmpty()) {
            throw new VisionException(VisionConstants.ERR_SIR_INVALID, "感知结果未生成任何 SIR section");
        }
        SirDocument sir = new SirDocument()
                .setSirVersion(VisionConstants.SIR_VERSION)
                .setSource(new SirDocument.Source()
                        .setType("IMAGE")
                        .setAssetId(assetId)
                        .setFormat(type.name())
                        .setSha256(sha256)
                        .setViewport(new SirDocument.Source.Viewport().setWidth(imageWidth).setHeight(imageHeight))
                        .setChunking(chunkingInfo(acc, imageHeight, chunkHeight, needsMulti && canSlice)))
                .setPage(new SirDocument.Page()
                        .setTitle(title != null ? title : (archetype == null ? "页面复刻" : archetype))
                        .setArchetype(archetype))
                .setTokens(mergeTokens(tokenList))
                .setSections(sections)
                .setUnmapped(unmapped)
                .setPerception(perceptionMap(acc));
        String modelKey = acc.primaryModelKey();
        log.info("[StudioAiVision][sir] assetId={} sections={} children={} vlmCalls={} splitRetries={} repairRetries={} ocrDegraded={} model={} warnings={}",
                assetId, sir.getSections().size(), sir.childCount(), acc.vlmCalls, acc.splitCount,
                acc.repairedCount, acc.ocrDegraded, modelKey, sir.getPerception().get("warnings"));
        return new PerceptionOutcome(sir, modelKey, acc.endpoint, acc.model, acc.vlmCalls, acc.promptTokens,
                acc.completionTokens, acc.truncationRetries, acc.splitCount, acc.repairedCount,
                acc.chunkingDegraded, acc.ocrEngine, acc.ocrDegraded, acc.ocrNote, acc.warnings, acc.chunkInfos);
    }

    private ChunkOutcome processRange(int yStart, int yEnd, String label, int depth, Accumulator acc) {
        int localHeight = Math.max(1, yEnd - yStart);
        boolean fullImage = yStart == 0 && yEnd == acc.imageHeight;
        byte[] slice = VisionImageSlicer.sliceToPng(acc.originalBytes, yStart, yEnd, fullImage);
        VisionOcrPort.OcrResult ocr = safeOcr(slice, acc.imageWidth, localHeight, acc);
        List<String> ocrTexts = ocr.degraded() ? List.of() : ocr.texts().stream().map(t -> {
            // OCR 分块坐标：调用方按整图纵坐标标注（ExternalOcrAdapter 自身不知道偏移）
            return t;
        }).toList();
        if (!ocr.degraded()) {
            // 文本块 bbox 加上 yStart 偏移后再作为提示（更利于整图定位）
            ocrTexts = ocr.texts();
        }
        String prompt = VisionPromptBuilder.chunkPrompt(acc.nextChunkIndex(), 1, acc.imageWidth, localHeight,
                yStart, acc.instruction, ocrTexts);
        VisionVlmPort.VlmResult result;
        VisionException modelError = null;
        try {
            result = callVlm(slice, prompt, acc, label, depth);
        } catch (VisionException e) {
            if (VisionConstants.ERR_MODEL_TRUNCATED.equals(e.code())) {
                result = null;
                modelError = e;
            } else {
                throw e;
            }
        }
        acc.vlmCalls++;
        if (result != null) {
            acc.promptTokens += Math.max(0, result.promptTokens());
            acc.completionTokens += Math.max(0, result.completionTokens());
            acc.recordModel(result.endpoint(), result.model());
        }
        String content = result == null ? null : result.content();
        String finishReason = result == null ? "length" : result.finishReason();
        SirParser.ChunkParseResult parsed = result == null
                ? new SirParser.ChunkParseResult(false, true, true, "模型输出被截断", null, null)
                : SirParser.parse(content, acc.imageWidth, localHeight, label);
        boolean truncated = result == null || result.truncated() || parsed.truncated;
        Map<String, Object> chunkInfo = baseChunkInfo(label, yStart, localHeight, result, ocr);
        chunkInfo.put("truncated", truncated || !parsed.ok);

        // 1) 截断或非法 JSON：优先二分块重试（更小的输出预算），深度受限
        boolean canSplit = VisionImageSlicer.canSlice(acc.type) && localHeight > Math.max(80, settings.getChunkMinHeight())
                && depth < 4;
        if ((!parsed.ok || truncated) && canSplit) {
            int mid = yStart + localHeight / 2;
            acc.truncationRetries++;
            acc.splitCount++;
            chunkInfo.put("split", true);
            chunkInfo.put("splitReason", truncated ? "TRUNCATED" : "INVALID_JSON");
            acc.chunkInfos.add(chunkInfo);
            log.info("[StudioAiVision][sir] chunk {} y=[{},{}) {} -> 二分块重试 [{},{}) + [{},{})",
                    label, yStart, yEnd, truncated ? "truncated" : "invalid-json", yStart, mid, mid, yEnd);
            ChunkOutcome top = processRange(yStart, mid, label + "a", depth + 1, acc);
            ChunkOutcome bottom = processRange(mid, yEnd, label + "b", depth + 1, acc);
            return ChunkOutcome.merge(top, bottom);
        }
        // 2) 非法/截断但无法再分片：修复重试 1 次（要求完整紧凑 JSON）
        if (!parsed.ok || truncated) {
            if (result != null) {
                acc.repairedCount++;
                acc.truncationRetries++;
                String repairPrompt = VisionPromptBuilder.repairJsonPrompt(content,
                        parsed.message == null ? (truncated ? "输出被截断" : "JSON 非法") : parsed.message);
                VisionVlmPort.VlmResult retry = null;
                try {
                    retry = callVlm(slice, repairPrompt, acc, label + "r", depth);
                    acc.vlmCalls++;
                    acc.promptTokens += Math.max(0, retry.promptTokens());
                    acc.completionTokens += Math.max(0, retry.completionTokens());
                    acc.recordModel(retry.endpoint(), retry.model());
                } catch (VisionException retryError) {
                    if (!VisionConstants.ERR_MODEL_TRUNCATED.equals(retryError.code())) {
                        throw retryError;
                    }
                }
                if (retry != null) {
                    SirParser.ChunkParseResult second = SirParser.parse(retry.content(), acc.imageWidth, localHeight, label);
                    if (second.ok && !retry.truncated() && !second.truncated) {
                        parsed = second;
                        truncated = false;
                        chunkInfo.put("repaired", true);
                        chunkInfo.put("finishReason", retry.finishReason());
                    }
                }
            }
        }
        if (!parsed.ok || truncated) {
            acc.chunkInfos.add(chunkInfo);
            boolean wasTruncated = truncated || parsed.truncated || (modelError != null);
            throw new VisionException(wasTruncated ? VisionConstants.ERR_SIR_TRUNCATED : VisionConstants.ERR_SIR_INVALID,
                    "SIR 生成失败（" + (wasTruncated ? "模型输出截断" : "JSON 无法修复") + "）: "
                            + (parsed.message == null ? finishReason : parsed.message), wasTruncated);
        }
        acc.chunkInfos.add(chunkInfo);
        // 3) 合并偏移到整图坐标（递归嵌套 children）
        for (SirDocument.Section section : parsed.sections) {
            shiftBbox(section.getBbox(), yStart);
            if (section.getChildren() == null) {
                section.setChildren(new ArrayList<>());
            }
            for (SirDocument.Child child : section.getChildren()) {
                shiftChildBboxes(child, yStart);
            }
        }
        // 4) OCR 文本校验/补漏（若 VLM 输出遗漏 OCR 文本则补 text 子项）
        if (!ocr.degraded() && !ocr.blocks().isEmpty()) {
            mergeOcrBlocks(parsed.sections, ocr.blocks(), yStart, localHeight);
        }
        // 5) 20261227-chenweihua 文本补漏第二遍（VLM 逐字核对，仅追加缺失文本/占位符；记录调用与 token）
        if (settings.isTextAuditEnabled()) {
            Map<String, Object> auditInfo = auditTexts(slice, acc, parsed.sections, yStart, localHeight, label, depth);
            chunkInfo.putAll(auditInfo);
        }
        if (!parsed.warnings.isEmpty()) {
            acc.warnings.addAll(parsed.warnings);
        }
        return new ChunkOutcome(parsed.sections, parsed.unmapped, parsed.pageTitle, parsed.pageArchetype,
                parsed.tokensList);
    }

    private VisionVlmPort.VlmResult callVlm(byte[] sliceBytes, String prompt, Accumulator acc, String label, int depth) {
        String dataUrl = dataUrl(sliceBytes);
        VisionVlmPort.VlmRequest request = new VisionVlmPort.VlmRequest(
                "vision",
                VisionPromptBuilder.SYSTEM_PROMPT,
                prompt,
                List.of(dataUrl),
                settings.getVlmMaxTokens(),
                0.1d,
                acc.correlationId + "#" + label + (depth > 0 ? "-d" + depth : ""));
        return vlmPort.complete(request);
    }

    private VisionOcrPort.OcrResult safeOcr(byte[] sliceBytes, int width, int height, Accumulator acc) {
        if (ocrPort == null) {
            acc.noteOcr(new VisionOcrPort.OcrResult(List.of(), "unavailable", true, "未配置 OCR 端口，降级为 VLM 文本抽取"));
            return acc.lastOcr;
        }
        VisionOcrPort.OcrResult result;
        try {
            result = ocrPort.recognize(sliceBytes, width, height);
        } catch (RuntimeException e) {
            result = VisionOcrPort.OcrResult.degraded("OCR 调用异常，降级为 VLM 文本抽取: " + e.getMessage());
        }
        if (result == null) {
            result = VisionOcrPort.OcrResult.degraded("OCR 无返回，降级为 VLM 文本抽取");
        }
        acc.noteOcr(result);
        return result;
    }

    private static void mergeOcrBlocks(List<SirDocument.Section> sections, List<VisionOcrPort.OcrBlock> blocks,
                                       int yStart, int localHeight) {
        Set<String> existing = new LinkedHashSet<>();
        for (SirDocument.Section section : sections) {
            for (SirDocument.Child child : section.getChildren()) {
                if (child.getText() != null) {
                    existing.add(normalize(child.getText()));
                }
            }
        }
        int added = 0;
        for (VisionOcrPort.OcrBlock block : blocks) {
            String normalized = normalize(block.text());
            if (normalized.isEmpty()) {
                continue;
            }
            boolean covered = false;
            for (String text : existing) {
                if (text.contains(normalized) || normalized.contains(text)) {
                    covered = true;
                    break;
                }
            }
            if (covered) {
                continue;
            }
            added++;
            double[] bbox = block.bbox() == null || block.bbox().length < 4
                    ? new double[]{16, yStart + 16, 160, 24}
                    : new double[]{block.bbox()[0], block.bbox()[1] + yStart, block.bbox()[2], block.bbox()[3]};
            SirDocument.Section target = pickSection(sections, bbox);
            if (target == null) {
                target = new SirDocument.Section()
                        .setId("ocr-s" + added)
                        .setRole("content")
                        .setLayout(new SirDocument.Layout().setType("column"))
                        .setBbox(new double[]{0, yStart, 1440, localHeight})
                        .setChildren(new ArrayList<>());
                sections.add(target);
            }
            if (target.getChildren() == null) {
                target.setChildren(new ArrayList<>());
            }
            target.getChildren().add(new SirDocument.Child()
                    .setId(target.getId() + "-ocr" + added)
                    .setCatalogType("text")
                    .setText(block.text().trim())
                    .setConfidence(Math.min(0.99d, Math.max(0.4d, block.confidence() * 0.9d)))
                    .setBbox(bbox)
                    .setTextSource("ocr"));
            existing.add(normalized);
        }
    }

    private static SirDocument.Section pickSection(List<SirDocument.Section> sections, double[] bbox) {
        double centerY = bbox[1] + bbox[3] / 2.0;
        for (SirDocument.Section section : sections) {
            double[] sb = section.getBbox();
            if (sb != null && sb.length >= 4 && centerY >= sb[1] && centerY <= sb[1] + sb[3]) {
                return section;
            }
        }
        return sections.isEmpty() ? null : sections.get(sections.size() - 1);
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private static void shiftBbox(double[] bbox, int yOffset) {
        if (bbox == null || bbox.length < 4 || yOffset == 0) {
            return;
        }
        bbox[1] = bbox[1] + yOffset;
    }

    private static void shiftChildBboxes(SirDocument.Child child, int yOffset) {
        if (child == null) {
            return;
        }
        shiftBbox(child.getBbox(), yOffset);
        if (child.getChildren() != null) {
            for (SirDocument.Child nested : child.getChildren()) {
                shiftChildBboxes(nested, yOffset);
            }
        }
    }

    /** 20261227-chenweihua：第二遍 VLM 文本补漏；失败/解析异常只记告警，不阻断主链路。 */
    private Map<String, Object> auditTexts(byte[] slice, Accumulator acc, List<SirDocument.Section> sections,
                                           int yStart, int localHeight, String label, int depth) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("textAuditStatus", "skipped");
        VisionVlmPort.VlmResult result;
        try {
            String prompt = VisionPromptBuilder.textAuditPrompt(acc.imageWidth, localHeight);
            result = callVlm(slice, prompt, acc, label + "ta", depth);
        } catch (VisionException e) {
            acc.warnings.add("文本补漏 VLM 调用失败: " + (e.getMessage() == null ? e.code() : e.getMessage()));
            info.put("textAuditStatus", "call-failed");
            return info;
        }
        acc.vlmCalls++;
        acc.textAuditCalls++;
        if (result != null) {
            acc.promptTokens += Math.max(0, result.promptTokens());
            acc.completionTokens += Math.max(0, result.completionTokens());
            acc.recordModel(result.endpoint(), result.model());
        }
        info.put("textAuditPromptTokens", result == null ? 0 : Math.max(0, result.promptTokens()));
        info.put("textAuditCompletionTokens", result == null ? 0 : Math.max(0, result.completionTokens()));
        if (result == null || result.truncated()) {
            acc.warnings.add("文本补漏无有效输出");
            info.put("textAuditStatus", "no-response");
            return info;
        }
        SirParser.TextAuditResult audit = SirParser.parseTextAudit(result.content());
        if (!audit.ok) {
            acc.warnings.add("文本补漏解析失败: " + audit.message);
            info.put("textAuditStatus", "unparsed");
            return info;
        }
        int added = mergeAuditTexts(sections, audit.items, yStart, acc);
        acc.textAuditTextsAdded += added;
        info.put("textAuditStatus", "ok");
        info.put("textAuditItems", audit.items.size());
        info.put("textAuditTextsAdded", added);
        return info;
    }

    private static final int MAX_TEXT_AUDIT_ADDED = 160;

    private static int mergeAuditTexts(List<SirDocument.Section> sections, List<SirParser.AuditText> items,
                                       int yStart, Accumulator acc) {
        List<SirDocument.Child> existingChildren = new ArrayList<>();
        for (SirDocument.Section section : sections) {
            SirDocument.collectDescendants(section.getChildren(), existingChildren);
        }
        List<String> existingTexts = new ArrayList<>();
        for (SirDocument.Child child : existingChildren) {
            if (child.getText() != null && !child.getText().isBlank()) {
                existingTexts.add(normalize(child.getText()));
            }
        }
        int added = 0;
        int counter = 0;
        for (SirParser.AuditText item : items) {
            if (added >= MAX_TEXT_AUDIT_ADDED || item == null || item.text() == null || item.text().isBlank()) {
                continue;
            }
            String text = item.text().trim();
            String normalized = normalize(text);
            if (normalized.isEmpty() || isRepresented(existingTexts, normalized)) {
                continue;
            }
            double[] bbox = item.bbox();
            if (bbox == null || bbox.length < 4) {
                continue;
            }
            double[] positioned = new double[]{bbox[0], bbox[1] + yStart, bbox[2], bbox[3]};
            clampFullImageRect(positioned, acc.imageWidth, acc.imageHeight);
            // 1) 命中已有表单控件时补 props.placeholder（不新增节点，避免遮挡）
            SirDocument.Child control = findOverlappingControl(existingChildren, positioned);
            if (control != null && (control.getProps() == null || !control.getProps().containsKey("placeholder"))) {
                if (control.getProps() == null) {
                    control.setProps(new LinkedHashMap<>());
                }
                control.getProps().put("placeholder", text);
                existingTexts.add(normalized);
                added++;
                acc.textAuditTextsEnriched++;
                continue;
            }
            SirDocument.Section target = pickSection(sections, positioned);
            if (target == null) {
                target = new SirDocument.Section()
                        .setId("audit-s" + (++counter))
                        .setRole("content")
                        .setLayout(new SirDocument.Layout().setType("column"))
                        .setBbox(new double[]{0, yStart, Math.max(1, acc.imageWidth), Math.max(1, acc.imageHeight)})
                        .setChildren(new ArrayList<>());
                sections.add(target);
            }
            if (target.getChildren() == null) {
                target.setChildren(new ArrayList<>());
            }
            SirDocument.Child addedChild = new SirDocument.Child()
                    .setId(target.getId() + "-ta" + (++counter))
                    .setCatalogType("text")
                    .setText(text)
                    .setConfidence(0.75d)
                    .setBbox(positioned)
                    .setTextSource("vlm-text-audit")
                    .setProps(new LinkedHashMap<>());
            target.getChildren().add(addedChild);
            existingChildren.add(addedChild);
            existingTexts.add(normalized);
            added++;
        }
        return added;
    }

    private static boolean isRepresented(List<String> existing, String candidate) {
        for (String text : existing) {
            if (text == null || text.isEmpty()) {
                continue;
            }
            if (text.equals(candidate)) {
                return true;
            }
            if (candidate.length() <= 2) {
                continue;
            }
            if (text.contains(candidate) || candidate.contains(text)) {
                return true;
            }
        }
        return false;
    }

    private static SirDocument.Child findOverlappingControl(List<SirDocument.Child> children, double[] bbox) {
        double cx = bbox[0] + bbox[2] / 2.0;
        double cy = bbox[1] + bbox[3] / 2.0;
        SirDocument.Child best = null;
        double bestArea = Double.MAX_VALUE;
        for (SirDocument.Child child : children) {
            String type = child.getCatalogType() == null ? "" : child.getCatalogType().trim().toLowerCase(Locale.ROOT);
            if (!List.of("input", "select", "textarea", "date").contains(type)) {
                continue;
            }
            double[] cb = child.getBbox();
            if (cb == null || cb.length < 4) {
                continue;
            }
            if (cx >= cb[0] - 4 && cx <= cb[0] + cb[2] + 4 && cy >= cb[1] - 4 && cy <= cb[1] + cb[3] + 4) {
                double area = cb[2] * cb[3];
                if (area < bestArea) {
                    bestArea = area;
                    best = child;
                }
            }
        }
        return best;
    }

    private static void clampFullImageRect(double[] bbox, int width, int height) {
        if (bbox == null || bbox.length < 4 || width <= 0 || height <= 0) {
            return;
        }
        bbox[0] = Math.max(0, Math.min(Math.max(0, width - 1), bbox[0]));
        bbox[1] = Math.max(0, Math.min(Math.max(0, height - 1), bbox[1]));
        bbox[2] = Math.max(1, Math.min(width - bbox[0], bbox[2]));
        bbox[3] = Math.max(1, Math.min(height - bbox[1], bbox[3]));
    }

    private static String dataUrl(byte[] bytes) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
    }

    private static Map<String, Object> baseChunkInfo(String label, int yOffset, int height,
                                                     VisionVlmPort.VlmResult result, VisionOcrPort.OcrResult ocr) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("label", label);
        info.put("yOffset", yOffset);
        info.put("height", height);
        info.put("endpoint", result == null ? null : result.endpoint());
        info.put("model", result == null ? null : result.model());
        info.put("finishReason", result == null ? "length" : result.finishReason());
        info.put("slices", result == null ? 0 : result.slices());
        info.put("promptTokens", result == null ? 0 : result.promptTokens());
        info.put("completionTokens", result == null ? 0 : result.completionTokens());
        info.put("ocrEngine", ocr.engine());
        info.put("ocrDegraded", ocr.degraded());
        info.put("ocrBlocks", ocr.blocks().size());
        return info;
    }

    private static Map<String, Object> chunkingInfo(Accumulator acc, int imageHeight, int chunkHeight, boolean multi) {
        Map<String, Object> chunking = new LinkedHashMap<>();
        chunking.put("mode", multi ? "vertical" : "single");
        chunking.put("chunkHeight", chunkHeight);
        chunking.put("imageHeight", imageHeight);
        chunking.put("splitCount", acc.splitCount);
        chunking.put("degraded", acc.chunkingDegraded);
        chunking.put("chunks", acc.chunkInfos);
        return chunking;
    }

    private Map<String, Object> perceptionMap(Accumulator acc) {
        Map<String, Object> perception = new LinkedHashMap<>();
        Map<String, Object> ocr = new LinkedHashMap<>();
        ocr.put("engine", acc.ocrEngine);
        ocr.put("degraded", acc.ocrDegraded);
        ocr.put("note", acc.ocrNote);
        ocr.put("blockCount", acc.ocrBlocks);
        perception.put("ocr", ocr);
        Map<String, Object> vlm = new LinkedHashMap<>();
        vlm.put("endpoint", acc.endpoint);
        vlm.put("model", acc.model);
        vlm.put("modelKey", acc.primaryModelKey());
        vlm.put("modelsUsed", new ArrayList<>(acc.modelsUsed));
        vlm.put("calls", acc.vlmCalls);
        vlm.put("promptTokens", acc.promptTokens);
        vlm.put("completionTokens", acc.completionTokens);
        vlm.put("truncationRetries", acc.truncationRetries);
        vlm.put("splitCount", acc.splitCount);
        vlm.put("repairedCount", acc.repairedCount);
        vlm.put("chunkingDegraded", acc.chunkingDegraded);
        vlm.put("textAuditCalls", acc.textAuditCalls);
        vlm.put("textAuditTextsAdded", acc.textAuditTextsAdded);
        vlm.put("textAuditTextsEnriched", acc.textAuditTextsEnriched);
        vlm.put("omniparser", settingsOmniPlaceholder());
        perception.put("vlm", vlm);
        Map<String, Object> textAudit = new LinkedHashMap<>();
        textAudit.put("enabled", settings.isTextAuditEnabled());
        textAudit.put("calls", acc.textAuditCalls);
        textAudit.put("textsAdded", acc.textAuditTextsAdded);
        textAudit.put("textsEnriched", acc.textAuditTextsEnriched);
        perception.put("textAudit", textAudit);
        perception.put("warnings", new ArrayList<>(acc.warnings));
        perception.put("rawImageStored", false);
        perception.put("rawImageNote", "原图字节不落库/不入摘要/不入日志");
        return perception;
    }

    private static Map<String, Object> settingsOmniPlaceholder() {
        Map<String, Object> omni = new LinkedHashMap<>();
        omni.put("enabled", false);
        omni.put("note", "OmniParser 仅可选增强，首期不引入本地检测权重/GPU");
        return omni;
    }

    private static SirDocument.Tokens mergeTokens(List<SirDocument.Tokens> list) {
        SirDocument.Tokens merged = new SirDocument.Tokens();
        List<String> colors = new ArrayList<>();
        List<Integer> sizes = new ArrayList<>();
        String fontFamily = null;
        Integer radius = null;
        for (SirDocument.Tokens tokens : list) {
            if (tokens == null) {
                continue;
            }
            if (tokens.getColors() != null) {
                for (String color : tokens.getColors()) {
                    if (color != null && !color.isBlank() && !colors.contains(color) && colors.size() < 12) {
                        colors.add(color);
                    }
                }
            }
            if (tokens.getFontSizes() != null) {
                for (Integer size : tokens.getFontSizes()) {
                    if (size != null && !sizes.contains(size) && sizes.size() < 12) {
                        sizes.add(size);
                    }
                }
            }
            if (fontFamily == null && tokens.getFontFamily() != null) {
                fontFamily = tokens.getFontFamily();
            }
            if (radius == null) {
                radius = tokens.getRadius();
            }
        }
        sizes.sort(Integer::compareTo);
        merged.setColors(colors);
        merged.setFontSizes(sizes);
        if (fontFamily != null) {
            merged.setFontFamily(fontFamily);
        }
        merged.setRadius(radius);
        return merged;
    }

    private static final class ChunkOutcome {
        final List<SirDocument.Section> sections;
        final List<SirDocument.Unmapped> unmapped;
        final String pageTitle;
        final String pageArchetype;
        final List<SirDocument.Tokens> tokensList;

        ChunkOutcome(List<SirDocument.Section> sections, List<SirDocument.Unmapped> unmapped,
                     String pageTitle, String pageArchetype, List<SirDocument.Tokens> tokensList) {
            this.sections = sections == null ? new ArrayList<>() : sections;
            this.unmapped = unmapped == null ? new ArrayList<>() : unmapped;
            this.pageTitle = pageTitle;
            this.pageArchetype = pageArchetype;
            this.tokensList = tokensList == null ? new ArrayList<>() : tokensList;
        }

        static ChunkOutcome merge(ChunkOutcome a, ChunkOutcome b) {
            List<SirDocument.Section> sections = new ArrayList<>(a.sections);
            sections.addAll(b.sections);
            List<SirDocument.Unmapped> unmapped = new ArrayList<>(a.unmapped);
            unmapped.addAll(b.unmapped);
            List<SirDocument.Tokens> tokens = new ArrayList<>(a.tokensList);
            tokens.addAll(b.tokensList);
            return new ChunkOutcome(sections, unmapped,
                    a.pageTitle != null ? a.pageTitle : b.pageTitle,
                    a.pageArchetype != null ? a.pageArchetype : b.pageArchetype,
                    tokens);
        }
    }

    private static final class Accumulator {
        byte[] originalBytes;
        VisionImageType type;
        int imageWidth;
        int imageHeight;
        String instruction;
        String correlationId;
        int vlmCalls;
        int promptTokens;
        int completionTokens;
        int truncationRetries;
        int splitCount;
        int repairedCount;
        int textAuditCalls;
        int textAuditTextsAdded;
        int textAuditTextsEnriched;
        boolean chunkingDegraded;
        String endpoint;
        String model;
        final List<String> modelsUsed = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        final List<Map<String, Object>> chunkInfos = new ArrayList<>();
        String ocrEngine = "unavailable";
        boolean ocrDegraded;
        String ocrNote;
        int ocrBlocks;
        VisionOcrPort.OcrResult lastOcr;
        private int chunkSequence;

        int nextChunkIndex() {
            chunkSequence++;
            return chunkSequence;
        }

        void recordModel(String endpoint, String model) {
            if (endpoint != null && !endpoint.isBlank()) {
                this.endpoint = endpoint;
            }
            if (model != null && !model.isBlank()) {
                this.model = model;
            }
            String key = (endpoint == null ? "" : endpoint) + ":" + (model == null ? "" : model);
            if (!":".equals(key) && !modelsUsed.contains(key)) {
                modelsUsed.add(key);
            }
        }

        String primaryModelKey() {
            if (endpoint == null && model == null) {
                return null;
            }
            return (endpoint == null ? "" : endpoint) + ":" + (model == null ? "" : model);
        }

        void noteOcr(VisionOcrPort.OcrResult result) {
            lastOcr = result;
            if (result == null) {
                return;
            }
            if (!result.degraded() && result.engine() != null && !result.engine().isBlank()) {
                ocrEngine = result.engine();
            }
            ocrDegraded = ocrDegraded || result.degraded();
            if (result.note() != null && !result.note().isBlank() && ocrNote == null) {
                ocrNote = result.note();
            }
            ocrBlocks += result.blocks().size();
        }
    }
}
