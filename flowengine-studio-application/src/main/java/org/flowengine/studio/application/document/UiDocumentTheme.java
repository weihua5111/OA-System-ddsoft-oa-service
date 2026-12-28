package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * STUDIO-AI-03-WP2：theme 域默认值、归一化与既有 tokenCollections / textStyles 引用解析。
 * <p>
 * 不新建平行 token 体系：Token 真源仍是 libraryJson.tokens（TokenCollection[]）与
 * libraryJson.textStyles（TextStyleDef[]）；theme 只保存模式、引用 id 与语义别名映射。
 * 与前端 WP1 theme.ts 同口径。
 * 20261227-chenweihua
 */
public final class UiDocumentTheme {

    public static final String DEFAULT_THEME_MODE = "light";
    private static final Set<String> COLOR_SCHEMES = Set.of("light", "dark", "auto");

    private UiDocumentTheme() {
    }

    /** v1 升级 / 新建文档的默认 theme（浅色模式、无额外引用）。 */
    public static ObjectNode createDefaultTheme() {
        ObjectNode theme = UiDocumentJson.MAPPER.createObjectNode();
        theme.put("mode", DEFAULT_THEME_MODE);
        theme.put("colorScheme", "light");
        theme.set("tokenCollectionIds", UiDocumentJson.MAPPER.createArrayNode());
        theme.set("textStyleIds", UiDocumentJson.MAPPER.createArrayNode());
        theme.set("tokens", UiDocumentJson.MAPPER.createObjectNode());
        return theme;
    }

    /**
     * 归一化 theme：只补缺失的可选字段，不吞掉非法值（非法类型保留给 Schema 校验拒绝）。
     * - raw 为 null（对应 JS undefined）→ 默认 theme；
     * - raw 为 null 节点或非对象（如字符串/数组）→ 原样深拷贝返回，由 Schema 报类型错误；
     * - raw 缺少 colorScheme 时按 mode 推导（dark → dark，其余 light）。
     */
    public static JsonNode normalizeTheme(JsonNode raw) {
        if (raw == null) {
            return createDefaultTheme();
        }
        if (raw.isNull() || !raw.isObject()) {
            return raw.deepCopy();
        }
        ObjectNode next = (ObjectNode) raw.deepCopy();
        if (!next.has("mode")) {
            next.put("mode", DEFAULT_THEME_MODE);
        }
        if (!next.has("colorScheme")) {
            JsonNode mode = next.get("mode");
            next.put("colorScheme", mode != null && mode.isTextual() && "dark".equals(mode.textValue()) ? "dark" : "light");
        }
        if (!next.has("tokenCollectionIds")) {
            next.set("tokenCollectionIds", UiDocumentJson.MAPPER.createArrayNode());
        }
        if (!next.has("textStyleIds")) {
            next.set("textStyleIds", UiDocumentJson.MAPPER.createArrayNode());
        }
        if (!next.has("tokens")) {
            next.set("tokens", UiDocumentJson.MAPPER.createObjectNode());
        }
        return next;
    }

    public static boolean isColorScheme(String value) {
        return value != null && COLOR_SCHEMES.contains(value);
    }

    /** theme 引用的既有 TokenCollection（按 id 匹配；未提供 library 或无匹配返回空数组）。 */
    public static ArrayNode resolveThemeTokenCollections(JsonNode theme, UiDocumentLibraryContext library) {
        Set<String> wanted = collectIds(theme, "tokenCollectionIds");
        ArrayNode out = UiDocumentJson.MAPPER.createArrayNode();
        if (wanted.isEmpty() || library == null || library.tokenCollections() == null
                || !library.tokenCollections().isArray()) {
            return out;
        }
        for (JsonNode collection : library.tokenCollections()) {
            if (collection != null && collection.isObject()) {
                JsonNode id = collection.get("id");
                if (id != null && id.isTextual() && wanted.contains(id.textValue())) {
                    out.add(collection);
                }
            }
        }
        return out;
    }

    /** theme 引用的既有 TextStyleDef（按 id 匹配；未提供 library 或无匹配返回空数组）。 */
    public static ArrayNode resolveThemeTextStyles(JsonNode theme, UiDocumentLibraryContext library) {
        Set<String> wanted = collectIds(theme, "textStyleIds");
        ArrayNode out = UiDocumentJson.MAPPER.createArrayNode();
        if (wanted.isEmpty() || library == null || library.textStyles() == null
                || !library.textStyles().isArray()) {
            return out;
        }
        for (JsonNode style : library.textStyles()) {
            if (style != null && style.isObject()) {
                JsonNode id = style.get("id");
                if (id != null && id.isTextual() && wanted.contains(id.textValue())) {
                    out.add(style);
                }
            }
        }
        return out;
    }

    /** 取 theme.tokens 的语义别名对应的既有 token 名称/id（不存在返回 null）。 */
    public static String resolveThemeTokenAlias(JsonNode theme, String alias) {
        if (theme == null || !theme.isObject() || alias == null) {
            return null;
        }
        JsonNode tokens = theme.get("tokens");
        if (tokens == null || !tokens.isObject()) {
            return null;
        }
        JsonNode value = tokens.get(alias);
        return value != null && value.isTextual() ? value.textValue() : null;
    }

    private static Set<String> collectIds(JsonNode theme, String field) {
        Set<String> ids = new LinkedHashSet<>();
        if (theme == null || !theme.isObject()) {
            return ids;
        }
        JsonNode list = theme.get(field);
        if (list != null && list.isArray()) {
            for (JsonNode item : list) {
                if (item != null && item.isTextual()) {
                    ids.add(item.textValue());
                }
            }
        }
        return ids;
    }
}
