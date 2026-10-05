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
            "sizeH", "sizeV", "absolute", "layoutOrder", "aspectLock", "isMask"
    );

    /** 子对象合并写：前端 setNodeStyle / setNodeProps 等就是按 key 合并，不能整值替换。20260929-chenweihua */
    private static final Set<String> MERGE_FIELDS = Set.of(
            "style", "props", "autoLayout", "constraints", "baselineGrid"
    );

    /** 整值替换写：前端对应 setter 直接整体赋值（null 表示删字段）。20260929-chenweihua */
    private static final Set<String> REPLACE_FIELDS = Set.of(
            "overrides", "events", "bindings", "condition", "repeat", "layoutGrids", "responsive",
            // 元素超链接：整值替换、null 即删字段，与 events 同口径。20261005-chenweihua
            "link"
    );

    /**
     * page.patch 认得的字段。前端 emitCollab('page.patch') 发过的全集，
     * 两边必须一字不差，否则收的一方会漏字段。20260929-chenweihua
     */
    private static final Set<String> PAGE_FIELDS = Set.of(
            "name", "background", "guides", "components", "comments",
            "workspaceBackground", "breakpoints", "activeBreakpointId",
            "events", "variables", "preview"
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
        // 文档级字段（画布底色）：房间只有页，没有文档层，这里不改内存页，
        // 只当"已受理"放行给广播与断线补发；真正落库由发起端的 HTTP 库保存负责，
        // 所以不能在这里 reject —— reject 会让发起端以为没生效、其他端也收不到。20260929-chenweihua
        if ("document.patch".equals(kind)) {
            JsonNode fields = payload.get("fields");
            if (fields == null || !fields.isObject() || !fields.has("background")) {
                return "reject";
            }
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
        // 先整表校验字段名。以前认不得的字段是"跳过然后返回 ok"，
        // 内存页少写了一块，收的一端永远不知道，之后压实还会把它写回库里盖掉新值。20260929-chenweihua
        Iterator<String> names = fields.fieldNames();
        while (names.hasNext()) {
            if (!PAGE_FIELDS.contains(names.next())) {
                return "reject";
            }
        }
        if (fields.hasNonNull("name")) {
            String name = fields.get("name").asText();
            if (!name.isEmpty()) {
                page.put("name", name);
            }
        }
        if (fields.has("background")) {
            page.set("background", fields.get("background"));
        }
        if (fields.has("guides") && fields.get("guides").isArray()) {
            page.set("guides", fields.get("guides").deepCopy());
        }
        if (fields.has("components") && fields.get("components").isArray()) {
            ArrayNode components = (ArrayNode) fields.get("components").deepCopy();
            sealComponentList(components);
            page.set("components", components);
        }
        if (fields.has("comments") && fields.get("comments").isArray()) {
            page.set("comments", fields.get("comments").deepCopy());
        }
        // 以下字段前端用 null 表示"删掉这个键"，这里跟它同一口径。20260929-chenweihua
        if (fields.has("workspaceBackground")) {
            putTextOrRemove(page, "workspaceBackground", fields.get("workspaceBackground"));
        }
        if (fields.has("activeBreakpointId")) {
            putTextOrRemove(page, "activeBreakpointId", fields.get("activeBreakpointId"));
        }
        if (fields.has("breakpoints")) {
            JsonNode value = fields.get("breakpoints");
            if (value.isArray() && !value.isEmpty()) {
                page.set("breakpoints", value.deepCopy());
            } else {
                page.remove("breakpoints");
            }
        }
        if (fields.has("events")) {
            putArrayOrRemove(page, "events", fields.get("events"));
        }
        if (fields.has("variables")) {
            putArrayOrRemove(page, "variables", fields.get("variables"));
        }
        if (fields.has("preview")) {
            JsonNode value = fields.get("preview");
            if (value.isObject()) {
                page.set("preview", value.deepCopy());
            } else {
                page.remove("preview");
            }
        }
        return "ok";
    }

    /** 非空字符串写回（去首尾空格），否则删键。 */
    private static void putTextOrRemove(ObjectNode target, String key, JsonNode value) {
        String text = value != null && value.isTextual() ? value.asText().trim() : "";
        if (text.isEmpty()) {
            target.remove(key);
        } else {
            target.put(key, text);
        }
    }

    /** 数组写回，其余（含 null）删键。 */
    private static void putArrayOrRemove(ObjectNode target, String key, JsonNode value) {
        if (value != null && value.isArray()) {
            target.set(key, value.deepCopy());
        } else {
            target.remove(key);
        }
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
        // 先整表校验字段名，再逐字段写。认不得的字段整条拒掉 ——
        // 旧实现是跳过不认识的字段后返回 ok，等于对客户端撒谎：内存页少写一块，
        // 之后压实把这半份内容写回库，两边内容就再也对不上了。20260929-chenweihua
        Iterator<String> names = fields.fieldNames();
        while (names.hasNext()) {
            if (!knownNodeField(names.next())) {
                return "reject";
            }
        }
        names = fields.fieldNames();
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
            if (MERGE_FIELDS.contains(key)) {
                if (value == null || !value.isObject()) {
                    continue;
                }
                ObjectNode prev = node.has(key) && node.get(key).isObject()
                        ? (ObjectNode) node.get(key)
                        : node.putObject(key);
                value.fields().forEachRemaining(entry -> prev.set(entry.getKey(), entry.getValue()));
                continue;
            }
            if (REPLACE_FIELDS.contains(key)) {
                if (value == null || value.isNull()) {
                    node.remove(key);
                } else {
                    node.set(key, value.deepCopy());
                }
                continue;
            }
            node.set(key, value);
        }
        return "ok";
    }

    /** 前端 apply.ts 的 patchNode 认得的节点字段全集：直接赋值 + 合并 + 整值替换 + cells。 */
    private static boolean knownNodeField(String key) {
        return TOP_FIELDS.contains(key) || MERGE_FIELDS.contains(key)
                || REPLACE_FIELDS.contains(key) || "cells".equals(key);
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

    /**
     * 把页里 components 的表格格子收成矩形。
     * 供「房间按需从库补页」复用：补进来的页和 baseline/upsert 进来的页必须是同一形状，
     * 否则同一页在不同来源下 cells 结构不同，后续 patch 比对会一直判成有变化。20261001-chenweihua
     */
    public static void sealPageComponents(ObjectNode page) {
        if (page.has("components") && page.get("components").isArray()) {
            sealComponentList((ArrayNode) page.get("components"));
        }
    }

    /** 房间页里按 id 取组件；没有这个组件时返回 null。20261001-chenweihua */
    public static ObjectNode findComponent(ObjectNode page, String id) {
        if (id == null || id.isEmpty() || !page.has("components") || !page.get("components").isArray()) {
            return null;
        }
        return findNode((ArrayNode) page.get("components"), id);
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
