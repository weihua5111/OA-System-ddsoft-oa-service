package org.flowengine.studio.application.ai.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Studio Catalog 快照加载器（唯一真源：spec/studio/catalog/v1/catalog.json）。
 * <p>路径解析优先级：
 * <ol>
 *   <li>JVM 系统属性 {@code studio.ai.catalog-path}（与 Spring 配置属性同名，可用 -D 指定）；</li>
 *   <li>环境变量 {@code STUDIO_CATALOG_PATH}；</li>
 *   <li>从 {@code user.dir}（或显式起始目录）逐级向上查找 {@code spec/studio/catalog/v1/catalog.json}。</li>
 * </ol>
 * 显式指定的路径不存在时直接报错，不静默回退；快照损坏/缺字段/计数不一致一律 fail-fast。
 * 开发日期：2026-12-27
 */
public final class StudioCatalogLoader {

    public static final String CATALOG_RELATIVE_PATH = "spec/studio/catalog/v1/catalog.json";
    public static final String PATH_PROPERTY = "studio.ai.catalog-path";
    public static final String PATH_ENV = "STUDIO_CATALOG_PATH";
    public static final String SUPPORTED_SCHEMA_VERSION = "studio.catalog/v1";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ConcurrentHashMap<Path, StudioCatalog> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> GRADES = new LinkedHashSet<>(StudioCatalog.GRADES);

    private StudioCatalogLoader() {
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
    public static StudioCatalog shared() {
        Path path = resolveDefaultPath();
        return CACHE.computeIfAbsent(path, StudioCatalogLoader::load);
    }

    /** 按当前配置/环境变量/向上查找重新加载（不走共享缓存，便于测试覆盖路径优先级）。 */
    public static StudioCatalog load() {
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
            Path candidate = cursor.resolve(CATALOG_RELATIVE_PATH).normalize();
            attempted.add(candidate);
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未找到 Studio Catalog 快照 " + CATALOG_RELATIVE_PATH
                + "；已从 " + base + " 逐级向上尝试路径: " + attempted
                + "；可通过 -D" + PATH_PROPERTY + "=<file> 或环境变量 " + PATH_ENV + " 指定快照路径");
    }

    /** 解析并校验快照，返回只读 Catalog。 */
    public static StudioCatalog load(Path path) {
        if (path == null) {
            throw new IllegalStateException("Studio Catalog 快照路径为空");
        }
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absolute)) {
            throw new IllegalStateException("Studio Catalog 快照不存在: " + absolute);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readAllBytes(absolute));
        } catch (IOException e) {
            throw new IllegalStateException("Studio Catalog 快照 JSON 解析失败: " + absolute + ": " + e.getMessage(), e);
        }
        try {
            return parseCatalog(root);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Studio Catalog 快照内容无效: " + absolute + ": " + e.getMessage(), e);
        }
    }

    private static StudioCatalog parseCatalog(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("快照根节点必须是 JSON 对象");
        }
        String schemaVersion = requireText(root, "schemaVersion", "快照顶层");
        if (!SUPPORTED_SCHEMA_VERSION.equals(schemaVersion)) {
            throw new IllegalArgumentException("不支持的 schemaVersion: " + schemaVersion
                    + "（期望 " + SUPPORTED_SCHEMA_VERSION + "）");
        }
        JsonNode countsNode = root.get("counts");
        if (countsNode == null || !countsNode.isObject()) {
            throw new IllegalArgumentException("快照缺字段 counts（必须为对象）");
        }
        JsonNode componentsNode = root.get("components");
        if (componentsNode == null || !componentsNode.isArray()) {
            throw new IllegalArgumentException("快照缺字段 components（必须为数组）");
        }
        if (componentsNode.isEmpty()) {
            throw new IllegalArgumentException("components 不能为空");
        }
        List<CatalogComponent> components = new ArrayList<>(componentsNode.size());
        Map<String, CatalogComponent> seen = new HashMap<>();
        for (int i = 0; i < componentsNode.size(); i++) {
            CatalogComponent component = parseComponent(componentsNode.get(i), i);
            String key = component.type().toLowerCase(Locale.ROOT);
            if (seen.putIfAbsent(key, component) != null) {
                throw new IllegalArgumentException("存在重复组件类型: " + component.type());
            }
            components.add(component);
        }
        CatalogCounts declared = parseCounts(countsNode);
        validateCounts(declared, components);
        return new StudioCatalog(schemaVersion, declared, components);
    }

    private static CatalogComponent parseComponent(JsonNode item, int index) {
        String context = "components[" + index + "]";
        if (item == null || !item.isObject()) {
            throw new IllegalArgumentException(context + " 必须是对象");
        }
        String type = requireText(item, "type", context);
        String displayName = requireText(item, "displayName", "组件 " + type);
        String grade = requireText(item, "grade", "组件 " + type);
        if (!GRADES.contains(grade)) {
            throw new IllegalArgumentException("组件 " + type + " 的 grade 非法: " + grade);
        }
        JsonNode generatableNode = item.get("generatable");
        if (generatableNode == null || !generatableNode.isBoolean()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 generatable（必须为布尔）");
        }
        boolean generatable = generatableNode.booleanValue();
        boolean shouldGeneratable = StudioCatalog.GRADE_GENERATABLE.equals(grade)
                || StudioCatalog.GRADE_BUSINESS.equals(grade);
        if (generatable != shouldGeneratable) {
            throw new IllegalArgumentException("组件 " + type + " 的 grade=" + grade
                    + " 与 generatable=" + generatable + " 不一致");
        }
        JsonNode tierNode = item.get("tier");
        Integer tier = null;
        if (generatable) {
            if (tierNode == null || !tierNode.isIntegralNumber()) {
                throw new IllegalArgumentException("组件 " + type + " 缺字段 tier（可生成类型必须为 1..4 整数）");
            }
            tier = tierNode.intValue();
            if (tier < 1 || tier > 4) {
                throw new IllegalArgumentException("组件 " + type + " 的 tier 超出范围 1..4: " + tier);
            }
        } else if (tierNode != null && !tierNode.isNull()) {
            throw new IllegalArgumentException("组件 " + type + " 不可生成时 tier 必须为 null");
        }
        JsonNode complexityNode = item.get("complexity");
        if (complexityNode == null || !complexityNode.isIntegralNumber()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 complexity（必须为整数）");
        }
        int complexity = complexityNode.intValue();

        JsonNode propsNode = item.get("propsSchema");
        if (propsNode == null || !propsNode.isArray()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 propsSchema（必须为数组）");
        }
        List<CatalogPropSchema> props = new ArrayList<>(propsNode.size());
        Set<String> propNames = new LinkedHashSet<>();
        for (int j = 0; j < propsNode.size(); j++) {
            JsonNode propNode = propsNode.get(j);
            String propContext = "组件 " + type + " 的 propsSchema[" + j + "]";
            if (propNode == null || !propNode.isObject()) {
                throw new IllegalArgumentException(propContext + " 必须是对象");
            }
            String name = requireText(propNode, "name", propContext);
            String propType = requireText(propNode, "type", propContext);
            if (!propNames.add(name)) {
                throw new IllegalArgumentException("组件 " + type + " 的 propsSchema 存在重复字段: " + name);
            }
            boolean required = false;
            JsonNode requiredNode = propNode.get("required");
            if (requiredNode != null && requiredNode.isBoolean()) {
                required = requiredNode.booleanValue();
            }
            props.add(new CatalogPropSchema(name, propType, required,
                    propNode.get("default"), propNode.get("options"), optionalText(propNode, "description")));
        }

        JsonNode acceptsChildrenNode = item.get("acceptsChildren");
        if (acceptsChildrenNode == null || !acceptsChildrenNode.isBoolean()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 acceptsChildren（必须为布尔）");
        }
        boolean acceptsChildren = acceptsChildrenNode.booleanValue();

        JsonNode childRulesNode = item.get("childRules");
        if (childRulesNode == null || !childRulesNode.isObject()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 childRules（必须为对象）");
        }
        JsonNode allowedNode = childRulesNode.get("allowedTypes");
        if (allowedNode == null || !allowedNode.isArray()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 childRules.allowedTypes（必须为数组）");
        }
        List<String> allowedTypes = new ArrayList<>(allowedNode.size());
        for (JsonNode allowed : allowedNode) {
            if (!allowed.isTextual()) {
                throw new IllegalArgumentException("组件 " + type + " 的 childRules.allowedTypes 必须为字符串数组");
            }
            allowedTypes.add(allowed.asText());
        }
        Integer maxChildren = null;
        JsonNode maxChildrenNode = childRulesNode.get("maxChildren");
        if (maxChildrenNode != null && !maxChildrenNode.isNull()) {
            if (!maxChildrenNode.isIntegralNumber()) {
                throw new IllegalArgumentException("组件 " + type + " 的 childRules.maxChildren 必须为整数或 null");
            }
            maxChildren = maxChildrenNode.intValue();
        }

        JsonNode sizeModeNode = item.get("sizeMode");
        if (sizeModeNode == null || !sizeModeNode.isObject()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 sizeMode（必须为对象）");
        }
        String sizeDefault = requireText(sizeModeNode, "default", "组件 " + type + " 的 sizeMode");
        JsonNode supportedNode = sizeModeNode.get("supported");
        if (supportedNode == null || !supportedNode.isArray()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 sizeMode.supported（必须为数组）");
        }
        List<String> supported = new ArrayList<>(supportedNode.size());
        for (JsonNode mode : supportedNode) {
            if (!mode.isTextual()) {
                throw new IllegalArgumentException("组件 " + type + " 的 sizeMode.supported 必须为字符串数组");
            }
            supported.add(mode.asText());
        }

        JsonNode aiNode = item.get("ai");
        if (aiNode == null || !aiNode.isObject()) {
            throw new IllegalArgumentException("组件 " + type + " 缺字段 ai（必须为对象）");
        }
        String promptHint = requireText(aiNode, "promptHint", "组件 " + type + " 的 ai");

        return new CatalogComponent(
                type,
                displayName,
                optionalText(item, "category"),
                optionalText(item, "group"),
                optionalText(item, "description"),
                grade,
                generatable,
                tier,
                complexity,
                props,
                acceptsChildren,
                allowedTypes,
                maxChildren,
                sizeDefault,
                supported,
                promptHint,
                optionalText(aiNode, "whenToUse")
        );
    }

    private static CatalogCounts parseCounts(JsonNode countsNode) {
        int total = requireInt(countsNode, "total", "counts");
        int generatable = requireInt(countsNode, "generatable", "counts");
        int nonGeneratable = requireInt(countsNode, "nonGeneratable", "counts");
        Map<String, Integer> byGrade = requireIntMap(countsNode.get("byGrade"), "counts.byGrade");
        Map<String, Integer> byGroup = requireIntMap(countsNode.get("byGroup"), "counts.byGroup");
        return new CatalogCounts(total, generatable, nonGeneratable, byGrade, byGroup);
    }

    private static void validateCounts(CatalogCounts declared, List<CatalogComponent> components) {
        int total = components.size();
        int generatable = 0;
        Map<String, Integer> actualGrade = new LinkedHashMap<>();
        Map<String, Integer> actualGroup = new LinkedHashMap<>();
        for (CatalogComponent component : components) {
            if (component.generatable()) {
                generatable++;
            }
            actualGrade.merge(component.grade(), 1, Integer::sum);
            String group = component.group() == null || component.group().isBlank()
                    ? "ungrouped" : component.group();
            actualGroup.merge(group, 1, Integer::sum);
        }
        int nonGeneratable = total - generatable;
        if (declared.total() != total || declared.generatable() != generatable
                || declared.nonGeneratable() != nonGeneratable) {
            throw new IllegalArgumentException("counts 与 components 统计不一致: declared total=" + declared.total()
                    + ", generatable=" + declared.generatable() + ", nonGeneratable=" + declared.nonGeneratable()
                    + "；实际 total=" + total + ", generatable=" + generatable + ", nonGeneratable=" + nonGeneratable);
        }
        if (!actualGrade.equals(declared.byGrade())) {
            throw new IllegalArgumentException("counts.byGrade 与 components 统计不一致: declared=" + declared.byGrade()
                    + "；实际=" + actualGrade);
        }
        if (!actualGroup.equals(declared.byGroup())) {
            throw new IllegalArgumentException("counts.byGroup 与 components 统计不一致: declared=" + declared.byGroup()
                    + "；实际=" + actualGroup);
        }
    }

    private static Path requireExplicitPath(String value, String source, Path startDir) {
        Path raw;
        try {
            raw = Paths.get(value);
        } catch (Exception e) {
            throw new IllegalStateException("Studio Catalog 路径非法（来源 " + source + "）: " + value, e);
        }
        Path base = normalizeStart(startDir);
        Path resolved = (raw.isAbsolute() ? raw : base.resolve(raw)).normalize().toAbsolutePath();
        if (Files.isDirectory(resolved)) {
            resolved = resolved.resolve(CATALOG_RELATIVE_PATH).normalize().toAbsolutePath();
        }
        if (!Files.isRegularFile(resolved)) {
            throw new IllegalStateException("Studio Catalog 快照不存在（来源 " + source + "）: " + resolved);
        }
        return resolved;
    }

    private static Path normalizeStart(Path startDir) {
        Path base = startDir == null ? Paths.get("").toAbsolutePath() : startDir;
        return base.toAbsolutePath().normalize();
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
