package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.studio.application.ai.catalog.CatalogComponent;
import org.flowengine.studio.application.ai.catalog.CatalogCounts;
import org.flowengine.studio.application.ai.catalog.CatalogPropSchema;
import org.flowengine.studio.application.ai.catalog.StudioCatalog;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** STUDIO-AI-11 校验/修复/降级单测共用构造工具（不打网络、不依赖真实模型）。 */
final class StudioAiValidationTestSupport {

    static final ObjectMapper MAPPER = new ObjectMapper();
    static final StudioCatalog REAL_CATALOG = StudioCatalogLoader.shared();

    private StudioAiValidationTestSupport() {
    }

    static StudioAiOutputValidator validator() {
        return validator(StudioAiValidationLimits.defaults(), new InMemoryStudioAiValidationMetrics());
    }

    static StudioAiOutputValidator validator(StudioAiValidationLimits limits) {
        return validator(limits, new InMemoryStudioAiValidationMetrics());
    }

    static StudioAiOutputValidator validator(StudioAiValidationLimits limits, StudioAiValidationMetrics metrics) {
        return new StudioAiOutputValidator(REAL_CATALOG, limits, metrics);
    }

    static ObjectNode doc(ObjectNode... nodes) {
        ObjectNode root = MAPPER.createObjectNode();
        root.put("schemaVersion", "2.0");
        ArrayNode array = root.putArray("nodes");
        for (ObjectNode node : nodes) {
            array.add(node);
        }
        return root;
    }

    static ObjectNode node(String id, String type, double left, double top, double width, double height) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("id", id);
        node.put("type", type);
        node.putNull("parentId");
        node.put("name", id);
        node.put("left", left);
        node.put("top", top);
        node.put("width", width);
        node.put("height", height);
        node.put("rotate", 0);
        node.putObject("style");
        node.putObject("props");
        return node;
    }

    static ObjectNode childNode(String id, String type, String parentId,
                                double left, double top, double width, double height) {
        ObjectNode node = node(id, type, left, top, width, height);
        node.put("parentId", parentId);
        return node;
    }

    static ObjectNode textNode(String id, String parentId, double left, double top,
                               double width, double height, String text) {
        ObjectNode node = childNode(id, "text", parentId, left, top, width, height);
        ((ObjectNode) node.get("props")).put("text", text);
        return node;
    }

    static ObjectNode validDocument() {
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode text = textNode("txt_1", "frame_root", 16, 16, 200, 40, "订单列表");
        return doc(root, text);
    }

    static ObjectNode validDocumentWith(ObjectNode... extraNodes) {
        ObjectNode root = node("frame_root", "frame", 0, 0, 800, 600);
        ObjectNode text = textNode("txt_1", "frame_root", 16, 16, 200, 40, "订单列表");
        ObjectNode[] all = new ObjectNode[extraNodes.length + 2];
        all[0] = root;
        all[1] = text;
        System.arraycopy(extraNodes, 0, all, 2, extraNodes.length);
        return doc(all);
    }

    /** 合成 Catalog：覆盖 required/enum/全部基础类型（真实 Catalog 无 required=true 字段）。 */
    static StudioCatalog syntheticCatalog() {
        CatalogComponent root = component("demo-root", List.of(), true);
        CatalogPropSchema title = new CatalogPropSchema("title", "string", true, null, null, "标题");
        CatalogPropSchema count = new CatalogPropSchema("count", "number", false, null, null, "数量");
        CatalogPropSchema mode = new CatalogPropSchema("mode", "string", false, null, options("a", "b"), "模式");
        CatalogPropSchema list = new CatalogPropSchema("list", "array", false, null, null, "列表");
        CatalogPropSchema cfg = new CatalogPropSchema("cfg", "object", false, null, null, "配置");
        CatalogPropSchema flag = new CatalogPropSchema("flag", "boolean", false, null, null, "开关");
        CatalogPropSchema color = new CatalogPropSchema("color", "string", false, null, null, "前景色");
        CatalogPropSchema backgroundColor = new CatalogPropSchema("backgroundColor", "string", false, null, null, "背景色");
        CatalogComponent form = component("demo-form",
                List.of(title, count, mode, list, cfg, flag, color, backgroundColor), false);
        return new StudioCatalog("studio.catalog/v1",
                new CatalogCounts(2, 2, 0, Map.of("GENERATABLE", 2), Map.of("demo", 2)),
                List.of(root, form));
    }

    static StudioAiOutputValidator syntheticValidator() {
        return syntheticValidator(StudioAiValidationLimits.defaults());
    }

    static StudioAiOutputValidator syntheticValidator(StudioAiValidationLimits limits) {
        return new StudioAiOutputValidator(syntheticCatalog(), limits, new InMemoryStudioAiValidationMetrics());
    }

    private static CatalogComponent component(String type, List<CatalogPropSchema> props, boolean acceptsChildren) {
        return new CatalogComponent(type, type, "demo", "demo", "测试组件",
                "GENERATABLE", true, 1, 1, props,
                acceptsChildren, List.of(), null, "fixed", List.of("fixed"),
                "type=" + type, "测试");
    }

    private static ArrayNode options(String... values) {
        ArrayNode array = MAPPER.createArrayNode();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    static ObjectNode props(ObjectNode node, Object... keyValues) {
        ObjectNode props = (ObjectNode) node.get("props");
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            props.set((String) keyValues[i], MAPPER.valueToTree(keyValues[i + 1]));
        }
        return node;
    }

    static ObjectNode style(ObjectNode node, String key, String value) {
        ((ObjectNode) node.get("style")).put(key, value);
        return node;
    }

    static ObjectNode autoLayout(ObjectNode node, String mode) {
        ObjectNode layout = node.putObject("autoLayout");
        layout.put("mode", mode);
        return node;
    }

    static Map<String, Object> mapOf(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
