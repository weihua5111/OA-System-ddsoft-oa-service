package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * STUDIO-AI-03-WP2：UI Document v2 语义与引用一致性规则（JSON Schema 表达不了的约束）。
 * <p>
 * 与前端 WP1 rules.ts 同错误码/级别/路径口径：
 * - 硬错误：DUPLICATE_NODE_ID / SELF_PARENT_ID / DANGLING_PARENT_ID / PARENT_CYCLE；
 * - 硬错误：DUPLICATE_DATASOURCE_ID / DUPLICATE_VARIABLE_ID / DUPLICATE_VARIABLE_NAME /
 *   DUPLICATE_EVENT_ID / VARIABLE_DEFAULT_TYPE_MISMATCH；
 * - 软规则：DANGLING_NODE_REFERENCE / UNKNOWN_VARIABLE_REF 默认 warning，strictReferences 升 error；
 * - Catalog：CATALOG_TYPE_NOT_LISTED（tolerant warning / strict error）、
 *   CATALOG_PROP_UNKNOWN / CATALOG_PROP_TYPE_MISMATCH（始终 warning）、
 *   CATALOG_UNAVAILABLE（tolerant warning / strict error）；
 * - 主题引用：THEME_TOKEN_COLLECTION_NOT_FOUND / THEME_TEXT_STYLE_NOT_FOUND / TOKEN_BINDING_NOT_FOUND
 *   （仅当显式提供 library 上下文时校验，缺失为 error）。
 * 20261227-chenweihua
 */
public final class UiDocumentRules {

    private static final int DEFAULT_MAX_ISSUES = 200;
    private static final List<String> TOKEN_BINDING_KEYS = List.of(
            "fillTokenId", "strokeTokenId", "textTokenId", "radiusTokenId", "spacingTokenId");
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ConcurrentHashMap<Path, CatalogIndex> CATALOG_CACHE = new ConcurrentHashMap<>();

    private UiDocumentRules() {
    }

    private record NodeEntry(JsonNode node, String path) {
    }

    private record EventEntry(JsonNode event, String path) {
    }

    private record CatalogIndex(String path, Set<String> types, Map<String, Map<String, String>> propsByType) {
    }

    public static List<UiDocumentIssue> validate(JsonNode doc, UiDocumentValidateOptions options) {
        UiDocumentValidateOptions opts = options == null ? UiDocumentValidateOptions.defaults() : options;
        int maxIssues = Math.max(1, opts.maxIssues());
        List<UiDocumentIssue> issues = new ArrayList<>();
        Consumer<UiDocumentIssue> push = issue -> {
            if (issues.size() < maxIssues) {
                issues.add(issue);
            }
        };
        if (doc == null || !doc.isObject()) {
            return issues;
        }
        List<NodeEntry> nodeEntries = new ArrayList<>();
        collectNodeEntries(doc.get("nodes"), "$.nodes", nodeEntries);

        validateNodeGraph(nodeEntries, push);
        if (opts.strictReferences()) {
            for (int i = 0; i < issues.size(); i++) {
                UiDocumentIssue issue = issues.get(i);
                if ("DANGLING_NODE_REFERENCE".equals(issue.code())) {
                    issues.set(i, issue.withSeverity(UiDocumentIssue.SEVERITY_ERROR));
                }
            }
        }
        validateDataSources(doc, push);
        Set<String> variableIds = validateVariables(doc, push);
        validateEvents(doc, nodeEntries, variableIds, opts.strictReferences(), push);
        validateThemeAndTokenRefs(doc, nodeEntries, opts, push);
        validateCatalogAlignment(nodeEntries, opts, push);
        return issues;
    }

    private static void collectNodeEntries(JsonNode rawNodes, String basePath, List<NodeEntry> out) {
        if (rawNodes == null || !rawNodes.isArray()) {
            return;
        }
        for (int index = 0; index < rawNodes.size(); index++) {
            JsonNode raw = rawNodes.get(index);
            if (raw == null || !raw.isObject()) {
                continue;
            }
            String nodePath = basePath + "[" + index + "]";
            out.add(new NodeEntry(raw, nodePath));
            JsonNode children = raw.get("children");
            if (children != null && children.isArray()) {
                collectNodeEntries(children, nodePath + ".children", out);
            }
        }
    }

    private static void collectEventEntries(JsonNode rawEvents, String basePath, List<EventEntry> out) {
        if (rawEvents == null || !rawEvents.isArray()) {
            return;
        }
        for (int index = 0; index < rawEvents.size(); index++) {
            JsonNode raw = rawEvents.get(index);
            if (raw != null && raw.isObject()) {
                out.add(new EventEntry(raw, basePath + "[" + index + "]"));
            }
        }
    }

    /** 递归遍历动作链（含 conditional.conditions[].actions），回调每个动作及其路径。 */
    private static void walkActions(JsonNode actions, String basePath, ActionVisitor visit) {
        if (actions == null || !actions.isArray()) {
            return;
        }
        for (int index = 0; index < actions.size(); index++) {
            JsonNode raw = actions.get(index);
            if (raw == null || !raw.isObject()) {
                continue;
            }
            String actionPath = basePath + "[" + index + "]";
            visit.visit(raw, actionPath);
            JsonNode conditions = raw.get("conditions");
            if (conditions == null || !conditions.isArray()) {
                continue;
            }
            for (int branchIndex = 0; branchIndex < conditions.size(); branchIndex++) {
                JsonNode branch = conditions.get(branchIndex);
                if (branch == null || !branch.isObject()) {
                    continue;
                }
                walkActions(branch.get("actions"),
                        actionPath + ".conditions[" + branchIndex + "].actions", visit);
            }
        }
    }

    @FunctionalInterface
    private interface ActionVisitor {
        void visit(JsonNode action, String path);
    }

    private static boolean matchesCatalogPropType(JsonNode value, String expected) {
        switch (expected) {
            case "string":
                return value != null && value.isTextual();
            case "number":
                return value != null && value.isNumber() && Double.isFinite(value.doubleValue());
            case "boolean":
                return value != null && value.isBoolean();
            case "array":
                return value != null && value.isArray();
            case "object":
                return value != null && value.isObject();
            default:
                return true;
        }
    }

    private static String catalogActualType(JsonNode value) {
        if (value == null || value.isNull()) {
            return "null";
        }
        if (value.isArray()) {
            return "array";
        }
        if (value.isTextual()) {
            return "string";
        }
        if (value.isNumber()) {
            return "number";
        }
        if (value.isBoolean()) {
            return "boolean";
        }
        if (value.isObject()) {
            return "object";
        }
        return value.getNodeType().name().toLowerCase();
    }

    private static CatalogIndex resolveCatalogIndex(UiDocumentValidateOptions options) {
        if (options.catalogTypes() != null) {
            Set<String> types = new LinkedHashSet<>(options.catalogTypes());
            Map<String, Map<String, String>> props = new LinkedHashMap<>();
            if (options.catalogProps() != null) {
                options.catalogProps().forEach((type, propMap) ->
                        props.put(type, propMap == null ? new LinkedHashMap<>() : new LinkedHashMap<>(propMap)));
            }
            String path = options.catalogPath() == null ? "(injected)" : options.catalogPath();
            return new CatalogIndex(path, types, props);
        }
        Path path = resolveCatalogPath(options.catalogPath());
        return CATALOG_CACHE.computeIfAbsent(path.toAbsolutePath().normalize(), UiDocumentRules::loadCatalogIndex);
    }

    private static Path resolveCatalogPath(String explicitCatalogPath) {
        if (explicitCatalogPath != null && !explicitCatalogPath.isBlank()) {
            String userDir = System.getProperty("user.dir");
            Path base = userDir == null || userDir.isBlank()
                    ? Paths.get("").toAbsolutePath()
                    : Paths.get(userDir).toAbsolutePath().normalize();
            Path raw = Paths.get(explicitCatalogPath.trim());
            Path resolved = (raw.isAbsolute() ? raw : base.resolve(raw)).normalize().toAbsolutePath();
            if (!Files.isRegularFile(resolved)) {
                throw new IllegalStateException("Studio Catalog 快照不存在: " + resolved
                        + "（可用环境变量 STUDIO_CATALOG_PATH 覆盖）");
            }
            return resolved;
        }
        // 与 AI-01 StudioCatalogLoader 同优先级：系统属性 → 环境变量 → 从 user.dir 向上查找
        return StudioCatalogLoader.resolveDefaultPath();
    }

    private static CatalogIndex loadCatalogIndex(Path absolutePath) {
        if (!Files.isRegularFile(absolutePath)) {
            throw new IllegalStateException("Studio Catalog 快照不存在: " + absolutePath
                    + "（可用环境变量 STUDIO_CATALOG_PATH 覆盖）");
        }
        JsonNode parsed;
        try {
            parsed = MAPPER.readTree(Files.readAllBytes(absolutePath));
        } catch (IOException e) {
            throw new IllegalStateException("Studio Catalog 快照读取/解析失败: " + absolutePath
                    + "（" + e.getMessage() + "）", e);
        }
        JsonNode components = parsed == null ? null : parsed.get("components");
        if (components == null || !components.isArray()) {
            throw new IllegalStateException("Studio Catalog 快照缺少 components 数组: " + absolutePath);
        }
        Set<String> types = new LinkedHashSet<>();
        Map<String, Map<String, String>> propsByType = new LinkedHashMap<>();
        for (JsonNode item : components) {
            if (item == null || !item.isObject()) {
                continue;
            }
            JsonNode typeNode = item.get("type");
            if (typeNode == null || !typeNode.isTextual() || typeNode.textValue().isBlank()) {
                continue;
            }
            String type = typeNode.textValue();
            types.add(type);
            Map<String, String> propMap = new LinkedHashMap<>();
            JsonNode propsSchema = item.get("propsSchema");
            if (propsSchema != null && propsSchema.isArray()) {
                for (JsonNode prop : propsSchema) {
                    if (prop == null || !prop.isObject()) {
                        continue;
                    }
                    JsonNode nameNode = prop.get("name");
                    JsonNode typeValue = prop.get("type");
                    if (nameNode != null && nameNode.isTextual()
                            && typeValue != null && typeValue.isTextual()) {
                        propMap.put(nameNode.textValue(), typeValue.textValue());
                    }
                }
            }
            propsByType.put(type, propMap);
        }
        return new CatalogIndex(absolutePath.toString(), types, propsByType);
    }

    /** 清空 Catalog 索引缓存（测试 / 快照热更新用）。 */
    public static void clearCatalogCache() {
        CATALOG_CACHE.clear();
    }

    private static void validateNodeGraph(List<NodeEntry> entries, Consumer<UiDocumentIssue> push) {
        Set<String> nodeIds = new LinkedHashSet<>();
        Map<String, NodeEntry> byId = new LinkedHashMap<>();
        for (NodeEntry entry : entries) {
            JsonNode idNode = entry.node().get("id");
            if (idNode == null || !idNode.isTextual() || idNode.textValue().trim().isEmpty()) {
                continue;
            }
            String id = idNode.textValue();
            if (nodeIds.contains(id)) {
                push.accept(UiDocumentIssue.error("DUPLICATE_NODE_ID",
                        UiDocumentJson.childPath(entry.path(), "id"), "节点 id 重复: " + id));
                continue;
            }
            nodeIds.add(id);
            byId.put(id, entry);
        }
        for (NodeEntry entry : entries) {
            JsonNode idNode = entry.node().get("id");
            JsonNode parentNode = entry.node().get("parentId");
            if (parentNode == null || !parentNode.isTextual() || parentNode.textValue().trim().isEmpty()) {
                continue;
            }
            String parentId = parentNode.textValue();
            String id = idNode != null && idNode.isTextual() ? idNode.textValue() : null;
            String parentPath = UiDocumentJson.childPath(entry.path(), "parentId");
            if (parentId.equals(id)) {
                push.accept(UiDocumentIssue.error("SELF_PARENT_ID", parentPath,
                        "节点不能以自身为父: " + parentId));
                continue;
            }
            if (!nodeIds.contains(parentId)) {
                push.accept(UiDocumentIssue.error("DANGLING_PARENT_ID", parentPath,
                        "parentId 指向不存在的节点: " + parentId));
                continue;
            }
            Set<String> seen = new LinkedHashSet<>();
            String cursor = parentId;
            while (cursor != null && !cursor.isEmpty()) {
                if (seen.contains(cursor)) {
                    push.accept(UiDocumentIssue.error("PARENT_CYCLE", parentPath,
                            "节点层级存在环（自 " + id + " 经 parentId=" + parentId + " 回到已访问节点 " + cursor + "）"));
                    break;
                }
                seen.add(cursor);
                NodeEntry parentEntry = byId.get(cursor);
                if (parentEntry == null) {
                    break;
                }
                JsonNode nextParent = parentEntry.node().get("parentId");
                cursor = nextParent != null && nextParent.isTextual() && !nextParent.textValue().isEmpty()
                        ? nextParent.textValue() : null;
            }
        }
        for (NodeEntry entry : entries) {
            for (String key : List.of("from", "to")) {
                JsonNode endpoint = entry.node().get(key);
                if (endpoint == null || !endpoint.isObject()) {
                    continue;
                }
                JsonNode refIdNode = endpoint.get("id");
                if (refIdNode == null || !refIdNode.isTextual() || refIdNode.textValue().trim().isEmpty()) {
                    continue;
                }
                String refId = refIdNode.textValue();
                if (nodeIds.contains(refId)) {
                    continue;
                }
                push.accept(UiDocumentIssue.warning("DANGLING_NODE_REFERENCE",
                        UiDocumentJson.childPath(UiDocumentJson.childPath(entry.path(), key), "id"),
                        "连线端点 " + key + ".id 指向不存在的节点: " + refId));
            }
        }
    }

    private static void validateDataSources(JsonNode doc, Consumer<UiDocumentIssue> push) {
        JsonNode dataSources = doc.get("dataSources");
        if (dataSources == null || !dataSources.isArray()) {
            return;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (int index = 0; index < dataSources.size(); index++) {
            JsonNode item = dataSources.get(index);
            if (item == null || !item.isObject()) {
                continue;
            }
            JsonNode idNode = item.get("id");
            if (idNode == null || !idNode.isTextual() || idNode.textValue().trim().isEmpty()) {
                continue;
            }
            String id = idNode.textValue();
            if (seen.contains(id)) {
                push.accept(UiDocumentIssue.error("DUPLICATE_DATASOURCE_ID",
                        "$.dataSources[" + index + "].id", "数据源 id 重复: " + id));
            } else {
                seen.add(id);
            }
        }
    }

    private static Set<String> validateVariables(JsonNode doc, Consumer<UiDocumentIssue> push) {
        Set<String> ids = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        JsonNode variables = doc.get("variables");
        if (variables == null || !variables.isArray()) {
            return ids;
        }
        for (int index = 0; index < variables.size(); index++) {
            JsonNode item = variables.get(index);
            if (item == null || !item.isObject()) {
                continue;
            }
            JsonNode idNode = item.get("id");
            if (idNode != null && idNode.isTextual() && !idNode.textValue().trim().isEmpty()) {
                String id = idNode.textValue();
                if (ids.contains(id)) {
                    push.accept(UiDocumentIssue.error("DUPLICATE_VARIABLE_ID",
                            "$.variables[" + index + "].id", "变量 id 重复: " + id));
                } else {
                    ids.add(id);
                }
            }
            JsonNode scopeNode = item.get("scope");
            JsonNode nameNode = item.get("name");
            if (scopeNode != null && scopeNode.isTextual()
                    && nameNode != null && nameNode.isTextual() && !nameNode.textValue().trim().isEmpty()) {
                String scope = scopeNode.textValue();
                String name = nameNode.textValue();
                String nameKey = scope + "\u0000" + name;
                if (names.contains(nameKey)) {
                    push.accept(UiDocumentIssue.error("DUPLICATE_VARIABLE_NAME",
                            "$.variables[" + index + "].name",
                            "同一作用域(" + scope + ")下变量名重复: " + name));
                } else {
                    names.add(nameKey);
                }
            }
            JsonNode typeNode = item.get("type");
            JsonNode defaultNode = item.get("defaultValue");
            String type = typeNode != null && typeNode.isTextual() ? typeNode.textValue() : null;
            boolean mismatch = false;
            if ("number".equals(type)) {
                mismatch = !(defaultNode != null && defaultNode.isNumber()
                        && Double.isFinite(defaultNode.doubleValue()));
            } else if ("boolean".equals(type)) {
                mismatch = !(defaultNode != null && defaultNode.isBoolean());
            } else if ("text".equals(type) || "color".equals(type)) {
                mismatch = !(defaultNode != null && defaultNode.isTextual());
            }
            if (mismatch) {
                String name = nameNode == null || nameNode.isNull() ? "null" : UiDocumentJson.jsonText(nameNode);
                push.accept(UiDocumentIssue.error("VARIABLE_DEFAULT_TYPE_MISMATCH",
                        "$.variables[" + index + "].defaultValue",
                        "变量 " + name + " 的 defaultValue 与 type=" + type + " 不匹配（实际 "
                                + UiDocumentJson.typeName(defaultNode) + "）"));
            }
        }
        return ids;
    }

    private static void validateEvents(JsonNode doc, List<NodeEntry> nodeEntries, Set<String> variableIds,
                                       boolean strictReferences, Consumer<UiDocumentIssue> push) {
        List<EventEntry> events = new ArrayList<>();
        collectEventEntries(doc.get("events"), "$.events", events);
        Set<String> topIds = new LinkedHashSet<>();
        for (int index = 0; index < events.size(); index++) {
            EventEntry entry = events.get(index);
            JsonNode idNode = entry.event().get("id");
            if (idNode == null || !idNode.isTextual() || idNode.textValue().trim().isEmpty()) {
                continue;
            }
            String id = idNode.textValue();
            if (topIds.contains(id)) {
                push.accept(UiDocumentIssue.error("DUPLICATE_EVENT_ID",
                        "$.events[" + index + "].id", "页面事件 id 重复: " + id));
            } else {
                topIds.add(id);
            }
        }
        for (NodeEntry nodeEntry : nodeEntries) {
            collectEventEntries(nodeEntry.node().get("events"), nodeEntry.path() + ".events", events);
        }
        String severity = strictReferences ? UiDocumentIssue.SEVERITY_ERROR : UiDocumentIssue.SEVERITY_WARNING;
        for (EventEntry entry : events) {
            walkActions(entry.event().get("actions"), entry.path() + ".actions", (action, actionPath) -> {
                JsonNode variable = action.get("variable");
                if (variable == null || !variable.isObject()) {
                    return;
                }
                JsonNode variableIdNode = variable.get("id");
                if (variableIdNode == null || !variableIdNode.isTextual()
                        || variableIdNode.textValue().trim().isEmpty()
                        || variableIds.contains(variableIdNode.textValue())) {
                    return;
                }
                String variableId = variableIdNode.textValue();
                push.accept(new UiDocumentIssue("UNKNOWN_VARIABLE_REF", actionPath + ".variable.id",
                        "事件动作引用了不存在的变量 id: " + variableId, severity, null));
            });
        }
    }

    private static void validateThemeAndTokenRefs(JsonNode doc, List<NodeEntry> nodeEntries,
                                                  UiDocumentValidateOptions options,
                                                  Consumer<UiDocumentIssue> push) {
        UiDocumentLibraryContext library = options.library();
        if (library == null) {
            return;
        }
        Set<String> collectionIds = new LinkedHashSet<>();
        Set<String> tokenIds = new LinkedHashSet<>();
        JsonNode collections = library.tokenCollections();
        if (collections != null && collections.isArray()) {
            for (JsonNode collection : collections) {
                if (collection == null || !collection.isObject()) {
                    continue;
                }
                JsonNode id = collection.get("id");
                if (id != null && id.isTextual()) {
                    collectionIds.add(id.textValue());
                }
                JsonNode tokens = collection.get("tokens");
                if (tokens != null && tokens.isArray()) {
                    for (JsonNode token : tokens) {
                        if (token != null && token.isObject()) {
                            JsonNode tokenId = token.get("id");
                            if (tokenId != null && tokenId.isTextual()) {
                                tokenIds.add(tokenId.textValue());
                            }
                        }
                    }
                }
            }
        }
        Set<String> textStyleIds = new LinkedHashSet<>();
        JsonNode textStyles = library.textStyles();
        if (textStyles != null && textStyles.isArray()) {
            for (JsonNode style : textStyles) {
                if (style != null && style.isObject()) {
                    JsonNode id = style.get("id");
                    if (id != null && id.isTextual()) {
                        textStyleIds.add(id.textValue());
                    }
                }
            }
        }
        JsonNode theme = doc.get("theme");
        if (theme != null && theme.isObject()) {
            JsonNode tokenCollectionIds = theme.get("tokenCollectionIds");
            if (tokenCollectionIds != null && tokenCollectionIds.isArray()) {
                for (int index = 0; index < tokenCollectionIds.size(); index++) {
                    JsonNode id = tokenCollectionIds.get(index);
                    if (id != null && id.isTextual() && !collectionIds.contains(id.textValue())) {
                        push.accept(UiDocumentIssue.error("THEME_TOKEN_COLLECTION_NOT_FOUND",
                                "$.theme.tokenCollectionIds[" + index + "]",
                                "theme 引用的 TokenCollection 不存在: " + id.textValue()));
                    }
                }
            }
            JsonNode themeTextStyleIds = theme.get("textStyleIds");
            if (themeTextStyleIds != null && themeTextStyleIds.isArray()) {
                for (int index = 0; index < themeTextStyleIds.size(); index++) {
                    JsonNode id = themeTextStyleIds.get(index);
                    if (id != null && id.isTextual() && !textStyleIds.contains(id.textValue())) {
                        push.accept(UiDocumentIssue.error("THEME_TEXT_STYLE_NOT_FOUND",
                                "$.theme.textStyleIds[" + index + "]",
                                "theme 引用的文本样式不存在: " + id.textValue()));
                    }
                }
            }
        }
        for (NodeEntry entry : nodeEntries) {
            JsonNode tokenBindings = entry.node().get("tokenBindings");
            if (tokenBindings == null || !tokenBindings.isObject()) {
                continue;
            }
            for (String key : TOKEN_BINDING_KEYS) {
                JsonNode tokenIdNode = tokenBindings.get(key);
                if (tokenIdNode == null || !tokenIdNode.isTextual() || tokenIdNode.textValue().trim().isEmpty()) {
                    continue;
                }
                String tokenId = tokenIdNode.textValue();
                if (tokenIds.contains(tokenId)) {
                    continue;
                }
                push.accept(UiDocumentIssue.error("TOKEN_BINDING_NOT_FOUND",
                        entry.path() + ".tokenBindings." + key,
                        "节点 tokenBindings." + key + " 引用的 token 不存在: " + tokenId));
            }
        }
    }

    private static void validateCatalogAlignment(List<NodeEntry> nodeEntries,
                                                 UiDocumentValidateOptions options,
                                                 Consumer<UiDocumentIssue> push) {
        String policy = options.catalogPolicy();
        if (UiDocumentValidateOptions.CATALOG_POLICY_OFF.equals(policy)) {
            return;
        }
        CatalogIndex index;
        try {
            index = resolveCatalogIndex(options);
        } catch (RuntimeException e) {
            String error = e.getMessage() == null ? "未知原因" : e.getMessage();
            String severity = UiDocumentValidateOptions.CATALOG_POLICY_STRICT.equals(policy)
                    ? UiDocumentIssue.SEVERITY_ERROR : UiDocumentIssue.SEVERITY_WARNING;
            push.accept(new UiDocumentIssue("CATALOG_UNAVAILABLE", "$",
                    "Studio Catalog 快照不可用，已跳过类型对齐检查: " + error, severity, null));
            return;
        }
        String typeSeverity = UiDocumentValidateOptions.CATALOG_POLICY_STRICT.equals(policy)
                ? UiDocumentIssue.SEVERITY_ERROR : UiDocumentIssue.SEVERITY_WARNING;
        for (NodeEntry entry : nodeEntries) {
            JsonNode typeNode = entry.node().get("type");
            String type = typeNode != null && typeNode.isTextual() ? typeNode.textValue() : null;
            if (type != null && !type.isEmpty() && !index.types().contains(type)) {
                push.accept(new UiDocumentIssue("CATALOG_TYPE_NOT_LISTED",
                        UiDocumentJson.childPath(entry.path(), "type"),
                        "节点类型 " + type + " 不在 Catalog 快照中（共 " + index.types().size()
                                + " 种；快照可能滞后于 AI-02 新增类型）",
                        typeSeverity, null));
            }
            if (type == null || type.isEmpty()) {
                continue;
            }
            Map<String, String> propSchema = index.propsByType().get(type);
            JsonNode props = entry.node().get("props");
            if (propSchema == null || props == null || !props.isObject()) {
                continue;
            }
            for (Map.Entry<String, JsonNode> field : props.properties()) {
                String key = field.getKey();
                String valuePath = UiDocumentJson.childPath(UiDocumentJson.childPath(entry.path(), "props"), key);
                String expected = propSchema.get(key);
                if (expected == null) {
                    push.accept(UiDocumentIssue.warning("CATALOG_PROP_UNKNOWN", valuePath,
                            "节点 " + type + " 的 props." + key + " 未登记在 Catalog propsSchema 中（软提示，不阻断）"));
                } else if (!matchesCatalogPropType(field.getValue(), expected)) {
                    push.accept(UiDocumentIssue.warning("CATALOG_PROP_TYPE_MISMATCH", valuePath,
                            "节点 " + type + " 的 props." + key + " 期望 Catalog 类型 " + expected
                                    + "（实际 " + catalogActualType(field.getValue()) + "）"));
                }
            }
        }
    }
}
