package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 编译 + 校验结果：通过时携带归一化节点与编译后的 UI Document v2。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public record GenerationValidationOutcome(
        boolean ok,
        List<GenerationValidationIssue> issues,
        List<AiGeneratedNode> normalizedNodes,
        JsonNode compiledDocument
) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public GenerationValidationOutcome {
        issues = issues == null ? List.of() : List.copyOf(issues);
        normalizedNodes = normalizedNodes == null ? List.of() : List.copyOf(normalizedNodes);
    }

    public static GenerationValidationOutcome success(List<AiGeneratedNode> normalizedNodes, JsonNode compiledDocument) {
        return new GenerationValidationOutcome(true, List.of(), normalizedNodes, compiledDocument);
    }

    public static GenerationValidationOutcome failed(List<GenerationValidationIssue> issues,
                                                     List<AiGeneratedNode> normalizedNodes,
                                                     JsonNode compiledDocument) {
        return new GenerationValidationOutcome(false, issues, normalizedNodes, compiledDocument);
    }

    /** section 事件载荷：编译后文档中的已归一化合法节点（无编译文档时退回归一化节点转换结果）。 */
    public List<Map<String, Object>> compiledNodePayloads() {
        List<Map<String, Object>> out = new ArrayList<>();
        if (compiledDocument != null) {
            JsonNode nodes = compiledDocument.path("nodes");
            if (nodes.isArray()) {
                for (JsonNode node : nodes) {
                    out.add(toMap(node));
                }
                return out;
            }
        }
        for (AiGeneratedNode node : normalizedNodes) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", node.id());
            map.put("type", node.type());
            map.put("parentId", node.parentId());
            map.put("name", node.name());
            map.put("left", node.left());
            map.put("top", node.top());
            map.put("width", node.width());
            map.put("height", node.height());
            map.put("rotate", node.rotate());
            map.put("style", node.style());
            map.put("props", node.props());
            out.add(map);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(JsonNode node) {
        return MAPPER.convertValue(node, LinkedHashMap.class);
    }
}
