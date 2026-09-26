package org.flowengine.studio.domain.ai;

/**
 * Provider 输出流监听端口。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@FunctionalInterface
public interface AiTextStreamListener {
    void onChunk(AiTextChunk chunk);
}
