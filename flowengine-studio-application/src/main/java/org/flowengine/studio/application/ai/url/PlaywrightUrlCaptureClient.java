package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * 20261227-chenweihua STUDIO-AI-22 WP1：通过独立 node 子进程执行受控 URL 抓取 worker。
 * <p>
 * 形态与 AI-21 {@code PlaywrightDraftRenderer} 一致：Java 进程不直接联网抓取目标页，而是以独立
 * worker 子进程（{@code ddsoft-oa-web/scripts/studio/url-capture.mjs} + 本机 ms-playwright Chromium）
 * 完成 SSRF 校验、robots.txt、只读渲染、多视口截图与 DOM 抽取；子进程超时/取消时强制销毁。
 * 不打印/落盘 URL 查询串里的潜在敏感参数、cookie、token 或密钥。
 */
@Slf4j
@Component
public class PlaywrightUrlCaptureClient implements UrlCapturePort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final UrlSettings settings;

    @Autowired
    public PlaywrightUrlCaptureClient(UrlSettings settings) {
        this.settings = settings == null ? new UrlSettings() : settings;
    }

    @Override
    public UrlCaptureResult capture(UrlCaptureRequest request, UrlCancelHandle cancelHandle) {
        long started = System.currentTimeMillis();
        if (request == null || request.url() == null || request.url().isBlank()) {
            throw new UrlException(UrlConstants.ERR_BAD_REQUEST, "抓取 URL 不能为空");
        }
        String script = settings.getCaptureScript();
        if (script == null || script.isBlank() || !Files.isRegularFile(Path.of(script))) {
            throw new UrlException(UrlConstants.ERR_SCRIPT_MISSING,
                    "URL 抓取 worker 脚本不存在: " + safePath(script));
        }
        if (cancelHandle != null) {
            cancelHandle.throwIfCancelled();
        }
        String node = settings.getNodeCommand() == null || settings.getNodeCommand().isBlank()
                ? "node" : settings.getNodeCommand().trim();
        Path outDir = null;
        Path logFile = null;
        try {
            outDir = Files.createTempDirectory("studio-url-capture-");
            Path outJson = outDir.resolve("capture.json");
            logFile = Files.createTempFile("studio-url-capture-", ".log");
            List<String> cmd = buildCommand(node, script, outDir, outJson, request.url());
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.redirectOutput(logFile.toFile());
            Process process = pb.start();
            if (cancelHandle != null) {
                cancelHandle.onCancel(process::destroyForcibly);
            }
            long timeout = Math.max(10_000L, settings.getCaptureProcessTimeoutMs());
            boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new UrlException(UrlConstants.ERR_TIMEOUT,
                        "URL 抓取 worker 超时（" + timeout + "ms）", true);
            }
            if (cancelHandle != null && cancelHandle.isCancelled()) {
                throw new UrlException(UrlConstants.ERR_CANCELLED, "URL 抓取已取消");
            }
            int exit = process.exitValue();
            JsonNode json = Files.isRegularFile(outJson) ? readJson(outJson) : null;
            if (json == null) {
                String log = readLog(logFile);
                throw new UrlException(UrlConstants.ERR_CAPTURE_FAILED,
                        "URL 抓取 worker 无结果输出（exit=" + exit + "）" + (log.isBlank() ? "" : ": " + safe(log)));
            }
            boolean ok = json.path("ok").asBoolean(false);
            if (!ok || exit != 0) {
                String code = json.path("errorCode").asText(UrlConstants.ERR_CAPTURE_FAILED);
                if (UrlConstants.ERR_CANCELLED.equals(code)) {
                    throw new UrlException(code, "URL 抓取已取消");
                }
                String message = json.path("error").asText("URL 抓取失败");
                throw new UrlException(code, sanitize(message), true);
            }
            return parseResult(json, outDir, request, System.currentTimeMillis() - started);
        } catch (UrlException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UrlException(UrlConstants.ERR_INTERNAL, "URL 抓取被中断", e);
        } catch (Exception e) {
            log.warn("[StudioAiUrl][capture] worker 执行异常: {}", safe(e.getMessage()));
            throw new UrlException(UrlConstants.ERR_CAPTURE_FAILED,
                    "URL 抓取执行失败: " + safe(e.getMessage()), e);
        } finally {
            if (cancelHandle != null) {
                cancelHandle.clearCancelActions();
            }
            deleteRecursively(outDir);
            if (logFile != null) {
                try {
                    Files.deleteIfExists(logFile);
                } catch (IOException ignored) {
                    // 临时日志清理失败不影响结果
                }
            }
        }
    }

    private List<String> buildCommand(String node, String script, Path outDir, Path outJson, String url) {
        List<String> cmd = new ArrayList<>();
        cmd.add(node);
        cmd.add(script);
        cmd.add("--url");
        cmd.add(url.trim());
        cmd.add("--out-dir");
        cmd.add(outDir.toAbsolutePath().toString());
        cmd.add("--out-json");
        cmd.add(outJson.toAbsolutePath().toString());
        cmd.add("--timeout-ms");
        cmd.add(String.valueOf(Math.max(1000L, settings.getTimeoutMs())));
        cmd.add("--max-redirects");
        cmd.add(String.valueOf(Math.max(0, settings.getMaxRedirects())));
        cmd.add("--max-response-bytes");
        cmd.add(String.valueOf(Math.max(1024L, settings.getMaxResponseBytes())));
        cmd.add("--max-total-bytes");
        cmd.add(String.valueOf(Math.max(1024L, settings.getMaxTotalBytes())));
        cmd.add("--max-subresource-requests");
        cmd.add(String.valueOf(Math.max(1, settings.getMaxSubresourceRequests())));
        cmd.add("--allowed-ports");
        cmd.add(joinInts(settings.allowedPortSet()));
        cmd.add("--allowed-domains");
        cmd.add(String.join(",", settings.allowedDomainList()));
        cmd.add("--internal-allowlist");
        cmd.add(String.join(",", settings.internalAllowlistEntries()));
        cmd.add("--block-private");
        cmd.add(String.valueOf(settings.isBlockPrivateNetworks()));
        cmd.add("--robots");
        cmd.add(String.valueOf(settings.isRobotsEnabled()));
        cmd.add("--user-agent");
        cmd.add(settings.getUserAgent());
        cmd.add("--width");
        cmd.add(String.valueOf(UrlConstants.VIEWPORT_WIDTH));
        cmd.add("--height");
        cmd.add(String.valueOf(UrlConstants.VIEWPORT_HEIGHT));
        cmd.add("--viewports");
        cmd.add("1440,768,390");
        cmd.add("--max-elements");
        cmd.add(String.valueOf(settings.safeMaxElements()));
        cmd.add("--settle-ms");
        cmd.add(String.valueOf(Math.max(0L, settings.getSettleMs())));
        cmd.add("--network-idle-ms");
        cmd.add(String.valueOf(Math.max(0L, settings.getNetworkIdleMs())));
        cmd.add("--locale");
        cmd.add(settings.getLocale() == null || settings.getLocale().isBlank() ? "en-US" : settings.getLocale());
        return cmd;
    }

    private static String joinInts(java.util.Set<Integer> values) {
        StringBuilder sb = new StringBuilder();
        for (Integer v : values) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(v);
        }
        return sb.toString();
    }

    private UrlCaptureResult parseResult(JsonNode json, Path outDir, UrlCaptureRequest request, long elapsedMs) {
        Map<String, byte[]> screenshots = new LinkedHashMap<>();
        Map<String, Object> screenshotMeta = new LinkedHashMap<>();
        JsonNode shots = json.path("screenshots");
        JsonNode shotMetaNode = json.path("screenshotMeta");
        if (shots.isObject()) {
            shots.fieldNames().forEachRemaining(label -> {
                String file = shots.path(label).asText(null);
                if (file == null || file.isBlank()) {
                    return;
                }
                Path p = outDir.resolve(file).normalize();
                if (!p.startsWith(outDir) || !Files.isRegularFile(p)) {
                    return;
                }
                try {
                    screenshots.put(label, Files.readAllBytes(p));
                } catch (IOException ignored) {
                    // 缺图时跳过该视口
                }
            });
        }
        if (shotMetaNode.isObject()) {
            shotMetaNode.fields().forEachRemaining(entry ->
                    screenshotMeta.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class)));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> metrics = json.path("metrics").isObject()
                ? MAPPER.convertValue(json.path("metrics"), LinkedHashMap.class) : new LinkedHashMap<>();
        List<JsonNode> resources = toNodeList(json.path("resources"));
        List<JsonNode> layoutTree = toNodeList(json.path("layoutTree"));
        List<JsonNode> unmapped = toNodeList(json.path("unmapped"));
        List<String> warnings = new ArrayList<>();
        if (json.path("warnings").isArray()) {
            for (JsonNode w : json.path("warnings")) {
                if (w.isTextual()) {
                    warnings.add(w.asText());
                }
            }
        }
        List<String> redirectChain = new ArrayList<>();
        if (json.path("redirectChain").isArray()) {
            for (JsonNode r : json.path("redirectChain")) {
                if (r.isTextual()) {
                    redirectChain.add(r.asText());
                }
            }
        }
        long durationMs = json.path("metrics").path("durationMs").asLong(elapsedMs);
        UrlCaptureResult result = new UrlCaptureResult(
                json.path("requestedUrl").asText(UrlSecurityPolicy.sanitizeUrlForAudit(request.url())),
                json.path("finalUrl").asText(UrlSecurityPolicy.sanitizeUrlForAudit(request.url())),
                json.path("httpStatus").asInt(0),
                json.path("contentType").asText(""),
                json.path("title").asText(""),
                json.path("robots"),
                List.copyOf(redirectChain),
                json.path("redirectCount").asInt(0),
                json.path("loadTimedOut").asBoolean(false),
                Map.copyOf(screenshots),
                screenshotMeta,
                json.path("dom"),
                resources,
                json.path("accessibility"),
                layoutTree,
                json.path("markers"),
                unmapped,
                metrics,
                List.copyOf(warnings),
                json.path("engine").asText("chromium-headless+playwright"),
                durationMs);
        log.info("[StudioAiUrl][capture] 抓取完成 url={} status={} elements={} screenshots={} requests={} blockedNonGet={} blockedHosts={} duration={}ms",
                result.finalUrl(), result.httpStatus(),
                result.dom() == null ? 0 : result.dom().path("elements").size(),
                screenshots.keySet(), metrics.get("requestCount"), metrics.get("blockedNonGet"),
                metrics.get("blockedHosts"), durationMs);
        return result;
    }

    private static List<JsonNode> toNodeList(JsonNode array) {
        List<JsonNode> out = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                out.add(item);
            }
        }
        return List.copyOf(out);
    }

    private static JsonNode readJson(Path file) {
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.isBlank()) {
                return null;
            }
            JsonNode node = MAPPER.readTree(text);
            return node != null && node.isObject() ? node : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String readLog(Path logFile) {
        try {
            if (logFile == null || !Files.isRegularFile(logFile)) {
                return "";
            }
            return sanitize(Files.readString(logFile, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return "";
        }
    }

    private static void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // ignore
                }
            });
        } catch (IOException ignored) {
            // ignore
        }
    }

    private static String safePath(String path) {
        if (path == null) {
            return "null";
        }
        String name = Path.of(path).getFileName().toString();
        return name.length() > 80 ? name.substring(0, 80) : name;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        return sanitize(message.length() > 240 ? message.substring(0, 240) : message);
    }

    static String sanitize(String message) {
        if (message == null) {
            return "unknown";
        }
        String cleaned = message
                .replaceAll("(?i)data:[a-z/+.-]+;base64,[A-Za-z0-9+/=\\s]+", "[data]")
                .replaceAll("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer ****")
                .replaceAll("(?i)(cookie|authorization|set-cookie|token)\\s*[:=]\\s*[^\\s,;]+", "$1: ****")
                .replaceAll("token=[A-Za-z0-9_-]{8,}", "token=[redacted]");
        return cleaned.length() > 300 ? cleaned.substring(0, 300) : cleaned;
    }
}
