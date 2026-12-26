package org.flowengine.workai.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 能力调用 → Ontology 对象定位器（供 D1-02 Context Envelope 接线使用）。
 *
 * <p>数据来源是机器可读契约 {@code spec/mapping/action-capability.json} 与
 * {@code spec/ontology/*.json}：能力码先映射为 Action，再由 Ontology 的 actions
 * 反查 object_type；objectId 从调用参数中的 id 型字段按表名/对象名相关性择优提取。
 * 解析不到（规划态契约、创建类能力无对象 ID、存在歧义）时返回 {@code null}，
 * 由调用方显式降级，绝不猜测对象。
 */
@Component
public class AiContextTargetResolver {

    private static final Logger log = LoggerFactory.getLogger(AiContextTargetResolver.class);

    private static final long TTL_MS = 60_000L;
    private static final List<Path> ROOTS = List.of(Path.of(""), Path.of("../"), Path.of("../../"));

    public record Target(String objectType, long objectId) {
    }

    private record Ontology(String objectType, String table, String primaryKey, Set<String> actions) {
    }

    private final ObjectMapper objectMapper = new ObjectMapper();
    private volatile Map<String, String> capabilityToAction = Map.of();
    private volatile List<Ontology> ontologies = List.of();
    private volatile long loadedAt = 0L;

    /** 解析能力调用指向的 Ontology 对象；无法定位返回 null。 */
    public Target resolve(String capabilityCode, Map<String, Object> args) {
        if (capabilityCode == null || capabilityCode.isBlank() || args == null || args.isEmpty()) {
            return null;
        }
        reloadIfNeeded();
        String action = capabilityToAction.getOrDefault(capabilityCode, capabilityCode);
        for (Ontology ontology : ontologies) {
            if (!ontology.actions().contains(action)) {
                continue;
            }
            Long id = extractId(ontology, args);
            if (id != null) {
                return new Target(ontology.objectType(), id);
            }
        }
        return null;
    }

    private void reloadIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - loadedAt < TTL_MS && !ontologies.isEmpty()) {
            return;
        }
        synchronized (this) {
            if (now - loadedAt < TTL_MS && !ontologies.isEmpty()) {
                return;
            }
            Map<String, String> mapping = loadMapping();
            List<Ontology> loaded = loadOntologies();
            if (!mapping.isEmpty()) {
                capabilityToAction = mapping;
            }
            if (!loaded.isEmpty()) {
                ontologies = loaded;
            }
            loadedAt = now;
        }
    }

    private Map<String, String> loadMapping() {
        Path file = locate("spec/mapping/action-capability.json");
        if (file == null) {
            log.warn("[上下文定位] 未找到 spec/mapping/action-capability.json，能力码将按自身作为 Action 匹配");
            return Map.of();
        }
        try {
            JsonNode mappings = objectMapper.readTree(file.toFile()).get("mappings");
            if (mappings == null || !mappings.isArray()) {
                return Map.of();
            }
            Map<String, String> out = new LinkedHashMap<>();
            for (JsonNode node : mappings) {
                JsonNode action = node.get("action");
                JsonNode capability = node.get("capability_code");
                if (action != null && capability != null && !action.asText().isBlank()
                        && !capability.asText().isBlank()) {
                    out.put(capability.asText(), action.asText());
                }
            }
            return out;
        } catch (Exception e) {
            log.warn("[上下文定位] 读取映射表失败 {}：{}", file, e.getMessage());
            return Map.of();
        }
    }

    private List<Ontology> loadOntologies() {
        Path dir = locateDir("spec/ontology");
        if (dir == null) {
            log.warn("[上下文定位] 未找到 spec/ontology 目录，上下文信封将降级");
            return List.of();
        }
        List<Ontology> out = new ArrayList<>();
        try (Stream<Path> paths = Files.list(dir)) {
            for (Path p : paths.filter(x -> x.toString().endsWith(".json")).toList()) {
                try {
                    JsonNode data = objectMapper.readTree(p.toFile());
                    String objectType = data.path("object_type").asText("");
                    if (objectType.isBlank()) {
                        continue;
                    }
                    Set<String> actions = new LinkedHashSet<>();
                    JsonNode acts = data.get("actions");
                    if (acts != null && acts.isArray()) {
                        for (JsonNode a : acts) {
                            if (!a.asText().isBlank()) {
                                actions.add(a.asText());
                            }
                        }
                    }
                    out.add(new Ontology(objectType, data.path("table").asText(""),
                            data.path("primary_key").asText("id"), actions));
                } catch (Exception ignored) {
                    // 非法 manifest 由 spec-lint 报告
                }
            }
        } catch (Exception e) {
            log.warn("[上下文定位] 读取 spec/ontology 失败：{}", e.getMessage());
        }
        return out;
    }

    private Long extractId(Ontology ontology, Map<String, Object> args) {
        String table = ontology.table() == null ? "" : ontology.table().toLowerCase(Locale.ROOT);
        String type = ontology.objectType() == null ? "" : ontology.objectType().toLowerCase(Locale.ROOT);
        String pk = ontology.primaryKey() == null ? "id" : ontology.primaryKey().toLowerCase(Locale.ROOT);
        int bestScore = -1;
        Long bestId = null;
        boolean tie = false;
        for (Map.Entry<String, Object> e : args.entrySet()) {
            Long id = asLong(e.getValue());
            if (id == null || id <= 0) {
                continue;
            }
            String lower = e.getKey().toLowerCase(Locale.ROOT);
            boolean idKey = lower.equals(pk) || lower.endsWith("id") || lower.endsWith("_id");
            if (!idKey) {
                continue;
            }
            String base = lower.endsWith("_id") ? lower.substring(0, lower.length() - 3)
                    : lower.endsWith("id") ? lower.substring(0, lower.length() - 2) : lower;
            int score = 1;
            if (lower.equals(pk)) {
                score += 100;
            }
            if (!base.isEmpty() && !table.isEmpty() && table.contains(base)) {
                score += 50;
            }
            if (!base.isEmpty() && type.contains(base)) {
                score += 40;
            }
            if (score > bestScore) {
                bestScore = score;
                bestId = id;
                tie = false;
            } else if (score == bestScore && !id.equals(bestId)) {
                tie = true;
            }
        }
        return tie ? null : bestId;
    }

    private Path locate(String relative) {
        for (Path root : ROOTS) {
            Path candidate = root.resolve(relative).normalize();
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private Path locateDir(String relative) {
        for (Path root : ROOTS) {
            Path candidate = root.resolve(relative).normalize();
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty() || !s.matches("\\d{1,19}")) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (Exception e) {
            return null;
        }
    }
}
