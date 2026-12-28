package org.flowengine.studio.application.ai.vision.render;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：后端 Playwright 草稿预览渲染器。
 * <p>
 * 通过 node 执行前端仓库只读脚本 {@code scripts/studio/render-draft-preview.mjs}，以一次性 token 的
 * 草稿预览 URL 为输入，固定视口（默认 1440×900 / DPR1 / 禁动画）截图；不落库页面、不改前端源码。
 * 失败时返回结构化失败结果，由 {@link DraftPreviewService} 按配置决定是否走 Java2D 确定性降级。
 */
@Slf4j
@Component
public class PlaywrightDraftRenderer implements DraftRenderPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final VisionSettings settings;

    public PlaywrightDraftRenderer(VisionSettings settings) {
        this.settings = settings;
    }

    @Override
    public String name() {
        return "playwright";
    }

    @Override
    public DraftRenderResult render(DraftRenderRequest request) {
        long started = System.currentTimeMillis();
        if (request == null || request.previewUrl() == null || request.previewUrl().isBlank()) {
            return DraftRenderResult.failure(name(), "预发预览 URL 为空", 0);
        }
        String script = settings.getPlaywrightScript();
        if (script == null || script.isBlank() || !Files.isRegularFile(Path.of(script))) {
            return DraftRenderResult.failure(name(), "Playwright 渲染脚本不存在: " + safe(script),
                    System.currentTimeMillis() - started);
        }
        String node = settings.getNodeCommand() == null || settings.getNodeCommand().isBlank()
                ? "node" : settings.getNodeCommand().trim();
        Path out = null;
        try {
            out = Files.createTempFile("studio-vision-render-", ".png");
            List<String> cmd = new ArrayList<>();
            cmd.add(node);
            cmd.add(script);
            cmd.add("--url");
            cmd.add(request.previewUrl());
            cmd.add("--width");
            cmd.add(String.valueOf(request.width()));
            cmd.add("--height");
            cmd.add(String.valueOf(request.height()));
            cmd.add("--dpr");
            cmd.add(String.valueOf(request.dpr()));
            cmd.add("--out");
            cmd.add(out.toAbsolutePath().toString());
            if (request.disableAnimations()) {
                cmd.add("--disable-animations");
            }
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            long timeout = Math.max(5_000L, settings.getRenderTimeoutMs());
            boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return DraftRenderResult.failure(name(), "Playwright 渲染超时（" + timeout + "ms）",
                        System.currentTimeMillis() - started);
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            JsonNode json = parseLastJson(output);
            int exit = process.exitValue();
            boolean scriptOk = json != null && json.path("ok").asBoolean(false);
            long duration = System.currentTimeMillis() - started;
            if (exit == 0 && scriptOk && Files.isRegularFile(out) && Files.size(out) > 0) {
                byte[] png = Files.readAllBytes(out);
                DraftRenderResult result = DraftRenderResult.success(true, name(), png,
                        request.width(), request.height(), request.dpr(), duration);
                result = result.withMeta("engine", json.path("engine").asText("chromium-headless+playwright"));
                result = result.withMeta("animationsDisabled", request.disableAnimations());
                result = result.withMeta("script", Path.of(script).getFileName().toString());
                log.info("[StudioAiVision][render] playwright 渲染成功 {}x{} dpr={} 耗时 {}ms bytes={}",
                        request.width(), request.height(), request.dpr(), duration, png.length);
                return result;
            }
            String error = json != null && json.hasNonNull("error")
                    ? json.get("error").asText()
                    : (output.isBlank() ? "渲染进程无输出（exit=" + exit + "）" : truncate(output.trim(), 300));
            log.warn("[StudioAiVision][render] playwright 渲染失败: {}", safe(error));
            return DraftRenderResult.failure(name(), safe(error), duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return DraftRenderResult.failure(name(), "Playwright 渲染被中断",
                    System.currentTimeMillis() - started);
        } catch (Exception e) {
            log.warn("[StudioAiVision][render] playwright 渲染异常: {}", safe(e.getMessage()));
            return DraftRenderResult.failure(name(), safe(e.getMessage()), System.currentTimeMillis() - started);
        } finally {
            if (out != null) {
                try {
                    Files.deleteIfExists(out);
                } catch (IOException ignored) {
                    // 临时文件清理失败不影响结果
                }
            }
        }
    }

    private static JsonNode parseLastJson(String output) {
        if (output == null) {
            return null;
        }
        String[] lines = output.split("\\r?\\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (line.startsWith("{") && line.endsWith("}")) {
                try {
                    JsonNode node = MAPPER.readTree(line);
                    if (node != null && node.isObject()) {
                        return node;
                    }
                } catch (Exception ignored) {
                    // 继续向上查找 JSON 行
                }
            }
        }
        return null;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static String safe(String message) {
        if (message == null) {
            return "unknown";
        }
        String cleaned = message.replaceAll("data:image/[A-Za-z0-9.+-]+;base64,[A-Za-z0-9+/=]+", "[image]")
                .replaceAll("token=[A-Za-z0-9_-]{8,}", "token=[redacted]");
        return cleaned.length() > 200 ? cleaned.substring(0, 200) : cleaned;
    }
}
