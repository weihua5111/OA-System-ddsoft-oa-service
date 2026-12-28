package org.flowengine.studio.application.ai.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 设计系统主题只读视图（light / dark 模式对应的 token 取值与语义别名映射）。
 * 开发日期：2026-12-27
 */
public record StudioDesignTheme(
        String mode,
        String colorScheme,
        List<String> tokenCollectionIds,
        List<String> textStyleIds,
        Map<String, String> aliases,
        Map<String, Object> tokens
) {
    public StudioDesignTheme {
        tokenCollectionIds = tokenCollectionIds == null ? List.of() : List.copyOf(tokenCollectionIds);
        textStyleIds = textStyleIds == null ? List.of() : List.copyOf(textStyleIds);
        aliases = aliases == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(aliases));
        tokens = tokens == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(tokens));
    }
}
