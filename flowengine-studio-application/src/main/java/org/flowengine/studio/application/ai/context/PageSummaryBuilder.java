package org.flowengine.studio.application.ai.context;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 页面摘要器：把页面内容 JSON（UI Document v1 {@code {nodes:[...]}} / v2 {@code {version:"2.0",nodes:[...]}}
 * 或嵌套 {@code content}/{@code document}/{@code data} 包裹形态）转换为：
 * <ul>
 *   <li>结构树摘要（id/type/name/坐标尺寸/文案摘要 + 扁平 parentId 层级）；</li>
 *   <li>节点 id 索引（按节点顺序）；</li>
 *   <li>选中节点 / 选区摘要（只读取白名单字段，忽略未授权字段）。</li>
 * </ul>
 * 仅保留结构 / 类型 / 坐标 / 文案摘要（props 中 text/title/content/label/value/placeholder 之一，截断），
 * 不输出 style / events / 数据绑定 / 其它 props 字段；输出长度受 maxChars 硬限制，确定性可复现。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
public final class PageSummaryBuilder {

    /** 单次摘要最多扫描的节点数（防超大页面拖垮上下文，超出标记 truncated）。 */
    public static final int MAX_NODES = 500;
    public static final int MAX_TREE_DEPTH = 12;
    private static final int MAX_NAME_CHARS = 30;
    private static final int MAX_TEXT_CHARS = 24;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<String> TEXT_KEYS = List.of("text", "title", "content", "label", "value", "placeholder");

    public record PageSummary(
            int nodeCount,
            int rootCount,
            int maxDepth,
            boolean truncated,
            String treeSummary,
            String nodeIndex,
            String selectionSummary,
            String rendered
    ) {
        public PageSummary {
            treeSummary = treeSummary == null ? "" : treeSummary;
            nodeIndex = nodeIndex == null ? "" : nodeIndex;
            selectionSummary = selectionSummary == null ? "" : selectionSummary;
            rendered = rendered == null ? "" : rendered;
        }
    }

    public PageSummary build(String pageContentJson, int maxChars) {
        return build(pageContentJson, List.of(), "", maxChars);
    }

    /**
     * @param pageContentJson     页面内容 JSON（为空/非法时安全返回空摘要）
     * @param selectedNodeIds     选中节点 id 列表（可空）
     * @param selectionJson       选区上下文 JSON（白名单字段：left/x/top/y/width/height + nodeIds）
     * @param maxChars            rendered 最大字符数（必须 > 0）
     */
    public PageSummary build(String pageContentJson, List<String> selectedNodeIds, String selectionJson, int maxChars) {
        if (maxChars <= 0) {
            throw new IllegalArgumentException("页面摘要预算必须大于 0: " + maxChars);
        }
        JsonNode nodesArray = locateNodes(pageContentJson);
        if (nodesArray == null) {
            String text = ContextText.clip(
                    "页面摘要（无可用节点数据：页面内容为空或不是可解析的 JSON 节点结构）。", maxChars);
            return new PageSummary(0, 0, 0, false, "", "", "", text);
        }
        boolean nodesTruncated = nodesArray.size() > MAX_NODES;
        int limit = Math.min(nodesArray.size(), MAX_NODES);
        List<NodeView> nodes = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            JsonNode item = nodesArray.get(i);
            if (item != null && item.isObject()) {
                nodes.add(parseNode(item, i));
            }
        }
        Map<String, NodeView> byId = new LinkedHashMap<>();
        for (NodeView node : nodes) {
            byId.putIfAbsent(node.id, node);
        }
        Map<String, List<NodeView>> children = new LinkedHashMap<>();
        List<NodeView> roots = new ArrayList<>();
        for (NodeView node : nodes) {
            boolean root = node.parentId.isEmpty()
                    || node.parentId.equals(node.id)
                    || !byId.containsKey(node.parentId);
            if (root) {
                roots.add(node);
            } else {
                children.computeIfAbsent(node.parentId, key -> new ArrayList<>()).add(node);
            }
        }

        List<String> treeLines = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        int[] maxDepthHolder = {0};
        boolean[] structureTruncated = {false};
        for (NodeView root : roots) {
            appendTree(root, 0, children, visited, treeLines, maxDepthHolder, structureTruncated, false);
        }
        // 环/孤立节点兜底遍历（保证每个节点最多出现一次）
        for (NodeView node : nodes) {
            if (!visited.contains(node.id)) {
                appendTree(node, 0, children, visited, treeLines, maxDepthHolder, structureTruncated, true);
            }
        }
        String treeFull = treeLines.isEmpty() ? "（无节点）" : String.join("\n", treeLines);

        List<String> indexLines = new ArrayList<>(nodes.size());
        for (NodeView node : nodes) {
            indexLines.add("- [" + node.id + "] " + node.type + " \"" + ContextText.clip(node.name, MAX_NAME_CHARS)
                    + "\" @" + ContextText.formatNumber(node.left) + "," + ContextText.formatNumber(node.top)
                    + " " + ContextText.formatNumber(node.width) + "x" + ContextText.formatNumber(node.height)
                    + (node.parentId.isEmpty() ? "" : " parent=" + node.parentId));
        }
        String indexFull = indexLines.isEmpty() ? "（无节点）" : String.join("\n", indexLines);

        Selection selection = parseSelection(selectionJson, selectedNodeIds, byId);
        String selectionFull = selection.lines.isEmpty() ? "（未提供选区）" : String.join("\n", selection.lines);

        String header = "页面摘要（节点数=" + nodes.size() + "，根节点=" + roots.size()
                + "，最大深度=" + maxDepthHolder[0]
                + (nodesTruncated ? "，已截断至前 " + MAX_NODES + " 个节点" : "") + "）：";
        String treeTitle = "\n结构树：\n";
        String indexTitle = "\n节点 id 索引：\n";
        String selectionTitle = "\n选区摘要：\n";
        int overhead = header.length() + treeTitle.length() + indexTitle.length() + selectionTitle.length();
        if (overhead >= maxChars) {
            return new PageSummary(nodes.size(), roots.size(), maxDepthHolder[0], true,
                    treeFull, indexFull, selectionFull, ContextText.clip(header, maxChars));
        }
        int contentBudget = maxChars - overhead;
        int[] caps = new int[]{
                contentBudget * 55 / 100,
                contentBudget * 25 / 100,
                0
        };
        caps[2] = contentBudget - caps[0] - caps[1];
        String[] fulls = new String[]{treeFull, indexFull, selectionFull};
        int used = 0;
        for (int i = 0; i < 3; i++) {
            used += Math.min(caps[i], fulls[i].length());
        }
        int leftover = contentBudget - used;
        for (int i = 0; i < 3 && leftover > 0; i++) {
            int current = Math.min(caps[i], fulls[i].length());
            int need = fulls[i].length() - current;
            int add = Math.min(need, leftover);
            caps[i] += add;
            leftover -= add;
        }
        String treeText = ContextText.clip(fulls[0], caps[0]);
        String indexText = ContextText.clip(fulls[1], caps[1]);
        String selectionText = ContextText.clip(fulls[2], caps[2]);
        boolean partsTruncated = treeText.length() < treeFull.length()
                || indexText.length() < indexFull.length()
                || selectionText.length() < selectionFull.length();
        String rendered = header + treeTitle + treeText + indexTitle + indexText + selectionTitle + selectionText;
        if (rendered.length() > maxChars) {
            rendered = ContextText.clip(rendered, maxChars);
        }
        return new PageSummary(nodes.size(), roots.size(), maxDepthHolder[0],
                nodesTruncated || structureTruncated[0] || partsTruncated,
                treeFull, indexFull, selectionFull, rendered);
    }

    private static void appendTree(NodeView node, int depth, Map<String, List<NodeView>> children,
                                   Set<String> visited, List<String> lines, int[] maxDepthHolder,
                                   boolean[] structureTruncated, boolean orphanOrCycle) {
        if (!visited.add(node.id)) {
            return;
        }
        maxDepthHolder[0] = Math.max(maxDepthHolder[0], depth);
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            line.append("  ");
        }
        line.append(orphanOrCycle ? "- (环/孤立) " : "- ");
        line.append('[').append(node.id).append("] ").append(node.type)
                .append(" \"").append(ContextText.clip(node.name, MAX_NAME_CHARS)).append('"')
                .append(" @(").append(ContextText.formatNumber(node.left)).append(',')
                .append(ContextText.formatNumber(node.top)).append(") ")
                .append(ContextText.formatNumber(node.width)).append('x')
                .append(ContextText.formatNumber(node.height));
        if (!node.text.isEmpty()) {
            line.append(" text=\"").append(ContextText.clip(node.text, MAX_TEXT_CHARS)).append('"');
        }
        lines.add(line.toString());
        List<NodeView> kids = children.get(node.id);
        if (kids == null || kids.isEmpty()) {
            return;
        }
        if (depth >= MAX_TREE_DEPTH) {
            structureTruncated[0] = true;
            StringBuilder note = new StringBuilder();
            for (int i = 0; i <= depth; i++) {
                note.append("  ");
            }
            lines.add(note.append("- …(超过 ").append(MAX_TREE_DEPTH).append(" 层子节点省略)").toString());
            return;
        }
        for (NodeView child : kids) {
            appendTree(child, depth + 1, children, visited, lines, maxDepthHolder, structureTruncated, false);
        }
    }

    private static Selection parseSelection(String selectionJson, List<String> selectedNodeIds,
                                            Map<String, NodeView> byId) {
        Set<String> ids = new LinkedHashSet<>();
        if (selectedNodeIds != null) {
            for (String id : selectedNodeIds) {
                if (id != null && !id.isBlank()) {
                    ids.add(id.trim());
                }
            }
        }
        String geometryLine = null;
        if (selectionJson != null && !selectionJson.isBlank()) {
            try {
                JsonNode root = MAPPER.readTree(selectionJson.trim());
                if (root != null && root.isArray()) {
                    collectIds(root, ids);
                } else if (root != null && root.isObject()) {
                    collectIds(root.get("nodeIds"), ids);
                    collectIds(root.get("selectedNodeIds"), ids);
                    geometryLine = geometryLine(root);
                    if (geometryLine == null) {
                        JsonNode nested = root.get("bounds");
                        if (nested == null) {
                            nested = root.get("rect");
                        }
                        if (nested != null && nested.isObject()) {
                            geometryLine = geometryLine(nested);
                        }
                    }
                }
            } catch (Exception ignored) {
                // 非法选区 JSON 安全忽略，不把原始内容带入摘要
            }
        }
        List<String> lines = new ArrayList<>();
        if (geometryLine != null) {
            lines.add(geometryLine);
        }
        for (String id : ids) {
            NodeView node = byId.get(id);
            if (node == null) {
                lines.add("- 选中节点 [" + id + "]（未在当前页面找到）");
            } else {
                StringBuilder line = new StringBuilder("- 选中节点 [").append(node.id).append("] ")
                        .append(node.type).append(" \"").append(ContextText.clip(node.name, MAX_NAME_CHARS)).append('"');
                if (!node.text.isEmpty()) {
                    line.append(" text=\"").append(ContextText.clip(node.text, MAX_TEXT_CHARS)).append('"');
                }
                lines.add(line.toString());
            }
        }
        return new Selection(lines);
    }

    private static void collectIds(JsonNode array, Set<String> ids) {
        if (array == null || !array.isArray()) {
            return;
        }
        for (JsonNode item : array) {
            if (item != null && item.isTextual() && !item.asText().isBlank()) {
                ids.add(item.asText().trim());
            }
        }
    }

    private static String geometryLine(JsonNode object) {
        Double left = numberOrNull(object, "left");
        if (left == null) {
            left = numberOrNull(object, "x");
        }
        Double top = numberOrNull(object, "top");
        if (top == null) {
            top = numberOrNull(object, "y");
        }
        Double width = numberOrNull(object, "width");
        Double height = numberOrNull(object, "height");
        if (left == null && top == null && width == null && height == null) {
            return null;
        }
        return "选区区域：left=" + ContextText.formatNumber(left == null ? 0 : left)
                + ", top=" + ContextText.formatNumber(top == null ? 0 : top)
                + ", width=" + ContextText.formatNumber(width == null ? 0 : width)
                + ", height=" + ContextText.formatNumber(height == null ? 0 : height);
    }

    private static NodeView parseNode(JsonNode node, int index) {
        String id = node.path("id").asText("").trim();
        if (id.isEmpty()) {
            id = "#" + index;
        }
        String type = node.path("type").asText("").trim();
        String parentId = node.has("parentId") && !node.get("parentId").isNull()
                ? node.path("parentId").asText("").trim() : "";
        String name = sanitize(node.path("name").asText(""));
        double left = number(node, "left", number(node, "x", 0d));
        double top = number(node, "top", number(node, "y", 0d));
        double width = number(node, "width", 0d);
        double height = number(node, "height", 0d);
        String text = "";
        JsonNode props = node.get("props");
        if (props != null && props.isObject()) {
            for (String key : TEXT_KEYS) {
                JsonNode value = props.get(key);
                if (value != null && value.isTextual() && !value.asText().isBlank()) {
                    text = sanitize(value.asText());
                    break;
                }
            }
        }
        return new NodeView(id, type, parentId, name, left, top, width, height, text);
    }

    private static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        return value.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
    }

    private static double number(JsonNode node, String field, double fallback) {
        Double value = numberOrNull(node, field);
        return value == null ? fallback : value;
    }

    private static Double numberOrNull(JsonNode node, String field) {
        if (node == null || !node.has(field)) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            double d = value.asDouble();
            return Double.isFinite(d) ? d : null;
        }
        if (value.isTextual()) {
            try {
                double d = Double.parseDouble(value.asText().trim());
                return Double.isFinite(d) ? d : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static JsonNode locateNodes(String pageContentJson) {
        if (pageContentJson == null || pageContentJson.isBlank()) {
            return null;
        }
        try {
            return locateNodes(MAPPER.readTree(pageContentJson.trim()), 0);
        } catch (Exception e) {
            return null;
        }
    }

    private static JsonNode locateNodes(JsonNode node, int depth) {
        if (node == null || node.isNull() || depth > 4) {
            return null;
        }
        if (node.isArray()) {
            return node;
        }
        if (!node.isObject()) {
            return null;
        }
        JsonNode nodes = node.get("nodes");
        if (nodes != null && nodes.isArray()) {
            return nodes;
        }
        for (String wrapper : new String[]{"content", "document", "data"}) {
            JsonNode child = node.get(wrapper);
            if (child == null || child.isNull()) {
                continue;
            }
            if (child.isTextual()) {
                try {
                    JsonNode found = locateNodes(MAPPER.readTree(child.asText()), depth + 1);
                    if (found != null) {
                        return found;
                    }
                } catch (Exception ignored) {
                    // 文本包裹不是 JSON，继续尝试下一个包装字段
                }
            } else if (child.isObject() || child.isArray()) {
                JsonNode found = locateNodes(child, depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private record NodeView(String id, String type, String parentId, String name,
                            double left, double top, double width, double height, String text) {
    }

    private record Selection(List<String> lines) {
    }
}
