package org.flowengine.studio.application.ai.url;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-22 WP1：URL 抓取 worker 子进程调用封装（不启动真实浏览器）：
 * 脚本缺失/非法请求/取消前置检查/子进程异常/worker 结构化错误码/worker 成功结果解析/日志脱敏。
 */
@Tag("local")
class PlaywrightUrlCaptureClientTest {

    @TempDir
    Path tempDir;

    private UrlCaptureRequest request(String url) {
        return new UrlCaptureRequest("run-1", "tenant-a", 1001L, url);
    }

    private PlaywrightUrlCaptureClient client(UrlSettings settings) {
        return new PlaywrightUrlCaptureClient(settings);
    }

    @Test
    void missingScriptIsReportedWithStableCode() {
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(tempDir.resolve("no-such-capture.mjs").toString());

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/"), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_SCRIPT_MISSING, error.code());
        assertFalse(error.getMessage().contains(tempDir.toString()), "错误消息不应暴露完整本地路径");
    }

    @Test
    void blankUrlRejectedBeforeSpawningWorker() {
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(tempDir.resolve("no-such-capture.mjs").toString());

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("   "), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_BAD_REQUEST, error.code());
    }

    @Test
    void preCancelledHandleAbortsBeforeSpawningWorker() {
        Path script = tempDir.resolve("dummy.mjs");
        writeScript(script, "process.exit(0);");
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());
        UrlCancelHandle handle = new UrlCancelHandle();
        handle.cancel();

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/"), handle));
        assertEquals(UrlConstants.ERR_CANCELLED, error.code());
    }

    @Test
    void missingNodeBinaryIsReportedAsCaptureFailed() {
        Path script = tempDir.resolve("dummy.mjs");
        writeScript(script, "process.exit(0);");
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());
        settings.setNodeCommand("no-such-node-binary-studio-ai-22");

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/"), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_CAPTURE_FAILED, error.code());
    }

    @Test
    void workerWithoutJsonOutputIsReportedAsCaptureFailed() {
        Path script = tempDir.resolve("silent-exit.mjs");
        writeScript(script, "process.exit(1);");
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());
        settings.setCaptureProcessTimeoutMs(15_000L);

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/"), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_CAPTURE_FAILED, error.code());
    }

    @Test
    void workerStructuredErrorCodeIsPropagatedAndSanitized() {
        Path script = tempDir.resolve("structured-error.mjs");
        writeScript(script, """
                import fs from 'node:fs';
                const args = process.argv.slice(2);
                const outJson = args[args.indexOf('--out-json') + 1];
                fs.writeFileSync(outJson, JSON.stringify({
                  ok: false,
                  errorCode: 'URL_ROBOTS_DISALLOWED',
                  error: 'robots.txt 禁止抓取 Bearer secret-token-123 token=abcdef123456 data:image/png;base64,iVBORw0KGgo=',
                  robots: { allowed: false, status: 200, rule: 'Disallow: /private' },
                  warnings: []
                }), 'utf8');
                process.exit(1);
                """);
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/private"), new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_ROBOTS_DISALLOWED, error.code());
        assertTrue(error.retryable(), "抓取类失败标记为可重试");
        assertFalse(error.getMessage().contains("secret-token"), "错误消息不得泄露 token");
        assertFalse(error.getMessage().contains("abcdef123456"));
        assertFalse(error.getMessage().contains("iVBORw0KGgo"));
    }

    @Test
    void workerSuccessJsonIsParsedWithScreenshotsDomAndMetrics() throws Exception {
        Path script = tempDir.resolve("success-worker.mjs");
        writeScript(script, """
                import fs from 'node:fs';
                import path from 'node:path';
                const args = process.argv.slice(2);
                const outDir = args[args.indexOf('--out-dir') + 1];
                const outJson = args[args.indexOf('--out-json') + 1];
                const png = Buffer.from('89504e470d0a1a0a0000000d49484452', 'hex');
                fs.writeFileSync(path.join(outDir, 'shot-1440.png'), png);
                const output = {
                  ok: true,
                  engine: 'chromium-headless+playwright',
                  requestedUrl: 'https://example.com/page',
                  finalUrl: 'https://example.com/page',
                  httpStatus: 200,
                  contentType: 'text/html; charset=utf-8',
                  title: 'Worker Fixture',
                  robots: { allowed: true, status: 200 },
                  redirectChain: ['https://example.com/start', 'https://example.com/page'],
                  redirectCount: 1,
                  loadTimedOut: false,
                  screenshots: { '1440': 'shot-1440.png' },
                  screenshotMeta: { '1440': { width: 1440, height: 900, bytes: 16 } },
                  dom: { title: 'Worker Fixture', tokens: { colors: ['#1677ff'] }, elements: [{ id: 'el-1', catalogType: 'text', text: 'Hello', rect: [0,0,100,20], sectionHint: 'main' }], markers: { iframes: [] }, unmapped: [] },
                  resources: [{ url: 'https://example.com/app.css', initiatorType: 'link', transferSize: 10 }],
                  accessibility: { nodeCount: 3, nodes: [] },
                  layoutTree: [{ tag: 'main', x: 0, y: 0, w: 100, h: 20 }],
                  markers: { iframes: [], canvases: [] },
                  unmapped: [],
                  metrics: { durationMs: 777, requestCount: 4, blockedNonGet: 2, blockedHosts: 0 },
                  warnings: ['w1']
                };
                fs.writeFileSync(outJson, JSON.stringify(output), 'utf8');
                process.stdout.write(JSON.stringify({ ok: true, elements: 1 }) + '\\n');
                """);
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());

        UrlCaptureResult result = client(settings).capture(
                request("https://example.com/page?token=secret"), new UrlCancelHandle());

        assertEquals("https://example.com/page", result.finalUrl());
        assertEquals(200, result.httpStatus());
        assertEquals("Worker Fixture", result.title());
        assertEquals(1, result.redirectCount());
        assertEquals(2, result.redirectChain().size());
        assertTrue(result.loadTimedOut() == false);
        assertNotNull(result.primaryScreenshot());
        assertEquals(16, result.primaryScreenshot().length);
        assertEquals((byte) 0x89, result.primaryScreenshot()[0]);
        assertNotNull(result.dom());
        assertEquals(1, result.dom().path("elements").size());
        assertEquals(1, result.resources().size());
        assertEquals(3, result.accessibility().path("nodeCount").asInt());
        assertEquals(1, result.layoutTree().size());
        assertNotNull(result.markers());
        assertEquals(777L, result.durationMs());
        assertEquals(2, ((Number) result.metrics().get("blockedNonGet")).intValue());
        assertEquals(1, result.warnings().size());
        assertEquals("chromium-headless+playwright", result.engine());

        Map<String, Object> summary = result.toSummary();
        assertFalse(summary.toString().contains("token=secret"), "摘要不得包含查询串中的敏感参数");
        assertFalse(summary.toString().contains("iVBOR"), "摘要不得包含截图 base64");
    }

    @Test
    void sanitizeMasksCredentialsAndDataUrls() {
        String raw = "Authorization: Bearer abc.def-123 cookie=sessionid123 data:image/png;base64,iVBORw0KGgo== token=abcdef123456";
        String cleaned = PlaywrightUrlCaptureClient.sanitize(raw);
        assertFalse(cleaned.contains("abc.def-123"));
        assertFalse(cleaned.contains("sessionid123"));
        assertFalse(cleaned.contains("iVBORw0KGgo"));
        assertFalse(cleaned.contains("abcdef123456"));
        assertTrue(cleaned.contains("****") || cleaned.contains("[redacted]") || cleaned.contains("[data]"));
    }

    private static void writeScript(Path script, String content) {
        try {
            Files.writeString(script, content, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void workerScriptArgumentInjectionIsNotPossibleViaUrl() throws Exception {
        // URL 作为独立参数传入；即便包含命令行风格字符也不会被 shell 解释（ProcessBuilder 非 shell 执行）
        Path script = tempDir.resolve("echo-args.mjs");
        writeScript(script, """
                import fs from 'node:fs';
                const args = process.argv.slice(2);
                const outJson = args[args.indexOf('--out-json') + 1];
                fs.writeFileSync(outJson, JSON.stringify({
                  ok: false, errorCode: 'URL_INVALID_URL', error: 'args=' + JSON.stringify(args)
                }), 'utf8');
                process.exit(1);
                """);
        UrlSettings settings = UrlTestSupport.defaultSettings();
        settings.setCaptureScript(script.toString());

        UrlException error = assertThrows(UrlException.class,
                () -> client(settings).capture(request("https://example.com/?x=$(whoami)&y=`id`"),
                        new UrlCancelHandle()));
        assertEquals(UrlConstants.ERR_INVALID_URL, error.code());
        assertTrue(error.getMessage().contains("https://example.com/?x=$(whoami)&y=`id`"));
        assertTrue(Base64.getEncoder().encodeToString("ok".getBytes(StandardCharsets.UTF_8)).length() > 0);
    }
}
