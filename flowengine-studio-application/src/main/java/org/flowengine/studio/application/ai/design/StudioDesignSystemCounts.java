package org.flowengine.studio.application.ai.design;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Studio 设计系统快照 counts 区块（只读视图）。
 * 开发日期：2026-12-27
 */
public record StudioDesignSystemCounts(
        int tokenCollections,
        int tokens,
        int textStyles,
        int themes,
        int uiPresetGroups,
        int uiPresets,
        Map<String, Integer> tokensByType
) {
    public StudioDesignSystemCounts {
        tokensByType = tokensByType == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(tokensByType));
    }
}
