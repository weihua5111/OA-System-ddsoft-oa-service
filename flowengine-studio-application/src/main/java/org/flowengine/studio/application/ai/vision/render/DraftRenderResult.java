package org.flowengine.studio.application.ai.vision.render;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 草稿预览渲染结果：真实 Playwright 截图或确定性 Java2D 降级渲染。
 */
public record DraftRenderResult(
        boolean ok,
        boolean playwrightUsed,
        String method,
        byte[] png,
        int width,
        int height,
        double dpr,
        String error,
        long durationMs,
        Map<String, Object> metadata
) {
    public static DraftRenderResult success(boolean playwrightUsed, String method, byte[] png,
                                            int width, int height, double dpr, long durationMs) {
        return new DraftRenderResult(true, playwrightUsed, method, png, width, height, dpr, null,
                durationMs, new LinkedHashMap<>());
    }

    public static DraftRenderResult failure(String method, String error, long durationMs) {
        return new DraftRenderResult(false, false, method, null, 0, 0, 1d, error, durationMs,
                new LinkedHashMap<>());
    }

    public DraftRenderResult withMeta(String key, Object value) {
        Map<String, Object> meta = new LinkedHashMap<>(metadata);
        meta.put(key, value);
        return new DraftRenderResult(ok, playwrightUsed, method, png, width, height, dpr, error,
                durationMs, meta);
    }
}
