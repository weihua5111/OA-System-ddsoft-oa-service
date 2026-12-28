package org.flowengine.studio.application.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * STUDIO-AI-03-WP2：UI Document v2 Schema 加载器（唯一真源：spec/studio/ui-document-v2.schema.json）。
 * <p>
 * 与前端 WP1 uiDocumentSchema.ts / 后端 StudioCatalogLoader 同口径的路径解析：
 * <ol>
 *   <li>JVM 系统属性 {@code studio.ui-document-v2.schema-path}（可用 -D 指定）；</li>
 *   <li>环境变量 {@code STUDIO_UI_DOC_V2_SCHEMA_PATH}；</li>
 *   <li>从 {@code user.dir}（或显式起始目录）逐级向上查找 {@code spec/studio/ui-document-v2.schema.json}。</li>
 * </ol>
 * 显式路径不存在直接报错，不静默回退；JSON 损坏、根不是对象、含解释器不支持的关键字一律 fail-fast。
 * 成功解析按绝对路径线程安全缓存；失败不缓存。
 * 20261227-chenweihua
 */
public final class UiDocumentSchemaLoader {

    public static final String SCHEMA_RELATIVE_PATH = "spec/studio/ui-document-v2.schema.json";
    public static final String PATH_PROPERTY = "studio.ui-document-v2.schema-path";
    public static final String PATH_ENV = "STUDIO_UI_DOC_V2_SCHEMA_PATH";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ConcurrentHashMap<Path, JsonNode> CACHE = new ConcurrentHashMap<>();

    private UiDocumentSchemaLoader() {
    }

    /** 解析默认 Schema 路径（系统属性 → 环境变量 → 从 user.dir 逐级向上）。 */
    public static Path resolveDefaultPath() {
        String userDir = System.getProperty("user.dir");
        Path startDir = userDir == null || userDir.isBlank()
                ? Paths.get("").toAbsolutePath()
                : Paths.get(userDir);
        return resolve(System.getProperty(PATH_PROPERTY), System.getenv(PATH_ENV), startDir);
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
            Path candidate = cursor.resolve(SCHEMA_RELATIVE_PATH).normalize();
            attempted.add(candidate);
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath().normalize();
            }
            cursor = cursor.getParent();
        }
        throw new UiDocumentSchemaLoadException(
                "未找到 UI Document v2 Schema " + SCHEMA_RELATIVE_PATH + "；已从 " + base
                        + " 逐级向上尝试路径: " + attempted
                        + "；可通过 -D" + PATH_PROPERTY + "=<file> 或环境变量 " + PATH_ENV + " 指定 Schema 路径",
                "", "not found");
    }

    /** 解析显式覆盖路径（如校验选项 schemaPath），相对起始目录解析；不存在直接报错。 */
    public static Path resolveExplicitPath(String overridePath, Path startDir) {
        if (overridePath == null || overridePath.isBlank()) {
            throw new UiDocumentSchemaLoadException("UI Document v2 Schema 显式路径为空", "", "empty path");
        }
        return requireExplicitPath(overridePath.trim(), "schemaPath", startDir);
    }

    /** 进程内共享缓存（按绝对路径缓存，线程安全）；解析/加载失败直接抛错且不缓存。 */
    public static JsonNode shared() {
        return loadCached(resolveDefaultPath());
    }

    /** 按当前配置/环境变量/向上查找重新加载（不走共享缓存，便于测试覆盖路径优先级）。 */
    public static JsonNode load() {
        return load(resolveDefaultPath());
    }

    /** 按绝对路径缓存加载（校验器热路径使用）。 */
    public static JsonNode loadCached(Path path) {
        if (path == null) {
            throw new UiDocumentSchemaLoadException("UI Document v2 Schema 路径为空", "", "null path");
        }
        Path absolute = path.toAbsolutePath().normalize();
        return CACHE.computeIfAbsent(absolute, UiDocumentSchemaLoader::load);
    }

    /** 解析并校验 Schema 文件（不写共享缓存）。 */
    public static JsonNode load(Path path) {
        if (path == null) {
            throw new UiDocumentSchemaLoadException("UI Document v2 Schema 路径为空", "", "null path");
        }
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absolute)) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 文件不存在: " + absolute
                            + "（可通过 -D" + PATH_PROPERTY + "=<file> 或环境变量 " + PATH_ENV + " 指定）",
                    absolute.toString(), "ENOENT");
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(absolute);
        } catch (IOException e) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 文件读取失败: " + absolute + "（" + e.getMessage() + "）",
                    absolute.toString(), e.getMessage(), e);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(bytes);
        } catch (IOException e) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 不是合法 JSON: " + absolute + "（" + e.getMessage() + "）",
                    absolute.toString(), e.getMessage(), e);
        }
        if (root == null || !root.isObject()) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 根必须是 JSON 对象: " + absolute,
                    absolute.toString(), "invalid root");
        }
        try {
            JsonSchemaValidator.validateSchemaKeywords(root);
        } catch (IllegalArgumentException e) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 内容无效: " + absolute + "（" + e.getMessage() + "）",
                    absolute.toString(), e.getMessage(), e);
        }
        return root;
    }

    /** 清空 Schema 缓存（测试 / Schema 文件热更新用）。 */
    public static void clearCache() {
        CACHE.clear();
    }

    private static Path requireExplicitPath(String value, String source, Path startDir) {
        Path raw;
        try {
            raw = Paths.get(value);
        } catch (Exception e) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 路径非法（来源 " + source + "）: " + value, value, e.getMessage(), e);
        }
        Path base = normalizeStart(startDir);
        Path resolved = (raw.isAbsolute() ? raw : base.resolve(raw)).normalize().toAbsolutePath();
        if (Files.isDirectory(resolved)) {
            resolved = resolved.resolve(SCHEMA_RELATIVE_PATH).normalize().toAbsolutePath();
        }
        if (!Files.isRegularFile(resolved)) {
            throw new UiDocumentSchemaLoadException(
                    "UI Document v2 Schema 文件不存在（来源 " + source + "）: " + resolved
                            + "（可通过 -D" + PATH_PROPERTY + "=<file> 或环境变量 " + PATH_ENV + " 指定）",
                    resolved.toString(), "ENOENT");
        }
        return resolved;
    }

    private static Path normalizeStart(Path startDir) {
        Path base = startDir == null ? Paths.get("").toAbsolutePath() : startDir;
        return base.toAbsolutePath().normalize();
    }
}
