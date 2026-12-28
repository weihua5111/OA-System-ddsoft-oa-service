package org.flowengine.studio.application.ai.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Studio 设计系统文本样式只读视图（来自既有 libraryJson.textStyles / TextStyleDef）。
 * 快照默认由仓库导出（项目级文本样式默认空）；后端不内嵌第二份文本样式。
 * 开发日期：2026-12-27
 */
public record StudioDesignTextStyle(
        String id,
        String name,
        String description,
        Map<String, Object> style
) {
    public StudioDesignTextStyle {
        style = style == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(style));
    }
}
