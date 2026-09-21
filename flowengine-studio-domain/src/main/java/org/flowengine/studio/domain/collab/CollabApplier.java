package org.flowengine.studio.domain.collab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * 把一条操作应用到内存页。不重算布局。同字段以后到的操作为准。
 * 20260920-chenweihua / 20260921 cells 收成矩形字符串矩阵
 */
public final class CollabApplier {

    private static final Set<String> TOP_FIELDS = Set.of(
            "left", "top", "width", "height", "rotate", "name", "zIndex",
            "locked", "hidden", "opacity", "radius", "groupId", "parentId",
            "sizeH", "sizeV", "absolute", "layoutOrder"
    );

    private CollabApplier() {
    }

    /** @return ok / noop / reject */
    public static String apply(Map<String, ObjectNode> pages, JsonNode op) {
        if (op == null || !op.hasNonNull("kind")) {
            return "reject";
        }
        String kind = op.get("kind").asText();
        JsonNode payload = op.get("payload");
        if (payload == null || !payload.isObject()) {
            return "reject";
        }
        if ("page.delete".equals(kind)) {
            String id = text(payload, "id");
            if (id.isEmpty() || pages.remove(id) == null) {
                return "noop";
            }
            return "ok";
        }
        if ("page.upsert".equals(kind)) {
            JsonNode raw = payload.get("page");
            if (raw == null || !raw.isObject() || !raw.hasNonNull("id")) {
                return "reject";
            }
            String id = raw.get("id").asText();
            if (pages.containsKey(id)) {
                return "noop";
            }
            ObjectNode page = raw.deepCopy();
            if (!page.has("components")) {
                page.putArray("components");
            }
            sealComponentList((ArrayNode) page.get("components"));
            if (!page.has("comments")) {
                page.putArray("comments");
            }
            if (!page.has("guides")) {
                page.putArray("guides");
            }
            pages.put(id, page);
            return "ok";
        }
        String pageId = text(op, "pageId");
        ObjectNode page = pages.get(pageId);
        if (page == null) {
            return "reject";
        }
        return switch (kind) {
            case "page.patch" -> patchPage(page, payload.get("fields"));
            case "node.delete" -> deleteNodes(page, payload.get("ids"));
            case "node.upsert" -> upsertNode(page, payload.get("node"));
            case "node.patch" -> patchNode(page, payload);
            case "comment.delete" -> deleteComment(page, text(payload, "id"));
            case "comment.upsert" -> upsertComment(page, payload.get("pin"));
            default -> "reject";
        };
    }

    private static String patchPage(ObjectNode page, JsonNode fields) {
        if (fields == null || !fields.isObject()) {
            return "reject";
        }
        if (fields.hasNonNull("name")) {
            page.put("name", fields.get("name").asText());
        }
        if (fields.has("background")) {
            page.set("background", fields.get("background"));
        }
        if (fields.has("guides") && fields.get("guides").isArray()) {
            page.set("guides", fields.get("guides"));
        }
        if (fields.has("components") && fields.get("components").isArray()) {
            ArrayNode components = (ArrayNode) fields.get("components").deepCopy();
            sealComponentList(components);
            page.set("components", components);
        }
        if (fields.has("comments") && fields.get("comments").isArray()) {
            page.set("comments", fields.get("comments"));
        }
        return "ok";
    }

    private static String deleteNodes(ObjectNode page, JsonNode ids) {
        if (ids == null || !ids.isArray()) {
            return "noop";
        }
        ArrayNode components = components(page);
        ArrayNode next = JsonNodeFactory.instance.arrayNode();
        int kept = 0;
        for (JsonNode node : components) {
            if (idsHas(ids, node.path("id").asText())) {
                continue;
            }
            next.add(node);
            kept += 1;
        }
        if (kept == components.size()) {
            return "noop";
        }
        page.set("components", next);
        return "ok";
    }

    private static String upsertNode(ObjectNode page, JsonNode node) {
        if (node == null || !node.isObject() || !node.hasNonNull("id")) {
            return "reject";
        }
        ArrayNode components = components(page);
        String id = node.get("id").asText();
        for (JsonNode item : components) {
            if (id.equals(item.path("id").asText())) {
                return "noop";
            }
        }
        ObjectNode copy = (ObjectNode) node.deepCopy();
        sealNodeCells(copy);
        components.add(copy);
        return "ok";
    }

    private static String patchNode(ObjectNode page, JsonNode payload) {
        String id = text(payload, "id");
        JsonNode fields = payload.get("fields");
        if (id.isEmpty() || fields == null || !fields.isObject()) {
            return "reject";
        }
        ObjectNode node = findNode(components(page), id);
        if (node == null) {
            return "reject";
        }
        Iterator<String> names = fields.fieldNames();
        while (names.hasNext()) {
            String key = names.next();
            JsonNode value = fields.get(key);
            if ("cells".equals(key)) {
                ArrayNode cells = sanitizeCells(value);
                if (cells != null && !cells.equals(node.get("cells"))) {
                    node.set("cells", cells);
                }
                continue;
            }
            if ("style".equals(key) || "props".equals(key) || "autoLayout".equals(key) || "constraints".equals(key)) {
                ObjectNode prev = node.has(key) && node.get(key).isObject()
                        ? (ObjectNode) node.get(key)
                        : node.putObject(key);
                if (value != null && value.isObject()) {
                    value.fields().forEachRemaining(entry -> prev.set(entry.getKey(), entry.getValue()));
                }
                continue;
            }
            if (!TOP_FIELDS.contains(key)) {
                continue;
            }
            node.set(key, value);
        }
        return "ok";
    }

    private static String deleteComment(ObjectNode page, String id) {
        if (id.isEmpty() || !page.has("comments") || !page.get("comments").isArray()) {
            return "noop";
        }
        ArrayNode comments = (ArrayNode) page.get("comments");
        ArrayNode next = JsonNodeFactory.instance.arrayNode();
        for (JsonNode pin : comments) {
            String pinId = pin.path("id").asText();
            String parentId = pin.path("parentId").asText();
            if (id.equals(pinId) || id.equals(parentId)) {
                continue;
            }
            next.add(pin);
        }
        if (next.size() == comments.size()) {
            return "noop";
        }
        page.set("comments", next);
        return "ok";
    }

    private static String upsertComment(ObjectNode page, JsonNode pin) {
        if (pin == null || !pin.isObject() || !pin.hasNonNull("id")) {
            return "reject";
        }
        if (!page.has("comments") || !page.get("comments").isArray()) {
            page.putArray("comments");
        }
        ArrayNode comments = (ArrayNode) page.get("comments");
        String id = pin.get("id").asText();
        for (int i = 0; i < comments.size(); i += 1) {
            if (id.equals(comments.get(i).path("id").asText())) {
                comments.set(i, pin);
                return "ok";
            }
        }
        comments.add(pin);
        return "ok";
    }

    private static ArrayNode components(ObjectNode page) {
        if (!page.has("components") || !page.get("components").isArray()) {
            return page.putArray("components");
        }
        return (ArrayNode) page.get("components");
    }

    private static ObjectNode findNode(ArrayNode components, String id) {
        for (JsonNode node : components) {
            if (id.equals(node.path("id").asText()) && node.isObject()) {
                return (ObjectNode) node;
            }
        }
        return null;
    }

    private static boolean idsHas(JsonNode ids, String id) {
        for (JsonNode item : ids) {
            if (id.equals(item.asText())) {
                return true;
            }
        }
        return false;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText();
    }

    /** 与前端 normalizeCells 同一形状：矩形、最多 30×20、空表回默认 4×4。20260921-chenweihua */
    private static void sealComponentList(ArrayNode components) {
        for (JsonNode item : components) {
            if (item instanceof ObjectNode node) {
                sealNodeCells(node);
            }
        }
    }

    private static void sealNodeCells(ObjectNode node) {
        JsonNode raw = node.get("cells");
        if (raw == null || !raw.isArray()) {
            return;
        }
        ArrayNode cells = sanitizeCells(raw);
        if (cells != null && !cells.equals(raw)) {
            node.set("cells", cells);
        }
    }

    private static ArrayNode sanitizeCells(JsonNode value) {
        if (value == null || !value.isArray()) {
            return null;
        }
        ArrayNode source = (ArrayNode) value;
        if (source.isEmpty()) {
            return defaultTableCells();
        }
        int rows = Math.min(source.size(), 30);
        int cols = 1;
        for (int r = 0; r < rows; r += 1) {
            JsonNode row = source.get(r);
            if (row != null && row.isArray()) {
                cols = Math.max(cols, row.size());
            }
        }
        cols = Math.min(Math.max(cols, 1), 20);
        ArrayNode out = JsonNodeFactory.instance.arrayNode();
        for (int r = 0; r < rows; r += 1) {
            JsonNode row = source.get(r);
            ArrayNode line = out.addArray();
            for (int c = 0; c < cols; c += 1) {
                line.add(cellText(row, c));
            }
        }
        return out;
    }

    private static ArrayNode defaultTableCells() {
        ArrayNode out = JsonNodeFactory.instance.arrayNode();
        for (int r = 0; r < 4; r += 1) {
            ArrayNode line = out.addArray();
            for (int c = 0; c < 4; c += 1) {
                line.add(r == 0 ? "表头 " + (c + 1) : "");
            }
        }
        return out;
    }

    /** 与前端 String(cell) 一致：数字和布尔转文本，对象写成 [object Object]，数组按逗号拼接。 */
    private static String cellText(JsonNode row, int col) {
        if (row == null || !row.isArray() || col >= row.size()) {
            return "";
        }
        return jsString(row.get(col));
    }

    private static String jsString(JsonNode cell) {
        if (cell == null || cell.isNull()) {
            return "";
        }
        if (cell.isTextual() || cell.isNumber() || cell.isBoolean()) {
            return cell.asText();
        }
        if (cell.isArray()) {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < cell.size(); i += 1) {
                if (i > 0) {
                    text.append(',');
                }
                JsonNode item = cell.get(i);
                if (item == null || item.isNull()) {
                    continue;
                }
                text.append(jsString(item));
            }
            return text.toString();
        }
        return "[object Object]";
    }
}
