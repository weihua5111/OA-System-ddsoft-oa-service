package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22 WP2：VLM 语义与图表补充（可选增强；文本与结构仍以 DOM 为主）。
 * <ul>
 *   <li>经 AI-07 平台 ModelGateway VISION 能力位（只读复用 {@link VisionVlmPort}/{@code ModelGatewayVisionClient}）；</li>
 *   <li>输入：主视口截图（仅即时请求 data URL，不落日志/摘要）+ DOM 未能解析的 canvas/svg 图表候选区域；</li>
 *   <li>输出：候选图表的类型/标题/系列/类目补充为 SIR chart 节点，并从 unmapped 中移除已解析项；页面语义/archetype 补充记录在 SIR.perception；</li>
 *   <li>VLM 不可用/关闭/超时/输出非法 → 真实降级为 DOM_ONLY 并如实标注（不冒充 VLM），不阻断主链路。</li>
 * </ul>
 */
@Slf4j
@Component
public class UrlVlmEnricher {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<String> CHART_TYPES = List.of(
            "line", "bar", "pie", "area", "scatter", "radar", "gauge", "funnel",
            "heatmap", "treemap", "sankey", "graph");
    private static final List<String> ARCHETYPES = List.of(
            "login", "workbench", "dashboard", "crud-list", "tree-table", "detail", "form",
            "approval", "calendar", "kanban", "report", "settings");

    private static final String SYSTEM_PROMPT = "你是网页结构分析助手。只输出严格 JSON，不输出解释文字或代码。"
            + "禁止输出 HTML/脚本/代码；不要编造不存在的图表。";

    private final VisionVlmPort vlmPort;
    private final UrlSettings settings;

    @Autowired
    public UrlVlmEnricher(ObjectProvider<VisionVlmPort> portProvider, UrlSettings settings) {
        this(portProvider == null ? null : portProvider.getIfAvailable(), settings);
    }

    public UrlVlmEnricher(VisionVlmPort vlmPort, UrlSettings settings) {
        this.vlmPort = vlmPort;
        this.settings = settings == null ? new UrlSettings() : settings;
    }

    public record ChartCandidate(String id, double[] rect, String kind, String nearbyText) {
    }

    public record EnrichOutcome(
            boolean used,
            boolean degraded,
            String mode,
            String modelKey,
            String endpoint,
            String model,
            int promptTokens,
            int completionTokens,
            int vlmCalls,
            int chartsAdded,
            String note,
            String errorCode
    ) {
        public static EnrichOutcome domOnly(String note, String errorCode) {
            return new EnrichOutcome(false, true, UrlConstants.MODE_DOM_ONLY, null, null, null,
                    0, 0, 0, 0, note, errorCode);
        }
    }

    public EnrichOutcome enrich(SirDocument sir, UrlCaptureResult capture, byte[] primaryScreenshot, String runId) {
        if (sir == null) {
            return EnrichOutcome.domOnly("SIR 为空，跳过 VLM 补充", null);
        }
        if (!settings.isVlmEnrichEnabled()) {
            markPerception(sir, EnrichOutcome.domOnly("配置关闭 VLM 补充（DOM_ONLY 模式）", "VLM_DISABLED"));
            return EnrichOutcome.domOnly("配置关闭 VLM 补充（DOM_ONLY 模式）", "VLM_DISABLED");
        }
        if (vlmPort == null) {
            EnrichOutcome outcome = EnrichOutcome.domOnly("未接入可用的模型网关（DOM_ONLY 模式）", "MODEL_CAPABILITY_UNAVAILABLE");
            markPerception(sir, outcome);
            return outcome;
        }
        List<ChartCandidate> candidates = chartCandidates(capture);
        List<String> dataUrls = new ArrayList<>();
        if (primaryScreenshot != null && primaryScreenshot.length > 0) {
            dataUrls.add("data:image/png;base64," + Base64.getEncoder().encodeToString(primaryScreenshot));
        }
        String prompt = buildPrompt(sir, capture, candidates);
        int maxTokens = Math.max(512, Math.min(settings.getVlmMaxTokens(), 4096));
        String correlationId = "url-vlm-" + (runId == null ? "run" : runId);
        VisionVlmPort.VlmRequest request = new VisionVlmPort.VlmRequest(
                "vision", SYSTEM_PROMPT, prompt, dataUrls, maxTokens, 0.1d, correlationId);
        try {
            VisionVlmPort.VlmResult result = null;
            JsonNode parsed = null;
            int calls = 0;
            int promptTokens = 0;
            int completionTokens = 0;
            for (int attempt = 1; attempt <= 2; attempt++) {
                VisionVlmPort.VlmRequest req = attempt == 1 ? request
                        : new VisionVlmPort.VlmRequest("vision", SYSTEM_PROMPT, strictJsonReminder(prompt),
                                dataUrls, maxTokens, 0.1d, correlationId);
                result = vlmPort.complete(req);
                calls++;
                if (result == null || result.content() == null || result.content().isBlank()) {
                    EnrichOutcome outcome = EnrichOutcome.domOnly("视觉模型无有效输出，降级 DOM_ONLY", "MODEL_EMPTY_OUTPUT");
                    markPerception(sir, outcome);
                    return outcome;
                }
                promptTokens += Math.max(0, result.promptTokens());
                completionTokens += Math.max(0, result.completionTokens());
                if (result.truncated()) {
                    EnrichOutcome outcome = EnrichOutcome.domOnly("视觉模型输出被截断，降级 DOM_ONLY", "MODEL_TRUNCATED");
                    markPerception(sir, outcome);
                    return outcome;
                }
                parsed = parseJson(result.content());
                if (parsed != null && parsed.isObject()) {
                    break;
                }
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：输出疑似是带噪声/围栏的 JSON（含 '{'）但不合法时，
                // 追加更严格的「仅输出合法 JSON 对象」提示重试一次；仍不合法则如实降级 DOM_ONLY（不放宽安全校验）
                if (attempt == 1 && result.content().contains("{")) {
                    log.warn("[StudioAiUrl][vlm] 输出不是合法 JSON，按更严格提示重试一次（第 1 次 len={}）",
                            result.content().length());
                    continue;
                }
                EnrichOutcome outcome = EnrichOutcome.domOnly("视觉模型输出不是合法 JSON，降级 DOM_ONLY", "VLM_OUTPUT_INVALID");
                markPerception(sir, outcome);
                return outcome;
            }
            if (result == null || parsed == null || !parsed.isObject()) {
                EnrichOutcome outcome = EnrichOutcome.domOnly("视觉模型输出不是合法 JSON，降级 DOM_ONLY", "VLM_OUTPUT_INVALID");
                markPerception(sir, outcome);
                return outcome;
            }
            int added = applyCharts(sir, candidates, parsed.path("charts"));
            int removed = removeResolvedUnmapped(sir, parsed.path("charts"));
            int extentsUpdated = updateArchetype(sir, parsed.path("archetype"));
            String notes = parsed.path("notes").asText("");
            if (notes.length() > 200) {
                notes = notes.substring(0, 200);
            }
            EnrichOutcome outcome = new EnrichOutcome(true, false, UrlConstants.MODE_DOM_PLUS_VLM,
                    result.modelKey(), result.endpoint(), result.model(),
                    promptTokens, completionTokens, calls,
                    added, notes.isBlank() ? null : notes, null);
            markPerception(sir, outcome);
            Map<String, Object> vlmInfo = vlmMap(outcome);
            vlmInfo.put("chartsAdded", added);
            vlmInfo.put("unmappedRemoved", removed);
            vlmInfo.put("archetypeUpdated", extentsUpdated > 0);
            vlmInfo.put("semantics", sanitizeSemantics(parsed.path("semantics")));
            vlmInfo.put("candidateCount", candidates.size());
            sir.getPerception().put("vlm", vlmInfo);
            log.info("[StudioAiUrl][vlm] 补充完成 model={} candidates={} chartsAdded={} removed={} archetype={} tokens={}/{}",
                    outcome.modelKey(), candidates.size(), added, removed, sir.getPage().getArchetype(),
                    outcome.promptTokens(), outcome.completionTokens());
            return outcome;
        } catch (RuntimeException e) {
            String code = errorCodeOf(e);
            String note = "视觉模型不可用/调用失败（" + code + "），已降级为 DOM_ONLY";
            EnrichOutcome outcome = EnrichOutcome.domOnly(note, code);
            markPerception(sir, outcome);
            log.warn("[StudioAiUrl][vlm] 补充失败，降级 DOM_ONLY: code={} error={}", code, safe(e.getMessage()));
            return outcome;
        }
    }

    private static String errorCodeOf(RuntimeException e) {
        try {
            java.lang.reflect.Method m = e.getClass().getMethod("code");
            Object v = m.invoke(e);
            if (v != null && !String.valueOf(v).isBlank()) {
                return String.valueOf(v);
            }
        } catch (Exception ignored) {
            // 非 VisionException：使用通用错误码
        }
        return "VLM_UNAVAILABLE";
    }

    /** 20261227-chenweihua STOP-STUDIO-AI-22 R2：非法 JSON 重试时追加更严格输出约束（不改变安全校验）。 */
    private static String strictJsonReminder(String prompt) {
        return prompt + "\n\n注意：上一次输出不是合法 JSON。本次只输出一个合法 JSON 对象："
                + "必须以 { 开头、以 } 结尾，不要 markdown 代码块、不要解释文字、不要注释、不要省略引号或逗号。";
    }

    private List<ChartCandidate> chartCandidates(UrlCaptureResult capture) {
        List<ChartCandidate> out = new ArrayList<>();
        if (capture == null || capture.markers() == null) {
            return out;
        }
        JsonNode markers = capture.markers();
        JsonNode canvases = markers.path("canvases");
        if (canvases.isArray()) {
            int idx = 0;
            for (JsonNode c : canvases) {
                idx++;
                if (c.path("chartParsed").asBoolean(false)) {
                    continue;
                }
                String id = c.path("id").asText("canvas-" + idx);
                if (!out.stream().anyMatch(x -> x.id().equals(id))) {
                    out.add(new ChartCandidate(id, rectArray(c.path("rect")), "canvas", null));
                }
            }
        }
        JsonNode svgCharts = markers.path("svgCharts");
        if (svgCharts.isArray()) {
            int idx = 0;
            for (JsonNode s : svgCharts) {
                idx++;
                out.add(new ChartCandidate("svgchart-" + idx, rectArray(s.path("rect")), "svg",
                        s.path("text").asText(null)));
                if (out.size() >= 8) {
                    break;
                }
            }
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R1：以 <img> 渲染图表的页面（如 ECharts 示例列表无 canvas DOM），
        // 同样作为 VLM 图表候选交由真实 VLM 识别类型/标题；不凭空伪造图表
        JsonNode chartImages = markers.path("chartImages");
        if (chartImages.isArray()) {
            int idx = 0;
            for (JsonNode c : chartImages) {
                idx++;
                if (out.size() >= 8) {
                    break;
                }
                String id = c.path("id").asText("chartimg-" + idx);
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：已由 DOM emit 为 chart 节点（image-hint）的图表图
                // 不再送 VLM 重复补图（避免同一区域生成重复节点/非 DOM 类型识别）
                if (c.path("emittedAsChart").asBoolean(false)) {
                    continue;
                }
                if (out.stream().anyMatch(x -> x.id().equals(id))) {
                    continue;
                }
                out.add(new ChartCandidate(id, rectArray(c.path("rect")), "image",
                        c.path("text").asText(null)));
            }
        }
        return out;
    }

    private static double[] rectArray(JsonNode node) {
        if (node == null || !node.isArray() || node.size() < 4) {
            return null;
        }
        double[] out = new double[4];
        for (int i = 0; i < 4; i++) {
            out[i] = node.get(i).isNumber() ? node.get(i).asDouble() : 0d;
        }
        if (!Double.isFinite(out[0]) || !Double.isFinite(out[1]) || out[2] <= 0 || out[3] <= 0) {
            return null;
        }
        return out;
    }

    private String buildPrompt(SirDocument sir, UrlCaptureResult capture, List<ChartCandidate> candidates) {
        StringBuilder sb = new StringBuilder();
        sb.append("请分析这张网页截图（主视口 1440x900）。文本与结构已由 DOM 抽取完成，你只需补充语义与未能解析的图表。\n");
        sb.append("页面标题：").append(sir.getPage() == null || sir.getPage().getTitle() == null ? "" : sir.getPage().getTitle()).append('\n');
        sb.append("页面地址：").append(capture == null ? "" : capture.finalUrl()).append('\n');
        sb.append("DOM 已抽取元素数：").append(sir.childCount()).append('\n');
        sb.append("未能解析的图表候选项（可能为空）：\n");
        if (candidates.isEmpty()) {
            sb.append("- 无\n");
        } else {
            for (ChartCandidate c : candidates) {
                sb.append("- id=").append(c.id()).append(", kind=").append(c.kind());
                if (c.rect() != null) {
                    sb.append(", rect=[").append((int) c.rect()[0]).append(',').append((int) c.rect()[1])
                            .append(',').append((int) c.rect()[2]).append(',').append((int) c.rect()[3]).append(']');
                }
                if (c.nearbyText() != null && !c.nearbyText().isBlank()) {
                    sb.append(", nearbyText=").append(c.nearbyText().replace("\n", " "));
                }
                sb.append('\n');
            }
        }
        sb.append("只输出严格 JSON（不要 markdown 代码块），格式：\n");
        sb.append("{\"charts\":[{\"id\":\"<候选 id>\",\"type\":\"line|bar|pie|area|scatter|radar|gauge|funnel|heatmap|treemap|sankey|graph\",")
                .append("\"title\":\"图表标题\",\"series\":[\"系列名\"],\"categories\":[\"类目\"]}],");
        sb.append("\"archetype\":\"login|workbench|dashboard|crud-list|tree-table|detail|form|approval|calendar|kanban|report|settings\",");
        sb.append("\"semantics\":{\"icons\":[\"图标含义\"],\"sections\":[\"区块语义\"]},\"notes\":\"不超过100字的说明\"}\n");
        sb.append("约束：charts 只能使用上面列出的候选 id（无候选时返回空数组 []）；无法确认类型时 type 用 unknown；不要输出 HTML/脚本/代码。");
        return sb.toString();
    }

    private int applyCharts(SirDocument sir, List<ChartCandidate> candidates, JsonNode chartsNode) {
        if (!chartsNode.isArray() || candidates.isEmpty()) {
            return 0;
        }
        int added = 0;
        for (JsonNode item : chartsNode) {
            if (added >= 6) {
                break;
            }
            String id = item.path("id").asText("");
            ChartCandidate candidate = candidates.stream().filter(c -> c.id().equals(id)).findFirst().orElse(null);
            if (candidate == null || candidate.rect() == null) {
                continue;
            }
            String rawType = item.path("type").asText("");
            String type = SirCatalogMapper.canonicalChartType(rawType);
            if (type == null || !CHART_TYPES.contains(type)) {
                continue;
            }
            String title = clamp(item.path("title").asText(null), 120);
            List<String> series = stringList(item.path("series"), 12, 60);
            List<String> categories = stringList(item.path("categories"), 20, 40);
            SirDocument.Child child = new SirDocument.Child()
                    .setId("vlm-" + id)
                    .setCatalogType("chart")
                    .setText(title)
                    .setConfidence(0.82d)
                    .setBbox(new double[]{candidate.rect()[0], candidate.rect()[1], candidate.rect()[2], candidate.rect()[3]})
                    .setChart(new SirDocument.Chart().setType(type).setTitle(title)
                            .setSeries(series).setCategories(categories))
                    .setInteractive(false)
                    .setStyle(new LinkedHashMap<>())
                    .setTextSource("vlm");
            SirDocument.Section target = sectionFor(sir, child.getBbox());
            if (target == null) {
                target = new SirDocument.Section()
                        .setId("sec-vlm-charts")
                        .setRole("content")
                        .setLayout(new SirDocument.Layout().setType("column").setDirection("vertical"))
                        .setBbox(new double[]{candidate.rect()[0], candidate.rect()[1], candidate.rect()[2], candidate.rect()[3]})
                        .setChildren(new ArrayList<>())
                        .setConfidence(0.8d)
                        .setChunkId("vlm");
                sir.getSections().add(target);
            }
            if (target.getChildren() == null) {
                target.setChildren(new ArrayList<>());
            }
            target.getChildren().add(child);
            added++;
        }
        return added;
    }

    private static SirDocument.Section sectionFor(SirDocument sir, double[] bbox) {
        if (sir.getSections() == null || bbox == null) {
            return null;
        }
        double cx = bbox[0] + bbox[2] / 2d;
        double cy = bbox[1] + bbox[3] / 2d;
        for (SirDocument.Section section : sir.getSections()) {
            double[] sb = section.getBbox();
            if (sb != null && sb.length >= 4 && cx >= sb[0] && cx <= sb[0] + sb[2]
                    && cy >= sb[1] && cy <= sb[1] + sb[3]) {
                return section;
            }
        }
        return sir.getSections().isEmpty() ? null : sir.getSections().get(0);
    }

    private int removeResolvedUnmapped(SirDocument sir, JsonNode chartsNode) {
        if (!chartsNode.isArray() || sir.getUnmapped() == null || sir.getUnmapped().isEmpty()) {
            return 0;
        }
        List<String> resolved = new ArrayList<>();
        for (JsonNode item : chartsNode) {
            String id = item.path("id").asText("");
            if (!id.isBlank()) {
                resolved.add(id);
            }
        }
        if (resolved.isEmpty()) {
            return 0;
        }
        int before = sir.getUnmapped().size();
        sir.getUnmapped().removeIf(u -> u.getElementId() != null
                && resolved.contains(u.getElementId())
                && u.getReason() != null
                && (u.getReason().contains("CANVAS") || u.getReason().contains("SVG_CHART")));
        return before - sir.getUnmapped().size();
    }

    private int updateArchetype(SirDocument sir, JsonNode archetypeNode) {
        if (sir.getPage() == null || archetypeNode == null || !archetypeNode.isTextual()) {
            return 0;
        }
        String raw = archetypeNode.asText("").trim().toLowerCase(Locale.ROOT);
        if (ARCHETYPES.contains(raw)) {
            String previous = sir.getPage().getArchetype();
            sir.getPage().setArchetype(raw);
            return previous != null && previous.equals(raw) ? 0 : 1;
        }
        return 0;
    }

    private static Map<String, Object> sanitizeSemantics(JsonNode node) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (node == null || !node.isObject()) {
            return out;
        }
        out.put("icons", safeSemantics(node.path("icons"), 40));
        out.put("sections", safeSemantics(node.path("sections"), 60));
        return out;
    }

    /** 语义文本仅作元信息：剔除标签/脚本特征，避免任何可执行片段进入 SIR/run 摘要。 */
    private static List<String> safeSemantics(JsonNode array, int maxLen) {
        List<String> out = new ArrayList<>();
        for (String item : stringList(array, 12, maxLen)) {
            String lower = item.toLowerCase(Locale.ROOT);
            if (item.contains("<") || item.contains(">") || lower.contains("javascript:")
                    || lower.contains("script")) {
                continue;
            }
            out.add(item);
        }
        return out;
    }

    private static List<String> stringList(JsonNode array, int max, int maxLen) {
        List<String> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode n : array) {
                if (n.isTextual() && !n.asText().isBlank() && out.size() < max) {
                    out.add(clamp(n.asText(), maxLen));
                }
            }
        }
        return out;
    }

    private void markPerception(SirDocument sir, EnrichOutcome outcome) {
        if (sir == null || sir.getPerception() == null) {
            return;
        }
        sir.getPerception().put("mode", outcome.mode());
        Map<String, Object> vlmInfo = vlmMap(outcome);
        vlmInfo.put("candidateCount", 0);
        vlmInfo.put("semantics", new LinkedHashMap<>());
        sir.getPerception().put("vlm", vlmInfo);
    }

    private static Map<String, Object> vlmMap(EnrichOutcome outcome) {
        Map<String, Object> vlmInfo = new LinkedHashMap<>();
        vlmInfo.put("used", outcome.used());
        vlmInfo.put("degraded", outcome.degraded());
        vlmInfo.put("endpoint", outcome.endpoint());
        vlmInfo.put("model", outcome.model());
        vlmInfo.put("modelKey", outcome.modelKey());
        vlmInfo.put("calls", outcome.vlmCalls());
        vlmInfo.put("promptTokens", outcome.promptTokens());
        vlmInfo.put("completionTokens", outcome.completionTokens());
        vlmInfo.put("chartsAdded", outcome.chartsAdded());
        vlmInfo.put("note", outcome.note());
        vlmInfo.put("errorCode", outcome.errorCode());
        return vlmInfo;
    }

    private static JsonNode parseJson(String content) {
        try {
            String text = content == null ? "" : content.trim();
            if (text.startsWith("```")) {
                int firstNewline = text.indexOf('\n');
                if (firstNewline > 0) {
                    text = text.substring(firstNewline + 1);
                }
                if (text.endsWith("```")) {
                    text = text.substring(0, text.length() - 3);
                }
            }
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start < 0 || end <= start) {
                return null;
            }
            return MAPPER.readTree(text.substring(start, end + 1));
        } catch (Exception e) {
            return null;
        }
    }

    private static String clamp(String value, int max) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return null;
        }
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        String cleaned = message
                .replaceAll("(?i)data:image/[a-z0-9.+-]+;base64,[A-Za-z0-9+/=\\s]+", "[image]")
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****");
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }
}
