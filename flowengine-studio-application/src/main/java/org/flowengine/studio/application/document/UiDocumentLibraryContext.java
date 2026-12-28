package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

/**
 * STUDIO-AI-03-WP2：校验器可用的既有项目库上下文（只做引用检查，不改库）。
 * 与前端 WP1 UiDocumentLibraryContext 对齐：tokenCollections / textStyles 原样 JSON 节点。
 * 20261227-chenweihua
 */
public final class UiDocumentLibraryContext {

    private final JsonNode tokenCollections;
    private final JsonNode textStyles;

    public UiDocumentLibraryContext(JsonNode tokenCollections, JsonNode textStyles) {
        ArrayNode emptyA = UiDocumentJson.MAPPER.createArrayNode();
        this.tokenCollections = tokenCollections != null && tokenCollections.isArray() ? tokenCollections : emptyA;
        this.textStyles = textStyles != null && textStyles.isArray() ? textStyles : emptyA;
    }

    public static UiDocumentLibraryContext empty() {
        return new UiDocumentLibraryContext(null, null);
    }

    public JsonNode tokenCollections() {
        return tokenCollections;
    }

    public JsonNode textStyles() {
        return textStyles;
    }
}
