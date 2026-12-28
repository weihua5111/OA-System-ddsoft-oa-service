package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.flowengine.studio.application.ai.vision.mapping.SirCatalogMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-22 WP1 真实抓取集成测试（独立 node 子进程 + 本机 ms-playwright Chromium + 本地 HttpServer 夹具）：
 * <ul>
 *   <li>安全负例：默认拦截 127.0.0.1（无管理员内网白名单）、非 http/https 协议、元数据/内网重定向逐跳拦截、
 *       重定向循环上限、robots.txt 禁止与 5xx 拒绝、401/登录表单 → URL_AUTH_REQUIRED、404 → URL_HTTP_STATUS、
 *       附件下载拦截、非 HTML 二进制拦截、超大响应拦截；</li>
 *   <li>只读校验：页面内 fetch/XHR/表单 POST 全部拦截（服务端 POST 计数为 0）；</li>
 *   <li>真实抽取：多视口截图（1440/768/390）、DOM 元素、计算样式/布局树/无障碍树、资源清单、
 *       iframe / shadow DOM / 隐藏文本 / 重复文本 / canvas / pseudo 文本标记与 unmapped、图片占位不热链。</li>
 * </ul>
 */
@Tag("local")
class UrlCaptureNodeIntegrationTest {

    private static final Path CAPTURE_SCRIPT = Path.of("D:\\dev\\ddsoft-oa-web\\scripts\\studio\\url-capture.mjs");
    private static final byte[] IMG_PNG = UrlTestSupport.png(40, 40);

    private HttpServer server;
    private int port;
    private final AtomicInteger postCount = new AtomicInteger();
    private volatile String robotsMode = "404";

    @BeforeEach
    void setUp() throws IOException {
        assertTrue(Files.isRegularFile(CAPTURE_SCRIPT), "抓取 worker 脚本应存在: " + CAPTURE_SCRIPT);
        postCount.set(0);
        robotsMode = "404";
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.createContext("/", this::handle);
        server.start();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    // ------------------------------------------------------------------ 夹具

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if ("POST".equalsIgnoreCase(method)) {
                postCount.incrementAndGet();
            }
            try {
                exchange.getRequestBody().readAllBytes();
            } catch (IOException ignored) {
                // ignore body
            }
            switch (path) {
                case "/robots.txt" -> {
                    if ("disallow".equals(robotsMode)) {
                        send(exchange, 200, "text/plain; charset=utf-8", "User-agent: *\nDisallow: /private\n");
                    } else if ("error".equals(robotsMode)) {
                        send(exchange, 503, "text/plain; charset=utf-8", "robots unavailable");
                    } else {
                        send(exchange, 404, "text/plain; charset=utf-8", "not found");
                    }
                }
                case "/page" -> send(exchange, 200, "text/html; charset=utf-8", FIXTURE_PAGE);
                case "/private" -> send(exchange, 200, "text/html; charset=utf-8",
                        "<!doctype html><html><head><title>Private</title></head><body><p>private page</p></body></html>");
                case "/frame.html" -> send(exchange, 200, "text/html; charset=utf-8",
                        "<!doctype html><html><body><p>embedded frame</p></body></html>");
                case "/img.png" -> sendBytes(exchange, 200, "image/png", IMG_PNG);
                case "/post-target" -> send(exchange, 200, "text/plain; charset=utf-8", "ok");
                case "/redirect-page" -> redirect(exchange, "/page");
                case "/redirect-meta" -> redirect(exchange, "http://169.254.169.254/latest/meta-data/");
                case "/redirect-internal" -> redirect(exchange, "http://10.0.0.1/secret");
                case "/redirect-file" -> redirect(exchange, "file:///etc/passwd");
                case "/redirect-loop" -> redirect(exchange, "/redirect-loop");
                case "/huge" -> send(exchange, 200, "text/html; charset=utf-8",
                        "<!doctype html><html><body><p>" + "超长内容".repeat(8000) + "</p></body></html>");
                case "/download" -> {
                    exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"report.pdf\"");
                    sendBytes(exchange, 200, "application/pdf", "%PDF-1.4 fake".getBytes(StandardCharsets.UTF_8));
                }
                case "/binary" -> sendBytes(exchange, 200, "application/octet-stream",
                        new byte[]{0x00, 0x01, 0x02, 0x03, 0x04});
                case "/login" -> send(exchange, 401, "text/html; charset=utf-8",
                        "<!doctype html><html><body><p>Unauthorized</p></body></html>");
                case "/login-form" -> send(exchange, 200, "text/html; charset=utf-8",
                        "<!doctype html><html><head><title>Sign in</title></head><body>"
                                + "<form method=\"post\" action=\"/post-target\"><label>账号<input name=\"u\"></label>"
                                + "<label>密码<input type=\"password\" name=\"p\"></label></form></body></html>");
                case "/slow" -> {
                    try {
                        Thread.sleep(2500);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                    send(exchange, 200, "text/html; charset=utf-8", "<html><body>slow</body></html>");
                }
                default -> send(exchange, 404, "text/html; charset=utf-8",
                        "<!doctype html><html><body><p>Not Found</p></body></html>");
            }
        } catch (RuntimeException e) {
            try {
                send(exchange, 500, "text/plain; charset=utf-8", "fixture error");
            } catch (IOException ignored) {
                // ignore
            }
        } finally {
            exchange.close();
        }
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        sendBytes(exchange, status, contentType, body.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
    }

    private UrlSettings fixtureSettings(boolean allowInternal) {
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(CAPTURE_SCRIPT.toString());
        settings.setNodeCommand("node");
        settings.setTimeoutMs(20_000L);
        settings.setCaptureProcessTimeoutMs(90_000L);
        settings.setNetworkIdleMs(900L);
        settings.setSettleMs(150L);
        settings.setAllowedPorts("80,443," + port);
        settings.setInternalAllowlist(allowInternal ? "127.0.0.1" : "");
        return settings;
    }

    private UrlCaptureResult capture(UrlSettings settings, String path) {
        PlaywrightUrlCaptureClient client = new PlaywrightUrlCaptureClient(settings);
        return client.capture(new UrlCaptureRequest("run-it-" + System.nanoTime(), "tenant-a", 1001L,
                "http://127.0.0.1:" + port + path), new UrlCancelHandle());
    }

    private UrlException captureError(UrlSettings settings, String path) {
        return assertThrows(UrlException.class, () -> capture(settings, path));
    }

    // ------------------------------------------------------------------ 安全负例

    @Test
    void defaultPolicyBlocksLoopbackWithoutAdminInternalAllowlist() {
        UrlSettings settings = fixtureSettings(false);

        UrlException error = captureError(settings, "/page");

        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, error.code());
        assertEquals(0, postCount.get(), "被拦截时不得请求目标页面");
    }

    @Test
    void nonHttpSchemesAndMetadataAreRejectedByWorker() {
        UrlSettings settings = fixtureSettings(true);
        PlaywrightUrlCaptureClient client = new PlaywrightUrlCaptureClient(settings);

        assertEquals(UrlConstants.ERR_SCHEME_NOT_ALLOWED, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s1", "t", 1L, "file:///C:/Windows/win.ini"),
                        new UrlCancelHandle())).code());
        assertEquals(UrlConstants.ERR_SCHEME_NOT_ALLOWED, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s2", "t", 1L, "gopher://127.0.0.1:" + port + "/"),
                        new UrlCancelHandle())).code());
        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s3", "t", 1L, "http://169.254.169.254/latest/meta-data/"),
                        new UrlCancelHandle())).code());
        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s4", "t", 1L, "http://localhost:" + port + "/page"),
                        new UrlCancelHandle())).code());
        assertEquals(UrlConstants.ERR_USERINFO_NOT_ALLOWED, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s5", "t", 1L,
                        "http://user:pass@127.0.0.1:" + port + "/page"), new UrlCancelHandle())).code());
        assertEquals(UrlConstants.ERR_PORT_NOT_ALLOWED, assertThrows(UrlException.class,
                () -> client.capture(new UrlCaptureRequest("run-s6", "t", 1L, "http://127.0.0.1:1/"),
                        new UrlCancelHandle())).code());
        // 数值型 IPv4 编码（十进制 2130706433 == 127.0.0.1）：默认策略（无管理员内网白名单）必须拦截
        UrlSettings strictSettings = fixtureSettings(false);
        PlaywrightUrlCaptureClient strictClient = new PlaywrightUrlCaptureClient(strictSettings);
        UrlException numericError = assertThrows(UrlException.class,
                () -> strictClient.capture(new UrlCaptureRequest("run-s7", "t", 1L,
                        "http://2130706433:" + port + "/page"), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, numericError.code(),
                "detail=" + numericError.getMessage());
    }

    @Test
    void redirectsToMetadataInternalNonAllowlistedAndFileSchemeAndLoopsAreBlocked() {
        UrlSettings settings = fixtureSettings(true);

        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, captureError(settings, "/redirect-meta").code());
        assertEquals(UrlConstants.ERR_BLOCKED_PRIVATE_ADDRESS, captureError(settings, "/redirect-internal").code());
        assertEquals(UrlConstants.ERR_SCHEME_NOT_ALLOWED, captureError(settings, "/redirect-file").code());
        UrlException loopError = captureError(settings, "/redirect-loop");
        assertEquals(UrlConstants.ERR_TOO_MANY_REDIRECTS, loopError.code(), "detail=" + loopError.getMessage());
        assertEquals(0, postCount.get());
    }

    @Test
    void sameOriginRedirectIsFollowedAndRecorded() {
        UrlSettings settings = fixtureSettings(true);

        UrlCaptureResult result = capture(settings, "/redirect-page");

        assertEquals(200, result.httpStatus());
        assertTrue(result.finalUrl().endsWith("/page"));
        assertEquals(1, result.redirectCount());
        assertEquals(2, result.redirectChain().size());
        assertTrue(result.redirectChain().get(0).endsWith("/redirect-page"));
        assertTrue(result.redirectChain().get(1).endsWith("/page"));
        assertFalse(result.loadTimedOut());
    }

    @Test
    void robotsDisallowAndRobotsServerErrorBlockCapture() {
        UrlSettings settings = fixtureSettings(true);

        robotsMode = "disallow";
        assertEquals(UrlConstants.ERR_ROBOTS_DISALLOWED, captureError(settings, "/private").code());

        robotsMode = "error";
        assertEquals(UrlConstants.ERR_ROBOTS_DISALLOWED, captureError(settings, "/page").code());
        assertEquals(0, postCount.get(), "robots 拒绝后不得请求目标页面");
    }

    @Test
    void authRequiredAndHttpErrorStatusesAreReported() {
        UrlSettings settings = fixtureSettings(true);

        assertEquals(UrlConstants.ERR_AUTH_REQUIRED, captureError(settings, "/login").code());
        assertEquals(UrlConstants.ERR_AUTH_REQUIRED, captureError(settings, "/login-form").code());
        assertEquals(UrlConstants.ERR_HTTP_STATUS, captureError(settings, "/notfound").code());
    }

    @Test
    void downloadsBinaryAndOversizedResponsesAreBlocked() {
        UrlSettings settings = fixtureSettings(true);

        UrlException downloadError = captureError(settings, "/download");
        assertEquals(UrlConstants.ERR_DOWNLOAD_BLOCKED, downloadError.code(), "detail=" + downloadError.getMessage());
        UrlException binaryError = captureError(settings, "/binary");
        assertEquals(UrlConstants.ERR_UNSUPPORTED_CONTENT_TYPE, binaryError.code(), "detail=" + binaryError.getMessage());

        settings.setMaxResponseBytes(4096L);
        UrlException hugeError = captureError(settings, "/huge");
        assertEquals(UrlConstants.ERR_RESPONSE_TOO_LARGE, hugeError.code(), "detail=" + hugeError.getMessage());
    }

    @Test
    void slowTargetTimesOutWithStableCode() {
        UrlSettings settings = fixtureSettings(true);
        settings.setTimeoutMs(1200L);
        settings.setCaptureProcessTimeoutMs(30_000L);

        UrlException error = captureError(settings, "/slow");

        assertEquals(UrlConstants.ERR_TIMEOUT, error.code());
        assertTrue(error.retryable());
    }

    // ------------------------------------------------------------------ 真实抽取 + 只读

    @Test
    void capturesReadonlyFixtureWithMarkersScreenshotsAndNoPostMutation() {
        UrlSettings settings = fixtureSettings(true);

        UrlCaptureResult result = capture(settings, "/page");

        // 主响应元信息
        assertEquals(200, result.httpStatus());
        assertTrue(result.contentType().toLowerCase().contains("text/html"));
        assertEquals("Fixture Page", result.title());
        assertTrue(result.metrics().get("requestCount") instanceof Number rc && rc.intValue() >= 1,
                "应统计资源请求数: " + result.metrics());
        assertEquals("chromium-headless+playwright", result.engine());

        // 只读：页面脚本里的 fetch POST/XHR POST/表单 POST 全部被拦截，服务端收到的 POST 数为 0
        int blockedNonGet = ((Number) result.metrics().get("blockedNonGet")).intValue();
        assertTrue(blockedNonGet >= 1, "应拦截至少一次非 GET 请求（POST 表单/fetch/XHR），实际 blockedNonGet=" + blockedNonGet);
        assertEquals(0, postCount.get(), "只读抓取不得把 POST 请求发到目标服务端");

        // 多视口截图：1440×900 主视口 + 768 + 390，PNG 魔数正确
        assertNotNull(result.primaryScreenshot());
        assertTrue(result.primaryScreenshot().length > 500, "主视口截图应有实际像素内容");
        assertPng(result.primaryScreenshot());
        assertNotNull(result.screenshot("768"));
        assertPng(result.screenshot("768"));
        assertNotNull(result.screenshot("390"));
        assertPng(result.screenshot("390"));
        assertTrue(result.screenshotMeta().containsKey("1440"));
        assertTrue(result.screenshotMeta().containsKey("768"));
        assertTrue(result.screenshotMeta().containsKey("390"));

        // DOM 抽取：元素覆盖表格/按钮/输入框/链接/图片/文本，样式与 bbox 有效
        JsonNode elements = result.dom().path("elements");
        assertTrue(elements.isArray() && elements.size() >= 8, "应抽取到足够元素，实际=" + elements.size());
        boolean hasTable = false;
        boolean hasButton = false;
        boolean hasInput = false;
        boolean hasLink = false;
        boolean hasImage = false;
        boolean hasText = false;
        for (JsonNode el : elements) {
            String type = el.path("catalogType").asText("");
            switch (type) {
                case "table" -> hasTable = true;
                case "button" -> hasButton = true;
                case "input" -> hasInput = true;
                case "link" -> hasLink = true;
                case "image" -> {
                    hasImage = true;
                    JsonNode flags = el.path("flags");
                    boolean placeholderFlag = false;
                    for (JsonNode f : flags) {
                        if ("image-placeholder".equals(f.asText())) {
                            placeholderFlag = true;
                        }
                    }
                    assertTrue(placeholderFlag, "外部/站点图片应标记为占位、不进入 UI 文档热链");
                }
                case "text" -> hasText = true;
                default -> {
                }
            }
            assertTrue(el.path("rect").isArray() && el.path("rect").size() == 4);
            assertTrue(el.path("sectionHint").isTextual());
        }
        assertTrue(hasTable, "应识别表格");
        assertTrue(hasButton, "应识别按钮");
        assertTrue(hasInput, "应识别输入框");
        assertTrue(hasLink, "应识别链接");
        assertTrue(hasImage, "应识别图片占位");
        assertTrue(hasText, "应识别文本");

        // 显式标记：iframe / shadow DOM / 隐藏文本 / 重复文本 / canvas / pseudo 文本
        JsonNode markers = result.markers();
        assertEquals(1, markers.path("iframes").size(), "应标记 iframe");
        assertTrue(markers.path("shadowDom").path("openHosts").asInt(0) >= 1, "应标记 open shadow DOM");
        assertTrue(markers.path("shadowDom").path("extractedElements").asInt(0) >= 1, "应抽取 shadow DOM 内元素");
        boolean hiddenRecorded = false;
        for (JsonNode h : markers.path("hiddenTexts")) {
            if (h.path("text").asText("").contains("SecretHidden")) {
                hiddenRecorded = true;
            }
        }
        assertTrue(hiddenRecorded, "隐藏文本应记录在 markers.hiddenTexts: " + markers.path("hiddenTexts"));
        boolean duplicateRecorded = false;
        for (JsonNode d : markers.path("duplicateTexts")) {
            if (d.path("text").asText("").contains("示例复刻页面") && d.path("count").asInt(0) >= 2) {
                duplicateRecorded = true;
            }
        }
        assertTrue(duplicateRecorded, "重复文本应记录在 markers.duplicateTexts: " + markers.path("duplicateTexts"));
        assertEquals(1, markers.path("canvases").size(), "应标记 canvas 图表");
        assertFalse(markers.path("canvases").get(0).path("chartParsed").asBoolean(true),
                "未解析的 canvas 图表 chartParsed=false");
        boolean pseudoRecorded = false;
        for (JsonNode p : markers.path("pseudoTexts")) {
            if (p.path("content").asText("").contains("必填字段")) {
                pseudoRecorded = true;
            }
        }
        assertTrue(pseudoRecorded, "pseudo-element 文本应记录在 markers.pseudoTexts: " + markers.path("pseudoTexts"));
        assertTrue(markers.path("images").asInt(0) >= 1);
        assertTrue(markers.path("links").asInt(0) >= 1);
        assertEquals(1, markers.path("forms").asInt(0));

        // 无法解析内容显式进入 unmapped（iframe / canvas）
        List<String> unmappedReasons = new java.util.ArrayList<>();
        for (JsonNode u : result.unmapped()) {
            unmappedReasons.add(u.path("elementId").asText("") + "|" + u.path("reason").asText(""));
        }
        assertTrue(unmappedReasons.stream().anyMatch(r -> r.startsWith("iframe-1|IFRAME_NOT_PARSED")),
                "iframe 应进入 unmapped: " + unmappedReasons);
        assertTrue(unmappedReasons.stream().anyMatch(r -> r.startsWith("canvas-1|CANVAS_CHART_UNPARSED")),
                "未解析 canvas 应进入 unmapped: " + unmappedReasons);

        // 布局树 / 无障碍树 / 资源清单（脱敏）
        assertFalse(result.layoutTree().isEmpty(), "应抽取布局树");
        assertTrue(result.accessibility().path("nodeCount").asInt(0) > 0, "应抽取无障碍树");
        assertFalse(result.resources().isEmpty(), "应列出资源清单");
        for (JsonNode r : result.resources()) {
            String u = r.path("url").asText("");
            assertFalse(u.contains("?"), "资源清单 URL 应脱敏（去掉查询串）: " + u);
        }
        assertTrue(result.dom().path("tokens").path("colors").size() > 0, "应抽取颜色 token");

        // 真实 DOM 经 UrlDomSirBuilder 构建 SIR 后可被共享 Catalog 映射（端到端可用性）
        UrlDomSirBuilder builder = new UrlDomSirBuilder(new SirCatalogMapper());
        UrlDomSirBuilder.BuildOutcome build = builder.build(result, 1440, 900);
        assertTrue(build.elementCount() >= 6, "真实页面应构建出足够 SIR 元素，实际=" + build.elementCount());
        assertTrue(build.summary().get("interactiveElements") instanceof Integer ie && ie >= 2,
                "真实页面应包含交互元素");
        assertNotNull(build.sir().getPerception().get("markers"));
        assertTrue(build.sir().getSections().size() >= 1);
        assertNotNull(build.sir().toJson());

        // 只跑一次页面加载，POST 计数仍为 0
        assertEquals(0, postCount.get());
    }

    private static void assertPng(byte[] bytes) {
        assertNotNull(bytes);
        assertTrue(bytes.length > 8, "PNG 字节过短");
        assertEquals((byte) 0x89, bytes[0]);
        assertEquals((byte) 'P', bytes[1]);
        assertEquals((byte) 'N', bytes[2]);
        assertEquals((byte) 'G', bytes[3]);
    }

    private static final String FIXTURE_PAGE = """
            <!doctype html>
            <html lang="zh-CN"><head><meta charset="utf-8"><title>Fixture Page</title>
            <style>
              body{margin:0;font-family:Inter,Arial,sans-serif;background:#f5f7fa;color:#1f2937}
              header{height:56px;background:#ffffff;border-bottom:1px solid #e5e7eb;display:flex;align-items:center;padding:0 16px}
              h1{font-size:20px;margin:0 16px 0 0}
              h2{font-size:16px;color:#1f2937}
              main{padding:16px}
              .hidden{display:none}
              .sr-only{position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0)}
              table{border-collapse:collapse;width:600px;margin:12px 0}
              td,th{border:1px solid #e5e7eb;padding:6px;font-size:13px}
              .pseudo::before{content:"必填字段";font-size:12px}
              button{background:#1677ff;color:#ffffff;border:0;padding:6px 14px;border-radius:4px}
              input{padding:6px;border:1px solid #cbd5e1;border-radius:4px}
            </style></head>
            <body>
            <header><h1>Fixture Page</h1><button id="search-btn">查询</button></header>
            <main>
              <p class="hidden">隐藏文本-SecretHidden</p>
              <span class="sr-only">读屏说明文本</span>
              <h2>示例复刻页面</h2>
              <h2>示例复刻页面</h2>
              <div class="pseudo">表单区块</div>
              <table><thead><tr><th>名称</th><th>金额</th></tr></thead>
                <tbody><tr><td>订单A</td><td>100</td></tr><tr><td>订单B</td><td>200</td></tr></tbody></table>
              <form id="f" action="/post-target" method="post"><input name="q" placeholder="请输入"></form>
              <div id="shadow-host"></div>
              <div style="width:320px;height:160px"><canvas id="chart-canvas" width="320" height="160"></canvas></div>
              <div><iframe src="/frame.html" title="嵌入框架" width="200" height="80"></iframe></div>
              <img src="/img.png" alt="示例图片" width="40" height="40">
              <a href="/more">了解更多</a>
            </main>
            <script>
              const host = document.getElementById('shadow-host');
              const shadow = host.attachShadow({mode:'open'});
              shadow.innerHTML = '<p>Shadow DOM 内容</p><button>影子按钮</button>';
              fetch('/post-target', {method:'POST', body:'a=1'}).catch(() => {});
              const xhr = new XMLHttpRequest(); xhr.open('POST', '/post-target');
              try { xhr.send('b=2'); } catch (e) {}
              setTimeout(() => {
                const form = document.getElementById('f');
                try { form.submit(); } catch (e) {}
              }, 80);
            </script>
            </body></html>
            """;
}
