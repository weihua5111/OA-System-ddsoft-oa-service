package org.flowengine.studio.application.ai.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 设计系统 token 只读视图（来自 spec/studio/design-system/v1/design-system.json）。
 * 保留既有 tokenCollections 的 id/name/type/collectionId/modes/description 与 light/dark 解析值。
 * 开发日期：2026-12-27
 */
public record StudioDesignToken(
        String id,
        String name,
        String type,
        String collectionId,
        List<String> modes,
        String description,
        Map<String, Object> resolved
) {
    public StudioDesignToken {
        modes = modes == null ? List.of() : List.copyOf(modes);
        resolved = resolved == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(resolved));
    }

    /** 指定模式（light/dark）下的解析值；缺失返回 null。 */
    public Object value(String mode) {
        return resolved.get(mode);
    }
}
