package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 生成节点与页面现有节点的确定性差异计算（replace 语义，与草稿预览 PAGE 模式一致）：
 * id 不存在 → added；id 存在且任一规范化字段不同 → updated；仅现存于旧页面的 id → removed。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public final class GenerationDiffCalculator {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final double EPSILON = 1e-6;

    private GenerationDiffCalculator() {
    }

    public static GenerationDiff diff(List<AiGeneratedNode> generated, String existingPageContent) {
        Map<String, JsonNode> existing = readExistingNodes(existingPageContent);
        List<String> added = new ArrayList<>();
        List<String> updated = new ArrayList<>();
        Set<String> generatedIds = new TreeSet<>();
        for (AiGeneratedNode node : generated == null ? List.<AiGeneratedNode>of() : generated) {
            generatedIds.add(node.id());
            JsonNode old = existing.get(node.id());
            if (old == null) {
                added.add(node.id());
            } else if (!sameNode(node, old)) {
                updated.add(node.id());
            }
        }
        List<String> removed = new ArrayList<>();
        for (String existingId : existing.keySet()) {
            if (!generatedIds.contains(existingId)) {
                removed.add(existingId);
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("added", added.size());
        summary.put("updated", updated.size());
        summary.put("removed", removed.size());
        summary.put("nodeCount", generated == null ? 0 : generated.size());
        summary.put("existingNodeCount", existing.size());
        summary.put("mode", "replace");
        return new GenerationDiff(added, updated, removed, summary);
    }

    private static Map<String, JsonNode> readExistingNodes(String content) {
        Map<String, JsonNode> map = new LinkedHashMap<>();
        if (content == null || content.isBlank()) {
            return map;
        }
        try {
            JsonNode root = MAPPER.readTree(content);
            JsonNode nodes = root.path("nodes");
            if (nodes.isArray()) {
                for (JsonNode node : nodes) {
                    String id = node.path("id").asText("");
                    if (!id.isBlank()) {
                        map.putIfAbsent(id, node);
                    }
                }
            }
        } catch (Exception ignored) {
            // 既有页面内容不可解析时按空基线对比（新增全部节点），不阻断生成
        }
        return map;
    }

    private static boolean sameNode(AiGeneratedNode node, JsonNode old) {
        if (!node.type().equals(old.path("type").asText(""))) {
            return false;
        }
        if (!node.name().equals(old.path("name").asText(""))) {
            return false;
        }
        if (!same(parentId(old), node.parentId() == null || node.parentId().isBlank() ? null : node.parentId())) {
            return false;
        }
        if (!close(node.left(), old.path("left").asDouble(Double.NaN))
                || !close(node.top(), old.path("top").asDouble(Double.NaN))
                || !close(node.width(), old.path("width").asDouble(Double.NaN))
                || !close(node.height(), old.path("height").asDouble(Double.NaN))
                || !close(node.rotate(), old.path("rotate").asDouble(0d))) {
            return false;
        }
        return mapsEqual(node.style(), old.path("style")) && mapsEqual(node.props(), old.path("props"));
    }

    private static String parentId(JsonNode old) {
        JsonNode parent = old.path("parentId");
        if (parent.isMissingNode() || parent.isNull()) {
            return null;
        }
        String text = parent.asText("");
        return text.isBlank() ? null : text;
    }

    private static boolean same(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static boolean close(double a, double b) {
        return Double.isFinite(a) && Double.isFinite(b) && Math.abs(a - b) <= EPSILON;
    }

    private static boolean mapsEqual(Map<String, Object> generated, JsonNode existing) {
        Map<String, Object> old = existing == null || existing.isMissingNode() || existing.isNull()
                ? Map.of()
                : existing.isObject() ? MAPPER.convertValue(existing, LinkedHashMap.class) : null;
        if (old == null) {
            return false;
        }
        return canonical(generated == null ? Map.of() : generated).equals(canonical(old));
    }

    /** 递归把数值统一成 double，避免 16 与 16.0 的 JSON 表示差异造成误报。 */
    private static Object canonical(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((k, v) -> out.put(String.valueOf(k), canonical(v)));
            return out;
        }
        if (value instanceof Iterable<?> iterable) {
            List<Object> out = new ArrayList<>();
            for (Object item : iterable) {
                out.add(canonical(item));
            }
            return out;
        }
        return value;
    }
}
