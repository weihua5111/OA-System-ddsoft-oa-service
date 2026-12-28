package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Studio 生成提示词版本注册表：
 * 从 {@code spec/prompts/studio-generation/<version>/*.json} 加载版本化提示词模板
 * （每个模板声明 id / version / sha256 / description / template），加载时逐一校验：
 * <ul>
 *   <li>字段齐全非空，version 与目录版本一致；</li>
 *   <li>{@code sha256} 必须等于 template UTF-8 字节的 SHA-256（篡改/漂移 fail-fast）；</li>
 *   <li>id 唯一；版本目录为空/不存在 fail-fast。</li>
 * </ul>
 * 可追溯性：日志/摘要只记录 {@code id@version#sha前8位} 或 {@link #revisionTag()}，不落全文。
 * 路径解析优先级：JVM 系统属性 {@code studio.ai.prompts-path} → 环境变量 {@code STUDIO_PROMPTS_PATH}
 * → 配置 {@code flowengine.studio.ai.context.prompts-dir}（绝对路径直接使用；相对路径从 user.dir 逐级向上查找）。
 * 部署兜底（20261227-chenweihua 集成）：未显式指定目录且文件系统逐级查找都找不到时，回退到随包内置的
 * classpath 模板 {@code spec/prompts/studio-generation/<version>/*.json}（仍逐份做 sha256 完整性校验），
 * 避免部署目录不含 spec/ 时阻断应用启动；显式指定目录不存在时仍 fail-fast，模板哈希不一致任何路径都 fail-fast。
 * 20261227-chenweihua STUDIO-AI-13 WP2
 */
@Component
public class PromptVersionRegistry {

    public static final String DEFAULT_PROMPTS_DIR = "spec/prompts/studio-generation";
    public static final String DEFAULT_VERSION = "v1";
    public static final String PATH_PROPERTY = "studio.ai.prompts-path";
    public static final String PATH_ENV = "STUDIO_PROMPTS_PATH";
    /** 随包内置模板的 classpath 位置前缀。 */
    public static final String CLASSPATH_PREFIX = "classpath*:spec/prompts/studio-generation/";

    private static final Logger log = LoggerFactory.getLogger(PromptVersionRegistry.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 单个版本化提示词模板（sha256 为 template 的 UTF-8 SHA-256 实际值）。 */
    public record PromptVersion(String id, String version, String sha256, String description, String template) {
        public PromptVersion {
            id = id == null ? "" : id;
            version = version == null ? "" : version;
            sha256 = sha256 == null ? "" : sha256;
            description = description == null ? "" : description;
            template = template == null ? "" : template;
        }

        /** 日志/摘要可用的哈希前缀（前 8 位）。 */
        public String shortSha() {
            return sha256.length() >= 8 ? sha256.substring(0, 8) : sha256;
        }

        /** 可追溯标签：id@version#sha前8位。 */
        public String tag() {
            return id + "@" + version + "#" + shortSha();
        }
    }

    private final Path baseDirectory;
    private final String version;
    private final Map<String, PromptVersion> byId;
    private final String fingerprint;

    @Autowired
    public PromptVersionRegistry(ContextProperties properties) {
        this(loadForProperties(properties));
    }

    public PromptVersionRegistry(Path baseDirectory, String version) {
        this(loadFromDirectory(baseDirectory, version));
    }

    private PromptVersionRegistry(Loaded loaded) {
        this.baseDirectory = loaded.baseDirectory();
        this.version = loaded.version();
        this.byId = java.util.Collections.unmodifiableMap(loaded.templates());
        StringBuilder tags = new StringBuilder();
        for (PromptVersion prompt : loaded.templates().values()) {
            if (tags.length() > 0) {
                tags.append('|');
            }
            tags.append(prompt.id()).append('@').append(prompt.version()).append('#').append(prompt.sha256());
        }
        this.fingerprint = ContextText.sha256Hex(tags.toString());
    }

    /** 模板加载结果（baseDirectory 为 null 表示来自随包内置 classpath 模板）。 */
    private record Loaded(Path baseDirectory, String version, Map<String, PromptVersion> templates) {
    }

    private static String normalizeVersion(String version) {
        return version == null || version.isBlank() ? DEFAULT_VERSION : version.trim();
    }

    private static Loaded loadFromDirectory(Path baseDirectory, String version) {
        Path abs = Objects.requireNonNull(baseDirectory, "baseDirectory").toAbsolutePath().normalize();
        String ver = normalizeVersion(version);
        return new Loaded(abs, ver, load(abs, ver));
    }

    /**
     * Spring Bean 路径：显式指定目录（系统属性/环境变量/绝对路径配置）不存在 → fail-fast；
     * 未显式指定且逐级向上都找不到 → 回退随包 classpath 模板（找不到才 fail-fast）。
     * 文件系统目录命中后，模板哈希/字段校验失败仍 fail-fast（不吞完整性错误）。
     */
    private static Loaded loadForProperties(ContextProperties properties) {
        String version = normalizeVersion(properties == null ? null : properties.getPromptsVersion());
        boolean explicit = isNotBlank(System.getProperty(PATH_PROPERTY)) || isNotBlank(System.getenv(PATH_ENV));
        Path dir = null;
        IllegalStateException notFound = null;
        try {
            dir = resolveDefaultDirectory(properties);
        } catch (IllegalStateException error) {
            if (explicit) {
                throw error;
            }
            notFound = error;
        }
        if (dir != null) {
            return new Loaded(dir, version, load(dir, version));
        }
        Map<String, PromptVersion> bundled = loadFromClasspath(version);
        if (bundled == null) {
            throw notFound;
        }
        log.warn("[StudioPrompts] 文件系统未找到提示词目录，使用随包内置 classpath 模板 {}{}（原因：{}）",
                CLASSPATH_PREFIX, version, notFound == null ? "" : notFound.getMessage());
        return new Loaded(null, version, bundled);
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }

    /** 解析默认提示词根目录（系统属性 → 环境变量 → 配置 promptsDir/向上查找）。 */
    public static Path resolveDefaultDirectory(ContextProperties properties) {
        String property = System.getProperty(PATH_PROPERTY);
        String env = System.getenv(PATH_ENV);
        String relative = properties == null || properties.getPromptsDir() == null || properties.getPromptsDir().isBlank()
                ? DEFAULT_PROMPTS_DIR : properties.getPromptsDir().trim();
        return resolveDirectory(property, env, relative, Paths.get("").toAbsolutePath());
    }

    static Path resolveDirectory(String configuredProperty, String configuredEnv, String configuredDir, Path startDir) {
        Path base = startDir == null ? Paths.get("").toAbsolutePath() : startDir.toAbsolutePath().normalize();
        String explicit = null;
        String source = null;
        if (configuredProperty != null && !configuredProperty.isBlank()) {
            explicit = configuredProperty.trim();
            source = "系统属性 " + PATH_PROPERTY;
        } else if (configuredEnv != null && !configuredEnv.isBlank()) {
            explicit = configuredEnv.trim();
            source = "环境变量 " + PATH_ENV;
        }
        if (explicit != null) {
            Path path = Paths.get(explicit);
            Path absolute = path.isAbsolute() ? path.normalize() : base.resolve(path).normalize();
            if (!Files.isDirectory(absolute)) {
                throw new IllegalStateException("提示词根目录不存在（" + source + "）: " + absolute);
            }
            return absolute;
        }
        String dir = configuredDir == null || configuredDir.isBlank() ? DEFAULT_PROMPTS_DIR : configuredDir.trim();
        Path configuredPath = Paths.get(dir);
        if (configuredPath.isAbsolute()) {
            Path absolute = configuredPath.normalize();
            if (!Files.isDirectory(absolute)) {
                throw new IllegalStateException("提示词根目录不存在: " + absolute);
            }
            return absolute;
        }
        List<Path> attempted = new ArrayList<>();
        Path cursor = base;
        while (cursor != null) {
            Path candidate = cursor.resolve(dir).normalize();
            attempted.add(candidate);
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            cursor = cursor.getParent();
        }
        throw new IllegalStateException("未找到提示词根目录 " + dir + "；已从 " + base + " 逐级向上尝试: "
                + attempted + "；可通过 -D" + PATH_PROPERTY + "=<dir> 或环境变量 " + PATH_ENV + " 指定");
    }

    private static Map<String, PromptVersion> load(Path baseDirectory, String version) {
        Path versionDir = baseDirectory.resolve(version).normalize();
        if (!Files.isDirectory(versionDir)) {
            throw new IllegalStateException("提示词版本目录不存在: " + versionDir);
        }
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(versionDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(files::add);
        } catch (IOException e) {
            throw new IllegalStateException("读取提示词版本目录失败: " + versionDir + ": " + e.getMessage(), e);
        }
        if (files.isEmpty()) {
            throw new IllegalStateException("提示词版本目录为空（无 *.json 模板）: " + versionDir);
        }
        Map<String, PromptVersion> map = new TreeMap<>();
        for (Path file : files) {
            try {
                parseTemplate(file.toString(), Files.readAllBytes(file), version, map);
            } catch (IOException e) {
                throw new IllegalStateException("读取提示词模板失败: " + file + ": " + e.getMessage(), e);
            }
        }
        return map;
    }

    /**
     * 20261227-chenweihua 集成：加载随包内置的 classpath 模板（部署目录不含 spec/ 时的启动兜底）。
     * 与文件系统路径共用同一套字段/版本/sha256 完整性校验；无任何资源时返回 null。
     */
    static Map<String, PromptVersion> loadFromClasspath(String version) {
        String ver = normalizeVersion(version);
        String location = CLASSPATH_PREFIX + ver + "/*.json";
        try {
            ResourcePatternResolver resolver = new PathMatchingResourcePatternResolver(
                    PromptVersionRegistry.class.getClassLoader());
            Resource[] resources = resolver.getResources(location);
            if (resources == null || resources.length == 0) {
                return null;
            }
            Arrays.sort(resources, Comparator.comparing(resource -> String.valueOf(resource.getFilename())));
            Map<String, PromptVersion> map = new TreeMap<>();
            for (Resource resource : resources) {
                if (resource == null || !resource.isReadable()) {
                    continue;
                }
                try (InputStream in = resource.getInputStream()) {
                    parseTemplate(String.valueOf(resource.getURL()), in.readAllBytes(), ver, map);
                }
            }
            return map.isEmpty() ? null : map;
        } catch (IOException e) {
            throw new IllegalStateException("读取 classpath 提示词模板失败（" + location + "）: " + e.getMessage(), e);
        }
    }

    private static void parseTemplate(String source, byte[] bytes, String version, Map<String, PromptVersion> map) {
        JsonNode root;
        try {
            root = MAPPER.readTree(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("提示词模板 JSON 解析失败: " + source + ": " + e.getMessage(), e);
        }
        if (root == null || !root.isObject()) {
            throw new IllegalStateException("提示词模板根节点必须是 JSON 对象: " + source);
        }
        String id = requireText(root, "id", source);
        String declaredVersion = requireText(root, "version", source);
        String template = requireText(root, "template", source);
        String declaredSha = requireText(root, "sha256", source);
        String description = root.path("description").asText("");
        if (!version.equals(declaredVersion)) {
            throw new IllegalStateException("提示词模板 version 与版本目录不一致: " + source
                    + " 声明=" + declaredVersion + " 目录=" + version);
        }
        String actualSha = ContextText.sha256Hex(template);
        if (!actualSha.equalsIgnoreCase(declaredSha.trim())) {
            throw new IllegalStateException("提示词模板 sha256 校验失败: " + source
                    + " 声明=" + declaredSha + " 实际=" + actualSha + "（模板已变更请更新 sha256 或升级版本）");
        }
        if (map.containsKey(id)) {
            throw new IllegalStateException("提示词模板 id 重复: " + id + "（" + source + "）");
        }
        map.put(id, new PromptVersion(id, declaredVersion, actualSha, description, template));
    }

    private static String requireText(JsonNode root, String field, String source) {
        JsonNode node = root.get(field);
        String text = node == null || node.isNull() ? "" : node.asText("").trim();
        if (text.isEmpty()) {
            throw new IllegalStateException("提示词模板缺字段或为空: " + field + "（" + source + "）");
        }
        return text;
    }

    public String version() {
        return version;
    }

    public Path baseDirectory() {
        return baseDirectory;
    }

    /** 按 id 升序返回全部模板（只读）。 */
    public List<PromptVersion> all() {
        return List.copyOf(byId.values());
    }

    public int size() {
        return byId.size();
    }

    public Optional<PromptVersion> find(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id));
    }

    public PromptVersion require(String id) {
        return find(id).orElseThrow(() -> new IllegalStateException("未登记的提示词模板 id: " + id));
    }

    /** 占位符渲染：把 {{key}} 替换为 vars 中的值（未提供的占位符保持原样，便于发现缺参）。 */
    public String render(String id, Map<String, String> vars) {
        PromptVersion prompt = require(id);
        String rendered = prompt.template();
        if (vars != null) {
            for (Map.Entry<String, String> entry : vars.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                rendered = rendered.replace("{{" + entry.getKey() + "}}",
                        entry.getValue() == null ? "" : entry.getValue());
            }
        }
        return rendered;
    }

    /** 全部模板集合指纹（SHA-256，模板新增/篡改/改名均会变化）。 */
    public String fingerprint() {
        return fingerprint;
    }

    /** 可追溯版本标签：版本@指纹前12位（用于日志/摘要/缓存 key，不落全文）。 */
    public String revisionTag() {
        return version + "@" + fingerprint.substring(0, 12);
    }
}
