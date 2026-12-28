package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Catalog 快照中的 {@code ai.examples} 只读索引（按 type 小写索引到紧凑 JSON 摘要）。
 * <p>
 * 既有 {@code StudioCatalog}/{@code CatalogComponent} 不解析 examples，本类只读同一份
 * {@code spec/studio/catalog/v1/catalog.json} 补齐「命中详情」所需示例摘要；加载失败/字段缺失时优雅降级为空集，
 * 不影响 Catalog 索引与详情主体输出。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class CatalogExamples {

    /** 单条示例摘要最大字符数。 */
    public static final int MAX_EXAMPLE_CHARS = 240;
    private static final int MAX_STORED_PER_TYPE = 3;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final CatalogExamples EMPTY = new CatalogExamples(Map.of());

    private final Map<String, List<String>> examplesByType;

    private CatalogExamples(Map<String, List<String>> examplesByType) {
        this.examplesByType = examplesByType;
    }

    public static CatalogExamples empty() {
        return EMPTY;
    }

    /** 从默认 Catalog 快照路径加载（任何异常降级为空集）。 */
    public static CatalogExamples loadDefault() {
        try {
            return load(StudioCatalogLoader.resolveDefaultPath());
        } catch (RuntimeException e) {
            return EMPTY;
        }
    }

    /** 从指定 Catalog 快照加载；文件缺失/损坏/缺 examples 字段一律降级为空集，不抛错。 */
    public static CatalogExamples load(Path catalogPath) {
        if (catalogPath == null || !Files.isRegularFile(catalogPath)) {
            return EMPTY;
        }
        try {
            JsonNode root = MAPPER.readTree(Files.readAllBytes(catalogPath));
            JsonNode components = root == null ? null : root.get("components");
            if (components == null || !components.isArray()) {
                return EMPTY;
            }
            Map<String, List<String>> map = new LinkedHashMap<>();
            for (JsonNode component : components) {
                String type = component.path("type").asText("").trim();
                if (type.isEmpty()) {
                    continue;
                }
                JsonNode examples = component.path("ai").path("examples");
                if (!examples.isArray() || examples.isEmpty()) {
                    continue;
                }
                List<String> summaries = new ArrayList<>();
                for (JsonNode example : examples) {
                    if (summaries.size() >= MAX_STORED_PER_TYPE) {
                        break;
                    }
                    String compact = ContextText.compact(MAPPER.writeValueAsString(example));
                    summaries.add(ContextText.clip(compact, MAX_EXAMPLE_CHARS));
                }
                if (!summaries.isEmpty()) {
                    map.put(type.toLowerCase(Locale.ROOT), List.copyOf(summaries));
                }
            }
            return fromMapInternal(map);
        } catch (Exception e) {
            return EMPTY;
        }
    }

    /** 测试/调用方显式提供 type → 示例摘要列表（key 大小写不敏感）。 */
    public static CatalogExamples fromMap(Map<String, List<String>> examples) {
        if (examples == null || examples.isEmpty()) {
            return EMPTY;
        }
        Map<String, List<String>> normalized = new LinkedHashMap<>();
        examples.forEach((type, list) -> {
            if (type == null || type.isBlank() || list == null || list.isEmpty()) {
                return;
            }
            List<String> clipped = new ArrayList<>();
            for (String example : list) {
                if (clipped.size() >= MAX_STORED_PER_TYPE) {
                    break;
                }
                String compact = ContextText.compact(example);
                if (!compact.isEmpty()) {
                    clipped.add(ContextText.clip(compact, MAX_EXAMPLE_CHARS));
                }
            }
            if (!clipped.isEmpty()) {
                normalized.put(type.trim().toLowerCase(Locale.ROOT), List.copyOf(clipped));
            }
        });
        return normalized.isEmpty() ? EMPTY : fromMapInternal(normalized);
    }

    private static CatalogExamples fromMapInternal(Map<String, List<String>> map) {
        return map.isEmpty() ? EMPTY : new CatalogExamples(Collections.unmodifiableMap(new LinkedHashMap<>(map)));
    }

    /** 返回指定 type 的示例摘要（最多 3 条，已裁剪）；无则空列表。 */
    public List<String> examples(String type) {
        if (type == null || type.isBlank()) {
            return List.of();
        }
        return examplesByType.getOrDefault(type.trim().toLowerCase(Locale.ROOT), List.of());
    }

    public int size() {
        return examplesByType.size();
    }
}
