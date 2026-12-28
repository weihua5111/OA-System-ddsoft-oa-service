package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.vision.sir.VisionVlmPort;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.flowengine.studio.domain.ai.generation.StudioAiGenerationRepository;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

/**
 * 20261227-chenweihua STUDIO-AI-22 测试支撑：确定性 PNG、合成抓取结果（DOM/标记/unmapped/截图）、
 * 内存 run 仓储、Fake 抓取端口与 Fake VLM 端口。不依赖 Spring、数据库与真实外网。
 */
public final class UrlTestSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private UrlTestSupport() {
    }

    public static byte[] png(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(new Color(0xF5, 0xF7, 0xFA));
            g.fillRect(0, 0, width, height);
            g.setColor(new Color(0x16, 0x77, 0xFF));
            g.fillRect(width / 10, height / 10, width / 5, height / 8);
        } finally {
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static UrlSettings defaultSettings() {
        UrlSettings settings = new UrlSettings();
        settings.setEnabled(true);
        settings.setDisabledTenants("");
        settings.setAllowedDomains("");
        settings.setInternalAllowlist("");
        settings.setBlockPrivateNetworks(true);
        settings.setAllowedPorts("80,443");
        settings.setMaxRedirects(5);
        settings.setTimeoutMs(30_000L);
        settings.setCaptureProcessTimeoutMs(120_000L);
        settings.setMaxResponseBytes(10L * 1024 * 1024);
        settings.setMaxTotalBytes(96L * 1024 * 1024);
        settings.setMaxSubresourceRequests(300);
        settings.setMaxConcurrentCaptures(2);
        settings.setMaxElements(180);
        settings.setRobotsEnabled(true);
        settings.setVlmEnrichEnabled(true);
        settings.setVlmMaxTokens(2048);
        settings.setDiffMaxRounds(3);
        settings.setDiffSsimThreshold(0.85d);
        settings.setDiffMinDelta(0.002d);
        return settings;
    }

    private static ObjectNode element(String id, String catalogType, String text, double[] rect,
                                      String sectionHint, boolean interactive, Map<String, Object> extra) {
        ObjectNode el = MAPPER.createObjectNode();
        el.put("id", id);
        el.put("catalogType", catalogType);
        if (text != null) {
            el.put("text", text);
        }
        ArrayNode rectNode = el.putArray("rect");
        for (double v : rect) {
            rectNode.add(v);
        }
        el.put("sectionHint", sectionHint);
        el.put("interactive", interactive);
        if (extra != null) {
            extra.forEach((k, v) -> el.set(k, MAPPER.valueToTree(v)));
        }
        return el;
    }

    /** 合成 DOM（字段与前端 url-capture.mjs 的 pageExtract 输出形状一致）。 */
    public static ObjectNode sampleDom(boolean withCanvas) {
        ObjectNode dom = MAPPER.createObjectNode();
        dom.put("title", "Example Fixture");
        ObjectNode tokens = dom.putObject("tokens");
        ArrayNode colors = tokens.putArray("colors");
        colors.add("#1677ff");
        colors.add("#1f2937");
        tokens.put("fontFamily", "Inter");
        ArrayNode fontSizes = tokens.putArray("fontSizes");
        fontSizes.add(14);
        fontSizes.add(20);
        tokens.put("radius", 6);

        ArrayNode elements = dom.putArray("elements");
        elements.add(element("el-root", "page-shell", null, new double[]{0, 0, 1440, 900}, "page", false,
                Map.of("style", Map.of("fill", "#f5f7fa"))));
        elements.add(element("el-header", "header", "Example Fixture", new double[]{0, 0, 1440, 56}, "header", false,
                Map.of("style", Map.of("fill", "#ffffff", "color", "#1f2937"), "flags", List.of("sticky"))));
        elements.add(element("el-heading", "heading", "示例复刻页面", new double[]{24, 72, 320, 32}, "header", false,
                Map.of("style", Map.of("color", "#1f2937", "fontSize", 20, "fontWeight", 700))));
        elements.add(element("el-button", "button", "查询", new double[]{1200, 70, 120, 36}, "header", true,
                Map.of("style", Map.of("fill", "#1677ff", "color", "#ffffff"), "icon", "search")));
        elements.add(element("el-table", "data-table", "订单列表", new double[]{24, 140, 1392, 280}, "main", false,
                Map.of("style", Map.of("fill", "#ffffff"))));
        elements.add(element("el-chart", "chart-line", "月度趋势", new double[]{24, 440, 600, 240}, "main", false,
                Map.of("style", Map.of("fill", "#ffffff"),
                        "chart", Map.of("type", "line", "title", "月度趋势",
                                "series", List.of("销售额"), "categories", List.of("1月", "2月", "3月")))));
        elements.add(element("el-input", "input", "请输入", new double[]{24, 700, 240, 36}, "main", true,
                Map.of("style", Map.of("fill", "#ffffff", "color", "#6b7280"))));
        elements.add(element("el-link", "link", "了解更多", new double[]{300, 700, 120, 24}, "main", true,
                Map.of("style", Map.of("color", "#1677ff"))));
        elements.add(element("el-mystery", "mystery-widget", "未知组件", new double[]{1000, 700, 200, 60}, "main", false, null));
        dom.put("truncatedElements", 0);

        ObjectNode markers = dom.putObject("markers");
        markers.putArray("iframes").addObject()
                .put("src", "https://ads.example.com/embed").put("title", "Ad");
        markers.putObject("shadowDom").put("openHosts", 1).putArray("hosts").addObject()
                .put("tag", "my-card").put("id", "card-1").put("cls", "shadow-card");
        markers.putArray("hiddenTexts").addObject()
                .put("text", "仅读屏可见说明").put("tag", "span").put("reason", "sr-only");
        markers.putArray("duplicateTexts").add("重复标题");
        ArrayNode canvases = markers.putArray("canvases");
        if (withCanvas) {
            ObjectNode canvas = canvases.addObject();
            canvas.put("id", "canvas-1");
            canvas.putArray("rect").add(660).add(440).add(300).add(240);
            canvas.put("chartParsed", false);
        }
        markers.putArray("svgCharts");
        markers.putArray("pseudoTexts").addObject()
                .put("elementId", "pseudo-1").put("text", "必填").put("pseudo", "::before");
        markers.put("forms", 1);
        markers.put("tables", 1);
        markers.put("charts", 1);
        markers.put("images", 2);
        markers.put("icons", 3);
        markers.put("links", 1);
        markers.put("buttons", 1);
        markers.put("inputs", 1);
        markers.put("loginPasswordFields", 0);

        ArrayNode unmapped = dom.putArray("unmapped");
        unmapped.addObject().put("elementId", "iframe-1").put("reason", "IFRAME_NOT_PARSED")
                .put("suggestion", "iframe 内容未解析，可按需人工补充");
        if (withCanvas) {
            unmapped.addObject().put("elementId", "canvas-1").put("reason", "CANVAS_CHART_UNPARSED")
                    .put("suggestion", "使用 VLM 补全图表类型/系列或人工确认");
        }
        return dom;
    }

    public static UrlCaptureResult sampleCapture(boolean withCanvas) {
        ObjectNode dom = sampleDom(withCanvas);
        Map<String, byte[]> screenshots = new LinkedHashMap<>();
        screenshots.put("1440", png(1440, 900));
        screenshots.put("768", png(768, 900));
        screenshots.put("390", png(390, 900));
        Map<String, Object> shotMeta = new LinkedHashMap<>();
        shotMeta.put("1440", Map.of("width", 1440, "height", 900, "bytes", screenshots.get("1440").length));
        shotMeta.put("768", Map.of("width", 768, "height", 900, "bytes", screenshots.get("768").length));
        shotMeta.put("390", Map.of("width", 390, "height", 900, "bytes", screenshots.get("390").length));

        List<com.fasterxml.jackson.databind.JsonNode> resources = new ArrayList<>();
        ObjectNode r1 = MAPPER.createObjectNode();
        r1.put("url", "https://example.com/assets/app.css");
        r1.put("initiatorType", "link");
        r1.put("transferSize", 2048);
        resources.add(r1);

        ObjectNode accessibility = MAPPER.createObjectNode();
        accessibility.put("nodeCount", 12);
        accessibility.putArray("nodes");

        List<com.fasterxml.jackson.databind.JsonNode> layoutTree = new ArrayList<>();
        ObjectNode lt1 = MAPPER.createObjectNode();
        lt1.put("tag", "main");
        lt1.put("x", 24);
        lt1.put("y", 140);
        lt1.put("w", 1392);
        lt1.put("h", 280);
        layoutTree.add(lt1);

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("durationMs", 1234);
        metrics.put("requestCount", 9);
        metrics.put("blockedNonGet", 1);
        metrics.put("blockedHosts", 2);
        metrics.put("downloadsBlocked", 0);

        ArrayNode unmapped = (ArrayNode) dom.get("unmapped");
        List<com.fasterxml.jackson.databind.JsonNode> unmappedList = new ArrayList<>();
        unmapped.forEach(unmappedList::add);

        return new UrlCaptureResult(
                "https://example.com/fixture",
                "https://example.com/fixture",
                200,
                "text/html",
                "Example Fixture",
                MAPPER.valueToTree(Map.of("allowed", true, "note", "robots.txt allowed")),
                List.of("https://example.com/start", "https://example.com/fixture"),
                1,
                false,
                screenshots,
                shotMeta,
                dom,
                List.copyOf(resources),
                accessibility,
                List.copyOf(layoutTree),
                dom.get("markers"),
                List.copyOf(unmappedList),
                metrics,
                List.of(),
                "chromium-headless+playwright",
                1234L);
    }

    /** 内存版生成 run 仓储（行为与 MyBatis 实现口径一致：按 runId 存取 + 操作记录）。 */
    public static class InMemoryGenerationRepository implements StudioAiGenerationRepository {
        private final AtomicLong ids = new AtomicLong(700);
        private final Map<String, StudioAiGeneration> byRunId = new LinkedHashMap<>();
        public final List<String> operations = new ArrayList<>();

        @Override
        public synchronized int insert(StudioAiGeneration generation) {
            if (generation.getId() == null) {
                generation.setId(ids.incrementAndGet());
            }
            byRunId.put(generation.getRunId(), generation);
            operations.add("insert:" + generation.getRunId());
            return 1;
        }

        @Override
        public synchronized int updateRun(StudioAiGeneration generation) {
            if (generation.getRunId() != null) {
                byRunId.put(generation.getRunId(), generation);
            }
            operations.add("update:" + generation.getStatus());
            return 1;
        }

        @Override
        public synchronized StudioAiGeneration selectById(Long id) {
            return byRunId.values().stream().filter(r -> id != null && id.equals(r.getId())).findFirst().orElse(null);
        }

        @Override
        public synchronized StudioAiGeneration selectByRunId(String runId) {
            return byRunId.get(runId);
        }

        @Override
        public synchronized List<StudioAiGeneration> selectListByCondition(Long projectId, Long pageId, String status, int limit) {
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

        public synchronized List<String> runIds() {
            return new ArrayList<>(byRunId.keySet());
        }
    }

    /** Fake 抓取端口：可返回预置结果、抛出预置异常，或交给自定义处理器（用于取消/阻塞场景）。 */
    public static class FakeCapturePort implements UrlCapturePort {
        private UrlCaptureResult result;
        private RuntimeException failure;
        private BiFunction<UrlCaptureRequest, UrlCancelHandle, UrlCaptureResult> handler;
        public final List<UrlCaptureRequest> requests = new ArrayList<>();

        public FakeCapturePort result(UrlCaptureResult result) {
            this.result = result;
            return this;
        }

        public FakeCapturePort failure(RuntimeException failure) {
            this.failure = failure;
            return this;
        }

        public FakeCapturePort handler(BiFunction<UrlCaptureRequest, UrlCancelHandle, UrlCaptureResult> handler) {
            this.handler = handler;
            return this;
        }

        @Override
        public UrlCaptureResult capture(UrlCaptureRequest request, UrlCancelHandle cancelHandle) {
            requests.add(request);
            if (handler != null) {
                return handler.apply(request, cancelHandle);
            }
            if (failure != null) {
                throw failure;
            }
            return result;
        }
    }

    /** Fake VLM：按调用顺序返回预置结果并记录请求（断言 capability/图片 data URL/提示词）。 */
    public static class FakeVlmPort implements VisionVlmPort {
        private final Deque<VlmResult> queue = new ArrayDeque<>();
        private RuntimeException failure;
        public final List<VlmRequest> requests = new ArrayList<>();

        public FakeVlmPort enqueueText(String content) {
            queue.add(new VlmResult(content, "stop", "vision-primary-deepseek-v4.1-flash-1214",
                    "deepseek-v4.1-flash-1214", 120, 80, 1));
            return this;
        }

        public FakeVlmPort enqueue(String content, String finishReason) {
            queue.add(new VlmResult(content, finishReason, "vision-primary-deepseek-v4.1-flash-1214",
                    "deepseek-v4.1-flash-1214", 120, 80, 1));
            return this;
        }

        public FakeVlmPort failWith(RuntimeException failure) {
            this.failure = failure;
            return this;
        }

        @Override
        public VlmResult complete(VlmRequest request) {
            requests.add(request);
            if (failure != null) {
                throw failure;
            }
            VlmResult next = queue.pollFirst();
            if (next == null) {
                return new VlmResult("{\"charts\":[],\"archetype\":\"detail\",\"semantics\":{},\"notes\":\"\"}",
                        "stop", "vision-default", "fake-vision", 10, 5, 1);
            }
            return next;
        }
    }
}
