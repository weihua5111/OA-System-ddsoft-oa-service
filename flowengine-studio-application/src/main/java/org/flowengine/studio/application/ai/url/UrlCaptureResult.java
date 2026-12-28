package org.flowengine.studio.application.ai.url;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-22：受控 URL 抓取结果（worker 子进程输出，已去除 cookie/敏感头）。
 * <p>
 * screenshots 键为视口宽度字符串（"1440"/"768"/"390"），值为 PNG 字节；
 * dom 为页面内抽取的 DOM/计算样式/元素列表；markers 为 iframe/shadow DOM/隐藏文本/重复文本/canvas/svg/pseudo 标记。
 */
public record UrlCaptureResult(
        String requestedUrl,
        String finalUrl,
        int httpStatus,
        String contentType,
        String title,
        JsonNode robots,
        List<String> redirectChain,
        int redirectCount,
        boolean loadTimedOut,
        Map<String, byte[]> screenshots,
        Map<String, Object> screenshotMeta,
        JsonNode dom,
        List<JsonNode> resources,
        JsonNode accessibility,
        List<JsonNode> layoutTree,
        JsonNode markers,
        List<JsonNode> unmapped,
        Map<String, Object> metrics,
        List<String> warnings,
        String engine,
        long durationMs
) {

    public byte[] screenshot(String widthLabel) {
        return screenshots == null ? null : screenshots.get(widthLabel);
    }

    public byte[] primaryScreenshot() {
        return screenshot(String.valueOf(UrlConstants.VIEWPORT_WIDTH));
    }

    /** 审计/摘要视图（不含截图字节、不含 DOM 原文与响应头）。 */
    public Map<String, Object> toSummary() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("requestedUrl", requestedUrl);
        out.put("finalUrl", finalUrl);
        out.put("httpStatus", httpStatus);
        out.put("contentType", contentType);
        out.put("title", title == null ? null : (title.length() > 160 ? title.substring(0, 160) : title));
        out.put("engine", engine);
        out.put("durationMs", durationMs);
        out.put("loadTimedOut", loadTimedOut);
        out.put("redirectCount", redirectCount);
        out.put("redirectChain", redirectChain == null ? List.of() : redirectChain);
        out.put("robots", robots);
        out.put("screenshotMeta", screenshotMeta);
        Map<String, Object> markerSummary = new LinkedHashMap<>();
        if (markers != null && markers.isObject()) {
            List<String> keys = new ArrayList<>();
            markers.fieldNames().forEachRemaining(keys::add);
            for (String key : keys) {
                JsonNode value = markers.get(key);
                if (value == null || value.isNull()) {
                    continue;
                }
                if (value.isArray()) {
                    markerSummary.put(key + "Count", value.size());
                } else if (value.isObject()) {
                    markerSummary.put(key, value);
                } else {
                    markerSummary.put(key, value.asText());
                }
            }
        }
        out.put("markers", markerSummary);
        out.put("unmappedCount", unmapped == null ? 0 : unmapped.size());
        out.put("metrics", metrics);
        out.put("warnings", warnings == null ? List.of() : warnings);
        return out;
    }
}
