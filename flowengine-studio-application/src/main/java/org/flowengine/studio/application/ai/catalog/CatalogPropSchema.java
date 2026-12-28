package org.flowengine.studio.application.ai.catalog;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Studio Catalog 中单个 props 字段的只读描述（直接来自 spec/studio/catalog/v1/catalog.json）。
 * 开发日期：2026-12-27
 */
public record CatalogPropSchema(
        String name,
        String type,
        boolean required,
        JsonNode defaultValue,
        JsonNode options,
        String description
) {
}
