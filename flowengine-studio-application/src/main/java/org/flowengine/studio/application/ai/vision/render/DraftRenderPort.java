package org.flowengine.studio.application.ai.vision.render;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：草稿预览渲染端口（统一走后端 Playwright，禁止 html2canvas 作为门禁指标）。
 */
public interface DraftRenderPort {

    /** 渲染渠道名（playwright / java2d-fallback）。 */
    String name();

    DraftRenderResult render(DraftRenderRequest request);
}
