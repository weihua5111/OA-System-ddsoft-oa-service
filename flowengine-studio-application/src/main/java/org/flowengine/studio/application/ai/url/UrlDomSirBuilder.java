package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.flowengine.studio.application.ai.vision.sir.SirDocument;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22 WP2：URL 抓取结果 → SIR（文本与结构以 DOM 为主）。
 * <ul>
 *   <li>文本、bbox、样式 token 全部来自 DOM 抽取（textContent/计算样式），不依赖 VLM；</li>
 *   <li>只输出 Catalog 可映射别名类型（映射前校验，无法映射者进入 {@code unmapped} 而非静默丢弃）；</li>
 *   <li>iframe / 无法解析的 canvas 与 svg 图表等无法解析内容显式进入 {@code unmapped}；
 *       shadow DOM / 隐藏文本 / 重复文本 / pseudo-element 文本 / canvas 图表标记写入 SIR.perception；</li>
 *   <li>外部图片/图标统一占位（不携带外链 src，不热链外网）；交互元素仅标注占位事件，不输出脚本/代码。</li>
 * </ul>
 */
@Slf4j
@Component
public class UrlDomSirBuilder {

    private static final int MAX_SECTIONS = 40;
    private static final int MAX_CHILDREN = 400;
    private static final int MAX_TEXT_LENGTH = 1200;

    private final SirCatalogMapper catalogMapper;

    @Autowired
    public UrlDomSirBuilder(SirCatalogMapper catalogMapper) {
        this.catalogMapper = catalogMapper == null ? new SirCatalogMapper() : catalogMapper;
    }

    public record BuildOutcome(
            SirDocument sir,
            int elementCount,
            int unmappedCount,
            int skippedUnmappable,
            int interactiveElements,
            int interactiveMapped,
            Map<String, Object> summary
    ) {
    }

    public BuildOutcome build(UrlCaptureResult capture, int viewportWidth, int viewportHeight) {
        if (capture == null) {
            throw new UrlException(UrlConstants.ERR_CAPTURE_FAILED, "抓取结果为空");
        }
        int width = viewportWidth > 0 ? viewportWidth : UrlConstants.VIEWPORT_WIDTH;
        int height = viewportHeight > 0 ? viewportHeight : UrlConstants.VIEWPORT_HEIGHT;
        JsonNode dom = capture.dom() == null ? com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode() : capture.dom();
        List<SirDocument.Unmapped> unmapped = new ArrayList<>();
        JsonNode captureUnmapped = dom.path("unmapped");
        if (captureUnmapped.isArray()) {
            int idx = 0;
            for (JsonNode item : captureUnmapped) {
                idx++;
                unmapped.add(new SirDocument.Unmapped()
                        .setElementId(clampText(item.path("elementId").asText("url-unmapped-" + idx), 80))
                        .setReason(clampText(item.path("reason").asText("UNPARSED"), 80))
                        .setSuggestion(clampText(item.path("suggestion").asText(null), 200)));
            }
        }
        // 按 sectionHint 分组（保持首次出现顺序）
        Map<String, List<SirDocument.Child>> grouped = new LinkedHashMap<>();
        Map<String, double[]> sectionBounds = new LinkedHashMap<>();
        int interactiveElements = 0;
        int interactiveMapped = 0;
        int emitted = 0;
        int skipped = 0;
        List<Map<String, Object>> flaggedElements = new ArrayList<>();
        JsonNode elements = dom.path("elements");
        if (elements.isArray()) {
            for (JsonNode el : elements) {
                if (el == null || !el.isObject()) {
                    continue;
                }
                String rawType = el.path("catalogType").asText("");
                String canonical = rawType.isBlank() ? null : catalogMapper.canonicalType(rawType);
                boolean interactive = el.path("interactive").asBoolean(false);
                if (interactive) {
                    interactiveElements++;
                }
                if (canonical == null) {
                    skipped++;
                    unmapped.add(new SirDocument.Unmapped()
                            .setElementId(clampText(el.path("id").asText("el"), 80))
                            .setReason("UNKNOWN_OR_NON_GENERATABLE_TYPE")
                            .setSuggestion("使用 Catalog generatable 类型（text/button/input/card/chart 等）"));
                    continue;
                }
                if (emitted >= MAX_CHILDREN) {
                    skipped++;
                    continue;
                }
                double[] bbox = rectOf(el.path("rect"), width, height);
                String text = textOf(el.path("text"));
                String sectionHint = normalizeSection(el.path("sectionHint").asText("main"));
                Map<String, Object> style = styleOf(el.path("style"));
                SirDocument.Chart chart = chartOf(el.path("chart"));
                String icon = textOf(el.path("icon"));
                Map<String, Object> props = new LinkedHashMap<>();
                if (interactive) {
                    props.put("placeholderEvent", UrlConstants.INTERACTIVE_PLACEHOLDER_EVENT);
                    interactiveMapped++;
                }
                // 20261227-chenweihua STOP-STUDIO-AI-22 R2：标记该元素来自 DOM 抓取（映射层据此去占位文案/
                // 只画真实背景，不会进入最终节点 props）
                props.put("domCapture", true);
                String id = clampText(el.path("id").asText("el-" + (emitted + 1)), 48);
                SirDocument.Child child = new SirDocument.Child()
                        .setId(id)
                        .setCatalogType(rawType)
                        .setText(text)
                        .setProps(props)
                        .setConfidence(0.95d)
                        .setBbox(bbox)
                        .setChart(chart)
                        .setIcon(icon)
                        .setInteractive(interactive)
                        .setStyle(style)
                        .setTextSource("dom");
                grouped.computeIfAbsent(sectionHint, k -> new ArrayList<>()).add(child);
                double[] bounds = sectionBounds.computeIfAbsent(sectionHint,
                        k -> new double[]{bbox[0], bbox[1], bbox[0] + bbox[2], bbox[1] + bbox[3]});
                bounds[0] = Math.min(bounds[0], bbox[0]);
                bounds[1] = Math.min(bounds[1], bbox[1]);
                bounds[2] = Math.max(bounds[2], bbox[0] + bbox[2]);
                bounds[3] = Math.max(bounds[3], bbox[1] + bbox[3]);
                emitted++;
                JsonNode flags = el.path("flags");
                if (flags.isArray() && flags.size() > 0 && flaggedElements.size() < 40) {
                    List<String> list = new ArrayList<>();
                    flags.forEach(f -> list.add(clampText(f.asText(), 32)));
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", id);
                    item.put("flags", list);
                    flaggedElements.add(item);
                }
            }
        }
        if (emitted == 0) {
            throw new UrlException(UrlConstants.ERR_SIR_INVALID,
                    "DOM 抽取未得到可映射任何 Catalog 节点的元素");
        }
        List<SirDocument.Section> sections = new ArrayList<>();
        int sectionIdx = 0;
        for (Map.Entry<String, List<SirDocument.Child>> entry : grouped.entrySet()) {
            if (sections.size() >= MAX_SECTIONS) {
                break;
            }
            sectionIdx++;
            double[] b = sectionBounds.get(entry.getKey());
            double sw = Math.max(1d, b[2] - b[0]);
            double sh = Math.max(1d, b[3] - b[1]);
            sections.add(new SirDocument.Section()
                    .setId("sec-" + sectionIdx + "-" + entry.getKey())
                    .setRole(entry.getKey())
                    .setLayout(new SirDocument.Layout().setType("column").setDirection("vertical"))
                    .setBbox(new double[]{round2(b[0]), round2(b[1]), round2(sw), round2(sh)})
                    .setChildren(entry.getValue())
                    .setConfidence(0.9d)
                    .setChunkId("dom"));
        }
        JsonNode tokensNode = dom.path("tokens");
        SirDocument.Tokens tokens = new SirDocument.Tokens();
        if (tokensNode.path("colors").isArray()) {
            List<String> colors = new ArrayList<>();
            tokensNode.path("colors").forEach(c -> {
                if (c.isTextual() && colors.size() < 16) {
                    String safe = safeColor(c.asText());
                    if (safe != null && !colors.contains(safe)) {
                        colors.add(clampText(safe, 32));
                    }
                }
            });
            tokens.setColors(colors);
        }
        String background = safeColor(tokensNode.path("background").asText(null));
        if (background != null) {
            tokens.setBackgroundColor(clampText(background, 32));
        }
        String fontFamily = textOf(tokensNode.path("fontFamily"));
        if (fontFamily != null) {
            tokens.setFontFamily(clampText(fontFamily, 60));
        }
        if (tokensNode.path("fontSizes").isArray()) {
            List<Integer> sizes = new ArrayList<>();
            tokensNode.path("fontSizes").forEach(s -> {
                if (s.isNumber() && sizes.size() < 16) {
                    double v = s.asDouble();
                    if (v >= 6d && v <= 200d) {
                        int size = (int) Math.round(v);
                        if (!sizes.contains(size)) {
                            sizes.add(size);
                        }
                    }
                }
            });
            tokens.setFontSizes(sizes);
        }
        if (tokensNode.path("radius").isNumber()) {
            tokens.setRadius(tokensNode.path("radius").asInt());
        }
        String title = textOf(dom.path("title"));
        if (title == null || title.isBlank()) {
            title = capture.title();
        }
        if (title == null || title.isBlank()) {
            title = capture.finalUrl();
        }
        String archetype = inferArchetype(elements, capture);
        Map<String, Object> perception = new LinkedHashMap<>();
        perception.put("mode", UrlConstants.MODE_DOM_ONLY);
        perception.put("domPrimary", true);
        perception.put("source", "URL");
        perception.put("url", capture.toSummary());
        perception.put("externalAssetPolicy", UrlConstants.EXTERNAL_ASSET_PLACEHOLDER);
        perception.put("markers", jsonToMap(capture.markers()));
        perception.put("flaggedElements", flaggedElements);
        perception.put("layoutTreeSize", capture.layoutTree() == null ? 0 : capture.layoutTree().size());
        perception.put("accessibilityNodeCount", capture.accessibility() == null ? 0 : accessibilityCount(capture.accessibility()));
        perception.put("resourceSummary", resourceSummary(capture.resources()));
        perception.put("interactiveElements", interactiveElements);
        perception.put("interactiveMapped", interactiveMapped);
        perception.put("truncatedElements", dom.path("truncatedElements").asInt(0));
        perception.put("textSource", "dom");

        SirDocument sir = new SirDocument()
                .setSirVersion(UrlConstants.SIR_VERSION)
                .setSource(new SirDocument.Source()
                        .setType("URL")
                        .setAssetId(UrlSecurityPolicy.sanitizeUrlForAudit(capture.finalUrl()))
                        .setFormat("HTML")
                        .setSha256(UrlSecurityPolicy.sha256Hex(capture.finalUrl() + "|" + capture.httpStatus() + "|" + emitted))
                        .setViewport(new SirDocument.Source.Viewport().setWidth(width).setHeight(height)))
                .setPage(new SirDocument.Page().setTitle(clampText(title, 200)).setArchetype(archetype))
                .setTokens(tokens)
                .setSections(sections)
                .setUnmapped(unmapped)
                .setPerception(perception);
        double coverage = interactiveElements == 0 ? 1d : (double) interactiveMapped / interactiveElements;
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("elementCount", emitted);
        summary.put("sectionCount", sections.size());
        summary.put("unmappedCount", unmapped.size());
        summary.put("skippedUnmappable", skipped);
        summary.put("interactiveElements", interactiveElements);
        summary.put("interactiveMapped", interactiveMapped);
        summary.put("interactiveMappingCoverage", round4(coverage));
        summary.put("archetype", archetype);
        log.info("[StudioAiUrl][sir] title={} elements={} sections={} unmapped={} skipped={} interactive={}/{} archetype={}",
                sir.getPage().getTitle(), emitted, sections.size(), unmapped.size(), skipped,
                interactiveMapped, interactiveElements, archetype);
        return new BuildOutcome(sir, emitted, unmapped.size(), skipped, interactiveElements, interactiveMapped, summary);
    }

    private static int accessibilityCount(JsonNode accessibility) {
        return accessibility.path("nodeCount").asInt(0);
    }

    private static List<Map<String, Object>> resourceSummary(List<JsonNode> resources) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (resources == null) {
            return out;
        }
        for (JsonNode r : resources) {
            if (out.size() >= 40) {
                break;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("url", clampText(r.path("url").asText(""), 160));
            item.put("type", clampText(r.path("initiatorType").asText("other"), 24));
            item.put("transferSize", r.path("transferSize").asLong(0));
            out.add(item);
        }
        return out;
    }

    private static String inferArchetype(JsonNode elements, UrlCaptureResult capture) {
        int inputs = 0;
        int tables = 0;
        int charts = 0;
        int menus = 0;
        int cards = 0;
        boolean calendarHint = false;
        if (elements != null && elements.isArray()) {
            for (JsonNode el : elements) {
                String type = el.path("catalogType").asText("").toLowerCase(Locale.ROOT);
                switch (type) {
                    case "input", "textarea", "select", "radio", "checkbox", "date", "switch" -> inputs++;
                    case "table" -> tables++;
                    case "chart" -> charts++;
                    case "menu" -> menus++;
                    case "card" -> cards++;
                    case "biz-calendar" -> calendarHint = true;
                    default -> {
                    }
                }
                String text = el.path("text").asText("").toLowerCase(Locale.ROOT);
                if (text.contains("calendar") || text.contains("日历")) {
                    calendarHint = true;
                }
            }
        }
        if (calendarHint) {
            return "calendar";
        }
        if (inputs >= 3) {
            return "form";
        }
        if (charts > 0 && (tables > 0 || menus > 0)) {
            return "dashboard";
        }
        if (charts > 0) {
            return "report";
        }
        if (tables > 0) {
            return "crud-list";
        }
        if (cards > 0 || menus > 0) {
            return "detail";
        }
        return "detail";
    }

    private static double[] rectOf(JsonNode rect, int width, int height) {
        double x = rect.isArray() && rect.size() > 0 && rect.get(0).isNumber() ? rect.get(0).asDouble() : 0d;
        double y = rect.isArray() && rect.size() > 1 && rect.get(1).isNumber() ? rect.get(1).asDouble() : 0d;
        double w = rect.isArray() && rect.size() > 2 && rect.get(2).isNumber() ? rect.get(2).asDouble() : 1d;
        double h = rect.isArray() && rect.size() > 3 && rect.get(3).isNumber() ? rect.get(3).asDouble() : 1d;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(w) || !Double.isFinite(h)) {
            x = 0;
            y = 0;
            w = 1;
            h = 1;
        }
        x = clamp(x, 0d, Math.max(0, width - 1));
        y = clamp(y, 0d, 200_000d);
        w = clamp(w, 1d, Math.max(1, width));
        if (x + w > width) {
            w = Math.max(1d, width - x);
        }
        h = clamp(h, 1d, Math.max(1d, Math.max(height, 1200)));
        return new double[]{round2(x), round2(y), round2(w), round2(h)};
    }

    private static String textOf(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isTextual()) {
            String v = node.asText().trim();
            return v.isEmpty() ? null : clampText(v, MAX_TEXT_LENGTH);
        }
        return null;
    }

    private static Map<String, Object> styleOf(JsonNode styleNode) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (styleNode == null || !styleNode.isObject()) {
            return out;
        }
        String color = safeColor(styleNode.path("color").asText(null));
        if (color != null) {
            out.put("color", color);
        }
        String fill = safeColor(styleNode.path("fill").asText(null));
        if (fill != null) {
            out.put("fill", fill);
        }
        JsonNode fontSize = styleNode.path("fontSize");
        if (fontSize.isNumber() && fontSize.asDouble() >= 6 && fontSize.asDouble() <= 200) {
            out.put("fontSize", fontSize.asDouble());
        }
        JsonNode fontWeight = styleNode.path("fontWeight");
        if (fontWeight.isNumber() && fontWeight.asDouble() >= 100 && fontWeight.asDouble() <= 900) {
            out.put("fontWeight", fontWeight.asInt());
        }
        String textAlign = styleNode.path("textAlign").asText(null);
        if (textAlign != null && List.of("left", "center", "right", "justify").contains(textAlign)) {
            out.put("textAlign", textAlign);
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：行高（px，8..120）透传给预览渲染
        JsonNode lineHeight = styleNode.path("lineHeight");
        if (lineHeight.isNumber() && lineHeight.asDouble() >= 8d && lineHeight.asDouble() <= 120d) {
            out.put("lineHeight", lineHeight.asDouble());
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：文字相对元素盒的真实偏移（内边距/图标占位）透传预览渲染
        JsonNode insetLeft = styleNode.path("textInsetLeft");
        if (insetLeft.isNumber() && insetLeft.asDouble() >= 1d && insetLeft.asDouble() <= 400d) {
            out.put("textInsetLeft", insetLeft.asDouble());
        }
        JsonNode insetTop = styleNode.path("textInsetTop");
        if (insetTop.isNumber() && insetTop.asDouble() >= 1d && insetTop.asDouble() <= 240d) {
            out.put("textInsetTop", insetTop.asDouble());
        }
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：fixed/sticky 浮层层叠标记
        if (styleNode.path("overlay").asBoolean(false)) {
            out.put("overlay", true);
        }
        return out;
    }

    private static String safeColor(String raw) {
        if (raw == null) {
            return null;
        }
        String v = raw.trim();
        if (v.isEmpty() || v.length() > 48) {
            return null;
        }
        String lower = v.toLowerCase(Locale.ROOT);
        if (lower.contains("url(") || lower.contains("expression(") || lower.contains("<") || lower.contains(">")
                || lower.contains(";")) {
            return null;
        }
        if (lower.startsWith("#") || lower.startsWith("rgb") || lower.startsWith("hsl")) {
            return v;
        }
        return lower.matches("^[a-z]{3,20}$") ? lower : null;
    }

    private static SirDocument.Chart chartOf(JsonNode chartNode) {
        if (chartNode == null || !chartNode.isObject()) {
            return null;
        }
        String type = SirCatalogMapper.canonicalChartType(chartNode.path("type").asText(null));
        String title = textOf(chartNode.path("title"));
        List<String> series = new ArrayList<>();
        if (chartNode.path("series").isArray()) {
            chartNode.path("series").forEach(s -> {
                if (s.isTextual() && !s.asText().isBlank() && series.size() < 12) {
                    series.add(clampText(s.asText(), 60));
                }
            });
        }
        List<String> categories = new ArrayList<>();
        if (chartNode.path("categories").isArray()) {
            chartNode.path("categories").forEach(c -> {
                if (c.isTextual() && categories.size() < 20) {
                    categories.add(clampText(c.asText(), 40));
                }
            });
        }
        String source = chartNode.path("source").isTextual()
                ? clampText(chartNode.path("source").asText().trim(), 32) : null;
        // 20261227-chenweihua STOP-STUDIO-AI-22 R2：DOM image-hint 图表（<img> 缩略图）不写图表类型，
        // 不把标题/类名猜测当正式识别结果；真实解析来源（echarts/chartjs/svg）保留类型
        boolean imageHint = "image-hint".equals(source);
        if (type == null && !imageHint) {
            type = "line";
        }
        List<Double> values = null;
        if (chartNode.path("values").isArray()) {
            List<Double> list = new ArrayList<>();
            for (JsonNode v : chartNode.path("values")) {
                if (list.size() >= 60) {
                    break;
                }
                if (v.isNumber()) {
                    double d = v.asDouble();
                    if (Double.isFinite(d) && Math.abs(d) <= 1e9d) {
                        list.add(Math.round(d * 100d) / 100d);
                    }
                }
            }
            if (!list.isEmpty()) {
                values = list;
            }
        }
        return new SirDocument.Chart()
                .setType(imageHint ? null : type)
                .setTitle(title)
                .setSeries(series)
                .setCategories(categories)
                .setSource(source)
                .setValues(values);
    }

    private static String normalizeSection(String hint) {
        String h = hint == null ? "" : hint.trim().toLowerCase(Locale.ROOT);
        if (h.isEmpty() || h.length() > 24) {
            return "main";
        }
        return h;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> jsonToMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> raw = new com.fasterxml.jackson.databind.ObjectMapper().convertValue(node, LinkedHashMap.class);
        return sanitizeMap(raw, 0);
    }

    /** 限制嵌套深度与列表长度，避免把过大 JSON 写入 run 摘要/响应。 */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> sanitizeMap(Map<String, Object> raw, int depth) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || depth > 3) {
            return out;
        }
        int count = 0;
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (count >= 24) {
                break;
            }
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> map) {
                out.put(entry.getKey(), sanitizeMap((Map<String, Object>) map, depth + 1));
            } else if (value instanceof List<?> list) {
                List<Object> trimmed = new ArrayList<>();
                for (Object item : list) {
                    if (trimmed.size() >= 12) {
                        break;
                    }
                    if (item instanceof Map<?, ?> map) {
                        trimmed.add(sanitizeMap((Map<String, Object>) map, depth + 1));
                    } else if (item instanceof String s) {
                        trimmed.add(clampText(s, 120));
                    } else {
                        trimmed.add(item);
                    }
                }
                out.put(entry.getKey(), trimmed);
            } else if (value instanceof String s) {
                out.put(entry.getKey(), clampText(s, 160));
            } else {
                out.put(entry.getKey(), value);
            }
            count++;
        }
        return out;
    }

    private static String clampText(String value, int max) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return null;
        }
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round2(double v) {
        return Math.round(v * 100d) / 100d;
    }

    private static double round4(double v) {
        return Math.round(v * 10000d) / 10000d;
    }
}
