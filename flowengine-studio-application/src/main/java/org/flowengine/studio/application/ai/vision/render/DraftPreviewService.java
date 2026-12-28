package org.flowengine.studio.application.ai.vision.render;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.application.ai.vision.VisionSettings;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：未落库草稿预览与渲染服务。
 * <ul>
 *   <li>预览：签发一次性短 TTL token，只读 HTML 经 {@code GET /studio/ai/vision/preview/{token}} 暴露给本机渲染器；</li>
 *   <li>渲染：统一后端 Playwright（固定 1440×900 / DPR1 / 禁动画）；失败且允许降级时走 Java2D 确定性兜底；</li>
 *   <li>不创建草稿、不修改页面与版本，渲染产物只回传给调用方/评测证据。</li>
 * </ul>
 */
@Slf4j
@Service
public class DraftPreviewService {

    private final DraftPreviewTokenStore tokenStore;
    private final DraftPreviewHtmlBuilder htmlBuilder;
    private final PlaywrightDraftRenderer playwrightRenderer;
    private final Java2DPreviewRenderer java2dRenderer;
    private final VisionSettings settings;

    public DraftPreviewService(DraftPreviewTokenStore tokenStore,
                               DraftPreviewHtmlBuilder htmlBuilder,
                               PlaywrightDraftRenderer playwrightRenderer,
                               Java2DPreviewRenderer java2dRenderer,
                               VisionSettings settings) {
        this.tokenStore = tokenStore;
        this.htmlBuilder = htmlBuilder;
        this.playwrightRenderer = playwrightRenderer;
        this.java2dRenderer = java2dRenderer;
        this.settings = settings;
    }

    public record PreviewSession(String token, String previewUrl, int width, int height, double dpr, long expiresAt) {
    }

    public record PageResponse(boolean found, String html, int width, int height) {
    }

    /** 为一次渲染签发一次性预览会话（每次调用生成新 token）。 */
    public PreviewSession publish(String tenantId, List<AiGeneratedNode> nodes, VisionViewport viewport) {
        VisionViewport vp = viewport == null ? VisionViewport.desktop() : viewport;
        String html = htmlBuilder.build(nodes, vp);
        DraftPreviewTokenStore.Session session = tokenStore.issue(
                tenantId, html, vp.width(), vp.height(), settings.getPreviewTokenTtlMs());
        String base = settings.getPreviewBaseUrl();
        if (base == null || base.isBlank()) {
            base = "http://127.0.0.1:8083";
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String url = base + "/studio/ai/vision/preview/" + session.token();
        return new PreviewSession(session.token(), url, vp.width(), vp.height(), vp.dpr(), session.expiresAt());
    }

    /**
     * 20261228-chenweihua STUDIO-AI-21 OI-1：为人工审阅并排对比签发可重复读取的 UI 预览会话
     * （TTL 由 {@code flowengine.studio.ai.vision.ui-preview-token-ttl-ms} 控制，默认 10 分钟）。
     * 与 {@link #publish} 的一次性渲染 token 分离，互不影响。
     */
    public PreviewSession publishForUi(String tenantId, List<AiGeneratedNode> nodes, VisionViewport viewport) {
        VisionViewport vp = viewport == null ? VisionViewport.desktop() : viewport;
        String html = htmlBuilder.build(nodes, vp);
        DraftPreviewTokenStore.Session session = tokenStore.issueReusable(
                tenantId, html, vp.width(), vp.height(), settings.getUiPreviewTokenTtlMs());
        String base = settings.getPreviewBaseUrl();
        if (base == null || base.isBlank()) {
            base = "http://127.0.0.1:8083";
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String url = base + "/studio/ai/vision/preview/" + session.token();
        return new PreviewSession(session.token(), url, vp.width(), vp.height(), vp.dpr(), session.expiresAt());
    }

    /** 消费一次性 token 返回预览页；已用/过期返回 found=false。 */
    public PageResponse serve(String token) {
        DraftPreviewTokenStore.Session session = tokenStore.consume(token);
        if (session == null) {
            return new PageResponse(false, null, 0, 0);
        }
        return new PageResponse(true, session.html(), session.width(), session.height());
    }

    /** 读取可重复预览 token（不消费）；不存在/过期返回 found=false。 */
    public PageResponse serveReusable(String token) {
        DraftPreviewTokenStore.Session session = tokenStore.peekReusable(token);
        if (session == null) {
            return new PageResponse(false, null, 0, 0);
        }
        return new PageResponse(true, session.html(), session.width(), session.height());
    }

    /** 主动作废预览 token（渲染结束/失败回收）。 */
    public void revoke(String token) {
        tokenStore.revoke(token);
    }

    /** 渲染一次草稿预览（Playwright 优先，失败按配置降级 Java2D）。 */
    public DraftRenderResult render(String tenantId, String runId, String label,
                                    List<AiGeneratedNode> nodes, VisionViewport viewport) {
        VisionViewport vp = viewport == null ? VisionViewport.desktop() : viewport;
        long started = System.currentTimeMillis();
        PreviewSession session = publish(tenantId, nodes, vp);
        DraftRenderRequest request = new DraftRenderRequest(runId, vp.label(), session.previewUrl(),
                vp.width(), vp.height(), vp.dpr(), vp.disableAnimations());
        DraftRenderResult result = playwrightRenderer.render(request);
        if (result.ok()) {
            tokenStore.revoke(session.token());
            return result.withMeta("viewportLabel", vp.label())
                    .withMeta("animationsDisabled", vp.disableAnimations())
                    .withMeta("durationMsTotal", System.currentTimeMillis() - started);
        }
        tokenStore.revoke(session.token());
        if (!settings.isRenderJavaFallback()) {
            return result.withMeta("viewportLabel", vp.label());
        }
        DraftRenderResult fallback = java2dRenderer.render(nodes, vp);
        if (fallback.ok()) {
            log.warn("[StudioAiVision][render] Playwright 渲染失败，已降级 Java2D 确定性渲染: {}",
                    result.error() == null ? "unknown" : result.error());
            return fallback.withMeta("playwrightError", result.error() == null ? "unknown" : result.error())
                    .withMeta("viewportLabel", vp.label())
                    .withMeta("durationMsTotal", System.currentTimeMillis() - started);
        }
        return DraftRenderResult.failure("render-failed",
                "playwright: " + result.error() + "; java2d: " + fallback.error(),
                System.currentTimeMillis() - started);
    }

    public DraftPreviewTokenStore tokenStore() {
        return tokenStore;
    }
}
