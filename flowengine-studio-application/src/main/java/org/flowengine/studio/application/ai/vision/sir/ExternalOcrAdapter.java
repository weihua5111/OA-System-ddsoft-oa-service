package org.flowengine.studio.application.ai.vision.sir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 20261227-chenweihua STUDIO-AI-21：外部 OCR 命令行适配器（PaddleOCR / EasyOCR 可插拔）。
 * <p>
 * 配置 flowengine.studio.ai.vision.ocr-command（例：{@code python ocr_cli.py {image}}），
 * 命令 stdout 返回 JSON 数组 {@code [{"text":"...","bbox":[x,y,w,h],"confidence":0.9}]}。
 * 本机未安装/未配置/失败时**如实降级**（degraded=true），由 VLM 文本抽取补漏并在证据中登记。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalOcrAdapter implements VisionOcrPort {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final VisionSettings settings;

    @Override
    public OcrResult recognize(byte[] imageBytes, int width, int height) {
        String command = settings.getOcrCommand();
        if (command == null || command.isBlank()) {
            return OcrResult.degraded("未配置 paddleocr/easyocr 命令行，已降级为 VLM 文本抽取（VLM 校验/补漏）");
        }
        Path temp = null;
        try {
            temp = Files.createTempFile("studio-vision-ocr-", ".png");
            Files.write(temp, imageBytes);
            List<String> cmd = new ArrayList<>();
            for (String part : command.trim().split("\\s+")) {
                if (part.contains("{image}")) {
                    cmd.add(part.replace("{image}", temp.toAbsolutePath().toString()));
                } else {
                    cmd.add(part);
                }
            }
            String tempFileName = temp.getFileName().toString();
            if (cmd.stream().noneMatch(p -> p.contains(tempFileName))) {
                cmd.add(temp.toAbsolutePath().toString());
            }
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(Math.max(1000L, settings.getOcrTimeoutMs()), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return OcrResult.degraded("OCR 命令超时，已降级为 VLM 文本抽取");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (process.exitValue() != 0) {
                return OcrResult.degraded("OCR 命令退出码 " + process.exitValue() + "，已降级为 VLM 文本抽取");
            }
            return parseOutput(output);
        } catch (Exception e) {
            log.warn("[StudioAiVision][ocr] 外部 OCR 不可用，降级为 VLM 文本抽取: {}", safe(e.getMessage()));
            return OcrResult.degraded("外部 OCR 不可用（" + safe(e.getMessage()) + "），已降级为 VLM 文本抽取");
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (Exception ignored) {
                    // 清理临时文件失败不影响主流程
                }
            }
        }
    }

    private OcrResult parseOutput(String output) {
        try {
            int start = output.indexOf('[');
            int end = output.lastIndexOf(']');
            if (start < 0 || end <= start) {
                return OcrResult.degraded("OCR 输出不是 JSON 数组，已降级为 VLM 文本抽取");
            }
            JsonNode array = MAPPER.readTree(output.substring(start, end + 1));
            List<OcrBlock> blocks = new ArrayList<>();
            if (array.isArray()) {
                for (JsonNode item : array) {
                    String text = item.path("text").asText("").trim();
                    if (text.isEmpty()) {
                        continue;
                    }
                    double[] bbox = new double[4];
                    JsonNode bboxNode = item.path("bbox");
                    if (bboxNode.isArray() && bboxNode.size() >= 4) {
                        for (int i = 0; i < 4; i++) {
                            bbox[i] = bboxNode.get(i).asDouble(0d);
                        }
                    }
                    blocks.add(new OcrBlock(text, bbox, item.path("confidence").asDouble(0.8d)));
                }
            }
            String engine = settings.getOcrCommand().toLowerCase(Locale.ROOT).contains("easyocr") ? "easyocr" : "paddleocr";
            return new OcrResult(blocks, engine, false, null);
        } catch (Exception e) {
            return OcrResult.degraded("OCR 输出解析失败，已降级为 VLM 文本抽取");
        }
    }

    private static String safe(String message) {
        if (message == null || message.isBlank()) {
            return "unknown";
        }
        return message.length() > 120 ? message.substring(0, 120) : message;
    }
}
