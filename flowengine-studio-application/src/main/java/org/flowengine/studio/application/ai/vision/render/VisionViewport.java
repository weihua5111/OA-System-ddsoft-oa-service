package org.flowengine.studio.application.ai.vision.render;

import java.util.List;

/**
 * 20261227-chenweihua STUDIO-AI-21 WP3：视觉 diff 视口（主视口固定 1440×900 / DPR1 / 禁动画）。
 * 多视口验收：1440（desktop）、768（tablet）、390（mobile），高度统一 900 对齐 AI-24 夹具口径。
 */
public record VisionViewport(String label, int width, int height, double dpr, boolean disableAnimations) {

    public static final int PRIMARY_WIDTH = 1440;
    public static final int PRIMARY_HEIGHT = 900;

    public static VisionViewport desktop() {
        return new VisionViewport("desktop", PRIMARY_WIDTH, PRIMARY_HEIGHT, 1d, true);
    }

    public static VisionViewport tablet() {
        return new VisionViewport("tablet", 768, PRIMARY_HEIGHT, 1d, true);
    }

    public static VisionViewport mobile() {
        return new VisionViewport("mobile", 390, PRIMARY_HEIGHT, 1d, true);
    }

    public static List<VisionViewport> standard() {
        return List.of(desktop(), tablet(), mobile());
    }

    public VisionViewport {
        if (width <= 0 || width > 4096) {
            throw new IllegalArgumentException("视口宽度非法: " + width);
        }
        if (height <= 0 || height > 4096) {
            throw new IllegalArgumentException("视口高度非法: " + height);
        }
        if (!Double.isFinite(dpr) || dpr <= 0 || dpr > 4) {
            throw new IllegalArgumentException("视口 DPR 非法: " + dpr);
        }
        if (label == null || label.isBlank()) {
            label = width + "x" + height;
        }
    }
}
