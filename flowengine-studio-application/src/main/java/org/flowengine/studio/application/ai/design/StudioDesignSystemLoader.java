package org.flowengine.studio.application.ai.design;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Studio Design System 快照加载器（唯一真源：spec/studio/design-system/v1/design-system.json）。
 * <p>路径解析优先级（与 {@code StudioCatalogLoader} 一致）：
 * <ol>
 *   <li>JVM 系统属性 {@code studio.ai.design-system-path}（可用 -D 指定）；</li>
 *   <li>环境变量 {@code STUDIO_DESIGN_SYSTEM_PATH}；</li>
 *   <li>从 {@code user.dir}（或显式起始目录）逐级向上查找
 *       {@code spec/studio/design-system/v1/design-system.json}。</li>
 * </ol>
 * 显式指定的路径不存在时直接报错，不静默回退；快照损坏/缺字段/重复 token/计数不一致一律 fail-fast。
 * 进程内按快照绝对路径线程安全缓存（加载失败不缓存）。
 * 开发日期：2026-12-27
 */
public final class StudioDesignSystemLoader {

    public static final String SNAPSHOT_RELATIVE_PATH = "spec/studio/design-system/v1/design-system.json";
    public static final String PATH_PROPERTY = "studio.ai.design-system-path";
    public static final String PATH_ENV = "STUDIO_DESIGN_SYSTEM_PATH";
    public static final String SUPPORTED_SCHEMA_VERSION = StudioDesignSystem.SUPPORTED_SCHEMA_VERSION;

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ConcurrentHashMap<Path, StudioDesignSystem> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> TOKEN_TYPES = new LinkedHashSet<>(
            List.of("color", "number", "string", "boolean", "radius", "spacing"));
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private StudioDesignSystemLoader() {
    }

    /** 解析默认路径（系统属性 → 环境变量 → 从 user.dir 逐级向上）。 */
    public static Path resolveDefaultPath() {
        String userDir = System.getProperty("user.dir");
        Path startDir = userDir == null || userDir.isBlank()
                ? Paths.get("").toAbsolutePath()
                : Paths.get(userDir);
        return resolve(System.getProperty(PATH_PROPERTY), System.getenv(PATH_ENV), startDir);
    }

    /**
     * 进程内共享缓存（按快照绝对路径缓存，线程安全）。解析/加载失败直接抛错，不缓存空目录。
     */
    public static StudioDesignSystem shared() {
        Path path = resolveDefaultPath();
        return CACHE.computeIfAbsent(path, StudioDesignSystemLoader::load);
    }

    /** 按当前配置/环境变量/向上查找重新加载（不走共享缓存，便于测试覆盖路径优先级）。 */
    public static StudioDesignSystem load() {
        return load(resolveDefaultPath());
    }

    /**
     * 路径解析（可显式传入配置值用于单测）：
     * 显式系统属性 > 显式环境变量 > 从 startDir 逐级向上查找。
     */
    public static Path resolve(String configuredProperty, String configuredEnv, Path startDir) {
        if (configuredProperty != null && !configuredProperty.isBlank()) {
            return requireExplicitPath(configuredProperty.trim(), "系统属性 " + PATH_PROPERTY, startDir);
        }
        if (configuredEnv != null && !configuredEnv.isBlank()) {
            return requireExplicitPath(configuredEnv.trim(), "环境变量 " + PATH_ENV, startDir);
        }
        Path base = normalizeStart(startDir);
        List<Path> attempted = new ArrayList<>();
        Path cursor = base;
        while (cursor != null) {
            Path candidate = cursor.resolve(SNAPSHOT_RELATIVE_PATH).normalize();
            attempted.add(candidate);
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未找到 Studio Design System 快照 " + SNAPSHOT_RELATIVE_PATH
                + "；已从 " + base + " 逐级向上尝试路径: " + attempted
                + "；可通过 -D" + PATH_PROPERTY + "=<file> 或环境变量 " + PATH_ENV + " 指定快照路径");
    }

    /** 解析并校验快照，返回只读设计系统。 */
    public static StudioDesignSystem load(Path path) {
        if (path == null) {
            throw new IllegalStateException("Studio Design System 快照路径为空");
        }
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absolute)) {
            throw new IllegalStateException("Studio Design System 快照不存在: " + absolute);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readAllBytes(absolute));
        } catch (IOException e) {
            throw new IllegalStateException("Studio Design System 快照 JSON 解析失败: " + absolute + ": " + e.getMessage(), e);
        }
        try {
            return parseSnapshot(root);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Studio Design System 快照内容无效: " + absolute + ": " + e.getMessage(), e);
        }
    }

    private static StudioDesignSystem parseSnapshot(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("快照根节点必须是 JSON 对象");
        }
        String schemaVersion = requireText(root, "schemaVersion", "快照顶层");
        if (!SUPPORTED_SCHEMA_VERSION.equals(schemaVersion)) {
            throw new IllegalArgumentException("不支持的 schemaVersion: " + schemaVersion
                    + "（期望 " + SUPPORTED_SCHEMA_VERSION + "）");
        }
        JsonNode countsNode = requireObject(root, "counts", "快照顶层");
        JsonNode collectionsNode = requireArray(root, "tokenCollections", "快照顶层");
        if (collectionsNode.isEmpty()) {
            throw new IllegalArgumentException("tokenCollections 不能为空");
        }
        JsonNode tokensNode = requireArray(root, "tokens", "快照顶层");
        if (tokensNode.isEmpty()) {
            throw new IllegalArgumentException("tokens 不能为空");
        }
        List<StudioDesignToken> tokens = parseTokens(tokensNode);
        List<StudioDesignTextStyle> textStyles = parseTextStyles(requireArray(root, "textStyles", "快照顶层"));
        Map<String, StudioDesignTheme> themes = parseThemes(requireObject(root, "themes", "快照顶层"));
        StudioDesignTypography typography = parseTypography(requireObject(root, "typography", "快照顶层"));
        List<String[]> uiPresetGroups = parseUiPresetGroups(requireArray(root, "uiPresetGroups", "快照顶层"));
        List<StudioDesignUiPreset> uiPresets = parseUiPresets(requireArray(root, "uiPresets", "快照顶层"));
        StudioDesignSystemCounts declared = parseCounts(countsNode);
        validateCounts(declared, collectionsNode.size(), tokens, textStyles, themes, uiPresetGroups, uiPresets);
        return new StudioDesignSystem(
                schemaVersion,
                declared,
                tokens,
                textStyles,
                themes,
                typography,
                uiPresets
        );
    }

    private static List<StudioDesignToken> parseTokens(JsonNode tokensNode) {
        List<StudioDesignToken> tokens = new ArrayList<>(tokensNode.size());
        Map<String, Boolean> seenIds = new LinkedHashMap<>();
        Map<String, Boolean> seenNames = new LinkedHashMap<>();
        for (int i = 0; i < tokensNode.size(); i++) {
            String context = "tokens[" + i + "]";
            JsonNode item = tokensNode.get(i);
            if (item == null || !item.isObject()) {
                throw new IllegalArgumentException(context + " 必须是对象");
            }
            String id = requireText(item, "id", context);
            String name = requireText(item, "name", "token " + id);
            if (seenIds.putIfAbsent(id, Boolean.TRUE) != null) {
                throw new IllegalArgumentException("存在重复 token id: " + id);
            }
            if (seenNames.putIfAbsent(name, Boolean.TRUE) != null) {
                throw new IllegalArgumentException("存在重复 token 名称: " + name);
            }
            String type = requireText(item, "type", "token " + id);
            if (!TOKEN_TYPES.contains(type)) {
                throw new IllegalArgumentException("token " + id + " 的 type 非法: " + type);
            }
            String collectionId = requireText(item, "collectionId", "token " + id);
            List<String> modes = parseStringArray(requireArray(item, "modes", "token " + id), "token " + id + " 的 modes");
            JsonNode valuesNode = requireObject(item, "values", "token " + id);
            validateTokenValue(valuesNode.get("light"), "token " + id + " 的 values.light");
            validateTokenValue(valuesNode.get("dark"), "token " + id + " 的 values.dark");
            JsonNode resolvedNode = requireObject(item, "resolved", "token " + id);
            Map<String, Object> resolved = new LinkedHashMap<>();
            resolved.put("light", readPrimitive(resolvedNode.get("light"), "token " + id + " 的 resolved.light"));
            resolved.put("dark", readPrimitive(resolvedNode.get("dark"), "token " + id + " 的 resolved.dark"));
            tokens.add(new StudioDesignToken(id, name, type, collectionId, modes,
                    optionalText(item, "description"), resolved));
        }
        return tokens;
    }

    private static void validateTokenValue(JsonNode valueNode, String context) {
        if (valueNode == null || !valueNode.isObject()) {
            throw new IllegalArgumentException(context + " 必须为对象（缺字段或类型错误）");
        }
        String kind = requireText(valueNode, "kind", context);
        if ("literal".equals(kind)) {
            JsonNode value = valueNode.get("value");
            if (value == null || !(value.isTextual() || value.isNumber() || value.isBoolean())) {
                throw new IllegalArgumentException(context + " 的 literal.value 必须为字符串/数字/布尔");
            }
        } else if ("alias".equals(kind)) {
            requireText(valueNode, "tokenId", context);
        } else {
            throw new IllegalArgumentException(context + " 的 kind 非法: " + kind);
        }
    }

    private static List<StudioDesignTextStyle> parseTextStyles(JsonNode stylesNode) {
        List<StudioDesignTextStyle> styles = new ArrayList<>(stylesNode.size());
        Set<String> seenIds = new LinkedHashSet<>();
        for (int i = 0; i < stylesNode.size(); i++) {
            String context = "textStyles[" + i + "]";
            JsonNode item = stylesNode.get(i);
            if (item == null || !item.isObject()) {
                throw new IllegalArgumentException(context + " 必须是对象");
            }
            String id = requireText(item, "id", context);
            if (!seenIds.add(id)) {
                throw new IllegalArgumentException("存在重复 textStyle id: " + id);
            }
            String name = requireText(item, "name", "textStyle " + id);
            JsonNode styleNode = requireObject(item, "style", "textStyle " + id);
            Map<String, Object> style = MAPPER.convertValue(styleNode, MAP_TYPE);
            styles.add(new StudioDesignTextStyle(id, name, optionalText(item, "description"), style));
        }
        return styles;
    }

    private static Map<String, StudioDesignTheme> parseThemes(JsonNode themesNode) {
        JsonNode light = themesNode.get("light");
        JsonNode dark = themesNode.get("dark");
        if (light == null || !light.isObject()) {
            throw new IllegalArgumentException("快照缺字段 themes.light（必须为对象）");
        }
        if (dark == null || !dark.isObject()) {
            throw new IllegalArgumentException("快照缺字段 themes.dark（必须为对象）");
        }
        Set<String> keys = new TreeSet<>();
        themesNode.properties().forEach(entry -> keys.add(entry.getKey()));
        Map<String, StudioDesignTheme> themes = new LinkedHashMap<>();
        for (String key : keys) {
            themes.put(key, parseTheme(key, themesNode.get(key)));
        }
        return themes;
    }

    private static StudioDesignTheme parseTheme(String key, JsonNode node) {
        String context = "themes." + key;
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(context + " 必须是对象");
        }
        String mode = requireText(node, "mode", context);
        String colorScheme = optionalText(node, "colorScheme");
        if (colorScheme == null || colorScheme.isBlank()) {
            colorScheme = mode;
        }
        List<String> tokenCollectionIds = optionalStringArray(node, "tokenCollectionIds", context);
        List<String> textStyleIds = optionalStringArray(node, "textStyleIds", context);
        Map<String, String> aliases = new LinkedHashMap<>();
        JsonNode aliasesNode = node.get("aliases");
        if (aliasesNode != null) {
            if (!aliasesNode.isObject()) {
                throw new IllegalArgumentException(context + " 的 aliases 必须为对象");
            }
            aliasesNode.properties().forEach(entry -> {
                if (entry.getValue() == null || !entry.getValue().isTextual()
                        || entry.getValue().asText().isBlank()) {
                    throw new IllegalArgumentException(context + " 的 aliases." + entry.getKey() + " 必须为非空字符串");
                }
                aliases.put(entry.getKey(), entry.getValue().asText());
            });
        }
        JsonNode tokensNode = requireObject(node, "tokens", context);
        Map<String, Object> tokens = new LinkedHashMap<>();
        tokensNode.properties().forEach(entry ->
                tokens.put(entry.getKey(), readPrimitive(entry.getValue(), context + ".tokens." + entry.getKey())));
        return new StudioDesignTheme(mode, colorScheme, tokenCollectionIds, textStyleIds, aliases, tokens);
    }

    private static StudioDesignTypography parseTypography(JsonNode node) {
        String fontFamily = requireText(node, "defaultFontFamily", "typography");
        int fontSize = requirePositiveInt(node, "defaultFontSize", "typography");
        int fontWeight = requirePositiveInt(node, "defaultFontWeight", "typography");
        return new StudioDesignTypography(fontFamily, fontSize, fontWeight);
    }

    private static List<String[]> parseUiPresetGroups(JsonNode groupsNode) {
        List<String[]> groups = new ArrayList<>(groupsNode.size());
        for (int i = 0; i < groupsNode.size(); i++) {
            String context = "uiPresetGroups[" + i + "]";
            JsonNode item = groupsNode.get(i);
            if (item == null || !item.isObject()) {
                throw new IllegalArgumentException(context + " 必须是对象");
            }
            String group = requireText(item, "group", context);
            String label = requireText(item, "label", "uiPresetGroup " + group);
            parseStringArray(requireArray(item, "presetIds", "uiPresetGroup " + group),
                    "uiPresetGroup " + group + " 的 presetIds");
            groups.add(new String[]{group, label});
        }
        return groups;
    }

    private static List<StudioDesignUiPreset> parseUiPresets(JsonNode presetsNode) {
        List<StudioDesignUiPreset> presets = new ArrayList<>(presetsNode.size());
        Set<String> seenIds = new LinkedHashSet<>();
        for (int i = 0; i < presetsNode.size(); i++) {
            String context = "uiPresets[" + i + "]";
            JsonNode item = presetsNode.get(i);
            if (item == null || !item.isObject()) {
                throw new IllegalArgumentException(context + " 必须是对象");
            }
            String id = requireText(item, "id", context);
            if (!seenIds.add(id)) {
                throw new IllegalArgumentException("存在重复 uiPreset id: " + id);
            }
            String group = requireText(item, "group", "uiPreset " + id);
            String groupLabel = requireText(item, "groupLabel", "uiPreset " + id);
            String label = requireText(item, "label", "uiPreset " + id);
            String desc = requireText(item, "desc", "uiPreset " + id);
            presets.add(new StudioDesignUiPreset(id, group, groupLabel, label, desc));
        }
        return presets;
    }

    private static StudioDesignSystemCounts parseCounts(JsonNode countsNode) {
        int tokenCollections = requireInt(countsNode, "tokenCollections", "counts");
        int tokens = requireInt(countsNode, "tokens", "counts");
        int textStyles = requireInt(countsNode, "textStyles", "counts");
        int themes = requireInt(countsNode, "themes", "counts");
        int uiPresetGroups = requireInt(countsNode, "uiPresetGroups", "counts");
        int uiPresets = requireInt(countsNode, "uiPresets", "counts");
        Map<String, Integer> byType = requireIntMap(countsNode.get("tokensByType"), "counts.tokensByType");
        return new StudioDesignSystemCounts(tokenCollections, tokens, textStyles, themes,
                uiPresetGroups, uiPresets, byType);
    }

    private static void validateCounts(
            StudioDesignSystemCounts declared,
            int actualCollections,
            List<StudioDesignToken> tokens,
            List<StudioDesignTextStyle> textStyles,
            Map<String, StudioDesignTheme> themes,
            List<String[]> uiPresetGroups,
            List<StudioDesignUiPreset> uiPresets
    ) {
        Map<String, Integer> actualByType = new LinkedHashMap<>();
        for (StudioDesignToken token : tokens) {
            actualByType.merge(token.type(), 1, Integer::sum);
        }
        if (declared.tokenCollections() != actualCollections
                || declared.tokens() != tokens.size()
                || declared.textStyles() != textStyles.size()
                || declared.themes() != themes.size()
                || declared.uiPresetGroups() != uiPresetGroups.size()
                || declared.uiPresets() != uiPresets.size()) {
            throw new IllegalArgumentException("counts 与快照内容统计不一致: declared tokenCollections="
                    + declared.tokenCollections() + ", tokens=" + declared.tokens()
                    + ", textStyles=" + declared.textStyles() + ", themes=" + declared.themes()
                    + ", uiPresetGroups=" + declared.uiPresetGroups() + ", uiPresets=" + declared.uiPresets()
                    + "；实际 tokenCollections=" + actualCollections + ", tokens=" + tokens.size()
                    + ", textStyles=" + textStyles.size() + ", themes=" + themes.size()
                    + ", uiPresetGroups=" + uiPresetGroups.size() + ", uiPresets=" + uiPresets.size());
        }
        if (!actualByType.equals(declared.tokensByType())) {
            throw new IllegalArgumentException("counts.tokensByType 与 tokens 统计不一致: declared="
                    + declared.tokensByType() + "；实际=" + actualByType);
        }
    }

    private static List<String> parseStringArray(JsonNode arrayNode, String context) {
        List<String> out = new ArrayList<>(arrayNode.size());
        for (JsonNode item : arrayNode) {
            if (!item.isTextual() || item.asText().isBlank()) {
                throw new IllegalArgumentException(context + " 必须为非空字符串数组");
            }
            out.add(item.asText());
        }
        return out;
    }

    private static List<String> optionalStringArray(JsonNode parent, String field, String context) {
        JsonNode node = parent.get(field);
        if (node == null || node.isNull()) {
            return Collections.emptyList();
        }
        if (!node.isArray()) {
            throw new IllegalArgumentException(context + " 的 " + field + " 必须为字符串数组");
        }
        return parseStringArray(node, context + " 的 " + field);
    }

    private static Object readPrimitive(JsonNode node, String context) {
        if (node == null) {
            throw new IllegalArgumentException(context + " 缺失");
        }
        if (node.isNull()) {
            return null;
        }
        if (node.isTextual()) {
            return node.asText();
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        throw new IllegalArgumentException(context + " 必须为字符串/数字/布尔/null");
    }

    private static Path requireExplicitPath(String value, String source, Path startDir) {
        Path raw;
        try {
            raw = Paths.get(value);
        } catch (Exception e) {
            throw new IllegalStateException("Studio Design System 路径非法（来源 " + source + "）: " + value, e);
        }
        Path base = normalizeStart(startDir);
        Path resolved = (raw.isAbsolute() ? raw : base.resolve(raw)).normalize().toAbsolutePath();
        if (Files.isDirectory(resolved)) {
            resolved = resolved.resolve(SNAPSHOT_RELATIVE_PATH).normalize().toAbsolutePath();
        }
        if (!Files.isRegularFile(resolved)) {
            throw new IllegalStateException("Studio Design System 快照不存在（来源 " + source + "）: " + resolved);
        }
        return resolved;
    }

    private static Path normalizeStart(Path startDir) {
        Path base = startDir == null ? Paths.get("").toAbsolutePath() : startDir;
        return base.toAbsolutePath().normalize();
    }

    private static JsonNode requireObject(JsonNode parent, String field, String context) {
        JsonNode node = parent == null ? null : parent.get(field);
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(context + " 缺字段 " + field + "（必须为对象）");
        }
        return node;
    }

    private static JsonNode requireArray(JsonNode parent, String field, String context) {
        JsonNode node = parent == null ? null : parent.get(field);
        if (node == null || !node.isArray()) {
            throw new IllegalArgumentException(context + " 缺字段 " + field + "（必须为数组）");
        }
        return node;
    }

    private static String requireText(JsonNode parent, String field, String context) {
        JsonNode node = parent == null ? null : parent.get(field);
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            throw new IllegalArgumentException(context + " 缺字段 " + field + "（必须为非空字符串）");
        }
        return node.asText().trim();
    }

    private static String optionalText(JsonNode parent, String field) {
        JsonNode node = parent == null ? null : parent.get(field);
        return node != null && node.isTextual() ? node.asText() : null;
    }

    private static int requireInt(JsonNode parent, String field, String context) {
        JsonNode node = parent == null ? null : parent.get(field);
        if (node == null || !node.isIntegralNumber()) {
            throw new IllegalArgumentException(context + " 缺字段 " + field + "（必须为整数）");
        }
        return node.intValue();
    }

    private static int requirePositiveInt(JsonNode parent, String field, String context) {
        int value = requireInt(parent, field, context);
        if (value <= 0) {
            throw new IllegalArgumentException(context + " 的 " + field + " 必须为正整数: " + value);
        }
        return value;
    }

    private static Map<String, Integer> requireIntMap(JsonNode node, String context) {
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(context + " 必须为对象");
        }
        Map<String, Integer> map = new LinkedHashMap<>();
        node.properties().forEach(entry -> {
            if (entry.getValue() == null || !entry.getValue().isIntegralNumber()) {
                throw new IllegalArgumentException(context + "." + entry.getKey() + " 必须为整数");
            }
            map.put(entry.getKey(), entry.getValue().intValue());
        });
        return map;
    }
}
