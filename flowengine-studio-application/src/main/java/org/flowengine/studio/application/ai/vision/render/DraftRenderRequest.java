package org.flowengine.studio.application.ai.vision.render;

/**
 * 草稿预览渲染请求：一次性 token 预览 URL + 固定视口参数（DPR/禁动画）。
 */
public record DraftRenderRequest(
        String runId,
        String label,
        String previewUrl,
        int width,
        int height,
        double dpr,
        boolean disableAnimations
) {
}
