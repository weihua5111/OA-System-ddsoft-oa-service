package org.flowengine.studio.application.ai.generation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12：编译校验通过后的页面数据/事件产物（普通 Map/List 形态），
 * 用于草稿预览、目标草稿与 SSE 投影，不暴露 Jackson 节点给草稿服务。
 */
public record GeneratedPageData(
        List<Map<String, Object>> dataSources,
        List<Map<String, Object>> variables,
        List<Map<String, Object>> events,
        Map<String, NodeExtras> nodeExtras
) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static final GeneratedPageData EMPTY =
            new GeneratedPageData(List.of(), List.of(), List.of(), Map.of());

    /** 节点级编译产物：props.validation / condition / repeat / events。 */
    public record NodeExtras(
            Map<String, Object> validation,
            Map<String, Object> condition,
            Map<String, Object> repeat,
            List<Map<String, Object>> events
    ) {
        public boolean hasAny() {
            return validation != null || condition != null || repeat != null
                    || (events != null && !events.isEmpty());
        }
    }

    public GeneratedPageData {
        dataSources = unmodifiableList(dataSources);
        variables = unmodifiableList(variables);
        events = unmodifiableList(events);
        nodeExtras = nodeExtras == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(nodeExtras));
    }

    public boolean isEmpty() {
        return dataSources.isEmpty() && variables.isEmpty() && events.isEmpty() && nodeExtras.isEmpty();
    }

    /** 从编译后的 UI Document v2（或 v1 兼容候选文档）提取数据/事件产物。 */
    public static GeneratedPageData fromCompiledDocument(JsonNode document) {
        if (document == null || !document.isObject()) {
            return EMPTY;
        }
        List<Map<String, Object>> dataSources = toMapList(document.get("dataSources"));
        List<Map<String, Object>> variables = toMapList(document.get("variables"));
        List<Map<String, Object>> events = toMapList(document.get("events"));
        Map<String, NodeExtras> extras = new LinkedHashMap<>();
        JsonNode nodes = document.get("nodes");
        if (nodes != null && nodes.isArray()) {
            for (JsonNode node : nodes) {
                if (node == null || !node.isObject()) {
                    continue;
                }
                String id = node.path("id").isTextual() ? node.path("id").textValue() : null;
                if (id == null || id.isBlank()) {
                    continue;
                }
                Map<String, Object> validation = node.path("props").path("validation").isObject()
                        ? toMap(node.path("props").path("validation")) : null;
                Map<String, Object> condition = node.path("condition").isObject()
                        ? toMap(node.path("condition")) : null;
                Map<String, Object> repeat = node.path("repeat").isObject()
                        ? toMap(node.path("repeat")) : null;
                List<Map<String, Object>> nodeEvents = node.path("events").isArray()
                        && !node.path("events").isEmpty()
                        ? toMapList(node.path("events")) : null;
                NodeExtras nodeExtras = new NodeExtras(validation, condition, repeat, nodeEvents);
                if (nodeExtras.hasAny()) {
                    extras.put(id, nodeExtras);
                }
            }
        }
        return new GeneratedPageData(dataSources, variables, events, extras);
    }

    private static List<Map<String, Object>> unmodifiableList(List<Map<String, Object>> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return Collections.unmodifiableList(new ArrayList<>(raw));
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> toMapList(JsonNode array) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (array == null || !array.isArray()) {
            return out;
        }
        for (JsonNode item : array) {
            if (item != null && item.isObject()) {
                out.add(MAPPER.convertValue(item, LinkedHashMap.class));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> toMap(JsonNode node) {
        if (node == null || !node.isObject()) {
            return null;
        }
        return MAPPER.convertValue(node, LinkedHashMap.class);
    }

    /** 拼接含节点级扩展的完整文档（供严格校验/草稿使用）。 */
    public static ObjectNode applyNodeExtras(ObjectNode canvasNode, NodeExtras extras) {
        if (canvasNode == null || extras == null || !extras.hasAny()) {
            return canvasNode;
        }
        if (extras.validation() != null) {
            JsonNode props = canvasNode.get("props");
            ObjectNode propsObject = props instanceof ObjectNode obj ? obj : canvasNode.putObject("props");
            propsObject.set("validation", MAPPER.valueToTree(extras.validation()));
        }
        if (extras.condition() != null) {
            canvasNode.set("condition", MAPPER.valueToTree(extras.condition()));
        }
        if (extras.repeat() != null) {
            canvasNode.set("repeat", MAPPER.valueToTree(extras.repeat()));
        }
        if (extras.events() != null && !extras.events().isEmpty()) {
            canvasNode.set("events", MAPPER.valueToTree(extras.events()));
        }
        return canvasNode;
    }
}
