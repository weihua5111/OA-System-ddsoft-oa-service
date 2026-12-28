package org.flowengine.studio.application.ai.catalog;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Studio Catalog 快照中的 counts 区块（只读视图）。
 * 开发日期：2026-12-27
 */
public record CatalogCounts(
        int total,
        int generatable,
        int nonGeneratable,
        Map<String, Integer> byGrade,
        Map<String, Integer> byGroup
) {
    public CatalogCounts {
        byGrade = byGrade == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(byGrade));
        byGroup = byGroup == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(byGroup));
    }
}
