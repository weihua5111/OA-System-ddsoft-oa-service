package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * SSE v2 线格式序列化：{@code event: <name>\ndata: <json>\n\n}（data 单行 JSON，不含换行）。
 * 与既有 v1 的 {@code StudioAiStreamEvent} 序列化互不影响（v1 端点保持原样）。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
public final class GenerationSseSerializer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GenerationSseSerializer() {
    }

    /** 事件 data 行 JSON（单行）。 */
    public static String dataJson(GenerationEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("事件不能为空");
        }
        try {
            return MAPPER.writeValueAsString(event.data());
        } catch (Exception e) {
            throw new IllegalStateException("SSE 事件载荷序列化失败: " + event.name(), e);
        }
    }

    /** 完整 SSE 帧文本（用于契约测试与 webflux/原生流复用）。 */
    public static String serialize(GenerationEvent event) {
        return "event: " + event.name() + "\ndata: " + dataJson(event) + "\n\n";
    }
}
