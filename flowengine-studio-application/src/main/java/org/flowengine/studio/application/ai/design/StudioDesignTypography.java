package org.flowengine.studio.application.ai.design;

/**
 * Studio 设计系统字体默认值（来自既有 DEFAULT_TEXT_FONT 与 TextStyleLibraryPanel 预览默认）。
 * 开发日期：2026-12-27
 */
public record StudioDesignTypography(
        String defaultFontFamily,
        int defaultFontSize,
        int defaultFontWeight
) {
}
