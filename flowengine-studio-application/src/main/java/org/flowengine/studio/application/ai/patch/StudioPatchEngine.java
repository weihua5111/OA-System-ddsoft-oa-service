package org.flowengine.studio.application.ai.patch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.studio.application.ai.StudioAiDraftApplicationService;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.catalog.StudioCatalogValidator;
import org.flowengine.studio.application.ai.generation.GenerationSanitizer;
import org.flowengine.studio.application.ai.generation.GenerationValidationIssue;
import org.flowengine.studio.application.ai.validation.StudioAiValidationLimits;
import org.flowengine.studio.domain.ai.AiGeneratedNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * STUDIO-AI-10 元素级补丁引擎：在页面当前 content 的 nodes 上按元素 id 应用
 * add / update / remove / move / props / style / layout（绝不整页覆盖重写）。
 * <p>
 * 不变量：
 * <ul>
 *   <li>仅变更目标节点（upserts 只含 added+updated），未受影响节点原样保留；</li>
 *   <li>选区作用域：选中节点 id + 子孙（或 bounds 相交节点 + 子孙）之外的 op 拒绝（PATCH_OUT_OF_SELECTION）；</li>
 *   <li>add/type/props 变更经 Catalog 白名单校验与归一（type 必须 generatable，props 未登记键丢弃、类型不匹配拒绝）；</li>
 *   <li>style 经既有画布 ComponentStyle 白名单归一（复用 StudioAiDraftApplicationService.normalizeStyle）；</li>
 *   <li>合并后全量校验图结构（parentId 存在、无环、深度≤32、节点数≤500）。</li>
 * </ul>
 * 纯静态、无状态，便于单测；确定性输出（保持原节点顺序，新增节点追加）。
 * 20261227-chenweihua STUDIO-AI-10
 */
public final class StudioPatchEngine {

    public static final int MAX_NODES = StudioAiValidationLimits.DEFAULT_MAX_NODES;
    public static final int MAX_DEPTH = StudioAiValidationLimits.DEFAULT_MAX_DEPTH;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final StudioCatalogValidator CATALOG =
            new StudioCatalogValidator(StudioCatalogLoader.shared());
    private static final String CATALOG_HINT =
            "type 必须取自 Catalog generatable=true 类型，props 仅使用 propsSchema 字段且类型匹配";

    private StudioPatchEngine() {
    }

    public record PatchResult(
            List<GenerationValidationIssue> issues,
            List<Map<String, Object>> upserts,
            List<String> deletes,
            List<String> added,
            List<String> updated,
            List<String> removed,
            List<String> appliedOps,
            List<Map<String, Object>> changes,
            int nodeCount,
            int existingNodeCount,
            List<AiGeneratedNode> changedNodes
    ) {
        public PatchResult {
            issues = issues == null ? List.of() : List.copyOf(issues);
            upserts = upserts == null ? List.of() : List.copyOf(upserts);
            deletes = deletes == null ? List.of() : List.copyOf(deletes);
            added = added == null ? List.of() : List.copyOf(added);
            updated = updated == null ? List.of() : List.copyOf(updated);
            removed = removed == null ? List.of() : List.copyOf(removed);
            appliedOps = appliedOps == null ? List.of() : List.copyOf(appliedOps);
            changes = changes == null ? List.of() : List.copyOf(changes);
            changedNodes = changedNodes == null ? List.of() : List.copyOf(changedNodes);
        }

        public boolean ok() {
            return issues.isEmpty();
        }
    }

    public static PatchResult failure(List<GenerationValidationIssue> issues, int existingNodeCount, int nodeCount) {
        return new PatchResult(issues, List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), nodeCount, existingNodeCount, List.of());
    }

    /**
     * 应用一批补丁操作到页面内容。
     *
     * @param pageContentJson  页面当前 content（{@code {"nodes":[...]}} 或 {@code {"components":[...]}}）
     * @param ops              补丁操作列表
     * @param selectionJson    选区上下文 JSON（可空）
     * @param selectedNodeIds  选中节点 id 列表（可空）
     */
    public static PatchResult apply(String pageContentJson, List<PatchOperation> ops,
                                    String selectionJson, List<String> selectedNodeIds) {
        Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        JsonNode root = parseContent(pageContentJson);
        if (root == null) {
            return failure(List.of(issue("$", "PATCH_INVALID", "页面内容无法解析，不能应用补丁")), 0, 0);
        }
        JsonNode array = root.has("nodes") ? root.get("nodes") : root.get("components");
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                if (item != null && item.isObject()) {
                    String id = item.path("id").asText("").trim();
                    if (!id.isEmpty()) {
                        nodes.putIfAbsent(id, toMap(item));
                    }
                }
            }
        }
        int existingNodeCount = nodes.size();
        if (ops == null || ops.isEmpty()) {
            return failure(List.of(issue("$.ops", "PATCH_INVALID", "补丁不包含任何操作")),
                    existingNodeCount, existingNodeCount);
        }
        Scope scope = Scope.resolve(selectionJson, selectedNodeIds, nodes);
        List<GenerationValidationIssue> issues = new ArrayList<>();
        Set<String> added = new LinkedHashSet<>();
        Set<String> removed = new LinkedHashSet<>();
        Map<String, LinkedHashSet<String>> updatedFields = new LinkedHashMap<>();
        List<String> appliedOps = new ArrayList<>();

        for (int i = 0; i < ops.size(); i++) {
            PatchOperation op = ops.get(i);
            String prefix = "ops[" + i + "]";
            int before = issues.size();
            switch (op.op()) {
                case "add" -> applyAdd(op, prefix, nodes, scope, added, updatedFields, appliedOps, issues);
                case "update" -> applyUpdate(op, prefix, nodes, scope, updatedFields, appliedOps, issues);
                case "remove" -> applyRemove(op, prefix, nodes, scope, removed, updatedFields, appliedOps, issues);
                case "move" -> applyMove(op, prefix, nodes, scope, updatedFields, appliedOps, issues);
                case "props" -> applyProps(op, prefix, nodes, scope, updatedFields, appliedOps, issues);
                case "style" -> applyStyle(op, prefix, nodes, scope, updatedFields, appliedOps, issues);
                case "layout" -> applyLayout(op, prefix, nodes, scope, updatedFields, appliedOps, issues);
                default -> issues.add(issue(prefix + ".op", "PATCH_OP_UNSUPPORTED",
                        "不支持的 op 类型: " + op.op(),
                        "允许的 op: add/update/remove/move/props/style/layout"));
            }
            if (issues.size() > before) {
                continue;
            }
        }
        if (!issues.isEmpty()) {
            return failure(issues, existingNodeCount, nodes.size());
        }
        List<GenerationValidationIssue> graphIssues = validateGraph(nodes);
        if (!graphIssues.isEmpty()) {
            return failure(graphIssues, existingNodeCount, nodes.size());
        }

        // 输出：upserts 仅含 added + updated 节点；deletes 为级联删除的节点 id
        List<Map<String, Object>> upserts = new ArrayList<>();
        List<AiGeneratedNode> changedNodes = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : nodes.entrySet()) {
            String id = entry.getKey();
            boolean isAdded = added.contains(id);
            boolean isUpdated = !isAdded && updatedFields.containsKey(id);
            if (!isAdded && !isUpdated) {
                continue;
            }
            Map<String, Object> node = new LinkedHashMap<>(entry.getValue());
            upserts.add(node);
            changedNodes.add(toAiNode(id, node));
        }
        List<String> updated = new ArrayList<>();
        for (String id : updatedFields.keySet()) {
            if (!added.contains(id) && nodes.containsKey(id)) {
                updated.add(id);
            }
        }
        List<Map<String, Object>> changes = new ArrayList<>();
        for (String id : added) {
            changes.add(change(id, "added", List.of()));
        }
        for (String id : updated) {
            changes.add(change(id, "updated", new ArrayList<>(updatedFields.get(id))));
        }
        for (String id : removed) {
            changes.add(change(id, "removed", List.of()));
        }
        return new PatchResult(issues, upserts, new ArrayList<>(removed), new ArrayList<>(added), updated,
                new ArrayList<>(removed), appliedOps, changes, nodes.size(), existingNodeCount, changedNodes);
    }

    private static void applyAdd(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                 Scope scope, Set<String> added, Map<String, LinkedHashSet<String>> updatedFields,
                                 List<String> appliedOps, List<GenerationValidationIssue> issues) {
        String id = op.id();
        if (nodes.containsKey(id)) {
            issues.add(issue(prefix + ".id", "PATCH_ID_CONFLICT",
                    "新增节点 id 已存在: " + id, "add 的 id 不得与现有节点或同批新增节点冲突"));
            return;
        }
        if (scope.active() && (op.parentId() == null || !scope.allows(op.parentId()))) {
            issues.add(issue(prefix, "PATCH_OUT_OF_SELECTION",
                    "add 节点必须挂在选区允许的父节点下（当前选区作用域外）",
                    "在选区节点内新增节点，或清空选区后再整页新增"));
            return;
        }
        if (op.parentId() != null && !nodes.containsKey(op.parentId())) {
            issues.add(issue(prefix + ".parentId", "PATCH_TARGET_NOT_FOUND",
                    "父节点不存在: " + op.parentId(), "add 的父节点必须已存在或在同一批 ops 中先新增"));
            return;
        }
        double left = op.left() == null ? 0d : op.left();
        double top = op.top() == null ? 0d : op.top();
        double width = op.width() == null ? 0d : op.width();
        double height = op.height() == null ? 0d : op.height();
        double rotate = op.rotate() == null ? 0d : op.rotate();
        String name = op.name() == null || op.name().isBlank() ? op.type() : op.name();
        Map<String, Object> props = new LinkedHashMap<>();
        op.props().forEach((key, value) -> {
            if (value != null) {
                props.put(key, value);
            }
        });
        try {
            AiGeneratedNode normalized = CATALOG.validateAndNormalize(new AiGeneratedNode(
                    id, op.type(), op.parentId(), name, left, top, width, height, rotate,
                    op.style(), props));
            Map<String, Object> canvas = toCanvasNode(normalized);
            nodes.put(id, canvas);
            added.add(id);
            appliedOps.add("add:" + id);
        } catch (RuntimeException e) {
            issues.add(issue(prefix, "CATALOG_INVALID", GenerationSanitizer.sanitizeMessage(e.getMessage()),
                    CATALOG_HINT));
        }
    }

    private static void applyUpdate(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                    Scope scope, Map<String, LinkedHashSet<String>> updatedFields,
                                    List<String> appliedOps, List<GenerationValidationIssue> issues) {
        Map<String, Object> node = targetNode(op, prefix, nodes, scope, issues);
        if (node == null) {
            return;
        }
        if (!checkParent(op, prefix, nodes, scope, issues)) {
            return;
        }
        Set<String> fields = new LinkedHashSet<>();
        if (op.type() != null) {
            Map<String, Object> existingProps = asMap(node.get("props"));
            try {
                AiGeneratedNode normalized = CATALOG.validateAndNormalize(new AiGeneratedNode(
                        op.id(), op.type(), str(node.get("parentId")), str(node.get("name")),
                        number(node.get("left")), number(node.get("top")), number(node.get("width")),
                        number(node.get("height")), number(node.get("rotate")),
                        asMap(node.get("style")), existingProps));
                node.put("type", normalized.type());
                node.put("props", new LinkedHashMap<>(normalized.props()));
                syncRadiusOpacity(node);
                fields.add("type");
                fields.add("props");
            } catch (RuntimeException e) {
                issues.add(issue(prefix + ".type", "CATALOG_INVALID",
                        GenerationSanitizer.sanitizeMessage(e.getMessage()), CATALOG_HINT));
                return;
            }
        }
        if (op.name() != null) {
            node.put("name", op.name());
            fields.add("name");
        }
        if (op.hasParent()) {
            node.put("parentId", op.parentId());
            fields.add("parentId");
        }
        fields.addAll(applyGeometry(op, node));
        markUpdated(op.id(), fields, updatedFields, appliedOps, "update");
    }

    private static void applyRemove(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                    Scope scope, Set<String> removed,
                                    Map<String, LinkedHashSet<String>> updatedFields,
                                    List<String> appliedOps, List<GenerationValidationIssue> issues) {
        if (targetNode(op, prefix, nodes, scope, issues) == null) {
            return;
        }
        Set<String> toRemove = new LinkedHashSet<>();
        toRemove.add(op.id());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, Map<String, Object>> entry : nodes.entrySet()) {
                if (toRemove.contains(entry.getKey())) {
                    continue;
                }
                String parent = str(entry.getValue().get("parentId"));
                if (parent != null && toRemove.contains(parent)) {
                    toRemove.add(entry.getKey());
                    changed = true;
                }
            }
        }
        for (String id : toRemove) {
            if (nodes.remove(id) != null) {
                removed.add(id);
                updatedFields.remove(id);
            }
        }
        appliedOps.add("remove:" + op.id());
    }

    private static void applyMove(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                  Scope scope, Map<String, LinkedHashSet<String>> updatedFields,
                                  List<String> appliedOps, List<GenerationValidationIssue> issues) {
        Map<String, Object> node = targetNode(op, prefix, nodes, scope, issues);
        if (node == null || !checkParent(op, prefix, nodes, scope, issues)) {
            return;
        }
        Set<String> fields = new LinkedHashSet<>();
        if (op.left() != null) {
            node.put("left", op.left());
            fields.add("left");
        }
        if (op.top() != null) {
            node.put("top", op.top());
            fields.add("top");
        }
        if (op.hasParent()) {
            node.put("parentId", op.parentId());
            fields.add("parentId");
        }
        markUpdated(op.id(), fields, updatedFields, appliedOps, "move");
    }

    private static void applyProps(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                   Scope scope, Map<String, LinkedHashSet<String>> updatedFields,
                                   List<String> appliedOps, List<GenerationValidationIssue> issues) {
        Map<String, Object> node = targetNode(op, prefix, nodes, scope, issues);
        if (node == null) {
            return;
        }
        String type = str(node.get("type"));
        Map<String, Object> provided = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : op.props().entrySet()) {
            if (entry.getValue() != null) {
                provided.put(entry.getKey(), entry.getValue());
            }
        }
        Map<String, Object> normalizedProvided;
        try {
            AiGeneratedNode normalized = CATALOG.validateAndNormalize(new AiGeneratedNode(
                    op.id(), type, str(node.get("parentId")), str(node.get("name")),
                    number(node.get("left")), number(node.get("top")), number(node.get("width")),
                    number(node.get("height")), number(node.get("rotate")),
                    asMap(node.get("style")), provided));
            normalizedProvided = normalized.props();
        } catch (RuntimeException e) {
            issues.add(issue(prefix + ".props", "CATALOG_INVALID",
                    GenerationSanitizer.sanitizeMessage(e.getMessage()), CATALOG_HINT));
            return;
        }
        Map<String, Object> merged = new LinkedHashMap<>(asMap(node.get("props")));
        for (Map.Entry<String, Object> entry : op.props().entrySet()) {
            String key = entry.getKey();
            if (entry.getValue() == null) {
                merged.remove(key);
            } else if (normalizedProvided.containsKey(key)) {
                merged.put(key, normalizedProvided.get(key));
            }
            // Catalog 白名单外的键丢弃（保留既有值，不接受模型夹带字段）
        }
        node.put("props", merged);
        syncRadiusOpacity(node);
        markUpdated(op.id(), Set.of("props"), updatedFields, appliedOps, "props");
    }

    @SuppressWarnings("unchecked")
    private static void applyStyle(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                   Scope scope, Map<String, LinkedHashSet<String>> updatedFields,
                                   List<String> appliedOps, List<GenerationValidationIssue> issues) {
        Map<String, Object> node = targetNode(op, prefix, nodes, scope, issues);
        if (node == null) {
            return;
        }
        Map<String, Object> merged = new LinkedHashMap<>(asMap(node.get("style")));
        for (Map.Entry<String, Object> entry : op.style().entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                merged.remove(key);
                continue;
            }
            Map<String, Object> single = new LinkedHashMap<>();
            single.put(key, value);
            Map<String, Object> normalized = StudioAiDraftApplicationService.normalizeStyle(single);
            if (normalized.containsKey(key)) {
                merged.put(key, normalized.get(key));
            }
            // 白名单外样式键忽略
        }
        node.put("style", merged);
        markUpdated(op.id(), Set.of("style"), updatedFields, appliedOps, "style");
    }

    private static void applyLayout(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                    Scope scope, Map<String, LinkedHashSet<String>> updatedFields,
                                    List<String> appliedOps, List<GenerationValidationIssue> issues) {
        Map<String, Object> node = targetNode(op, prefix, nodes, scope, issues);
        if (node == null) {
            return;
        }
        Set<String> fields = applyGeometry(op, node);
        markUpdated(op.id(), fields, updatedFields, appliedOps, "layout");
    }

    private static Set<String> applyGeometry(PatchOperation op, Map<String, Object> node) {
        Set<String> fields = new LinkedHashSet<>();
        if (op.left() != null) {
            node.put("left", op.left());
            fields.add("left");
        }
        if (op.top() != null) {
            node.put("top", op.top());
            fields.add("top");
        }
        if (op.width() != null) {
            node.put("width", op.width());
            fields.add("width");
        }
        if (op.height() != null) {
            node.put("height", op.height());
            fields.add("height");
        }
        if (op.rotate() != null) {
            node.put("rotate", op.rotate());
            fields.add("rotate");
        }
        return fields;
    }

    private static void markUpdated(String id, Set<String> fields,
                                    Map<String, LinkedHashSet<String>> updatedFields,
                                    List<String> appliedOps, String opName) {
        if (fields != null && !fields.isEmpty()) {
            updatedFields.computeIfAbsent(id, key -> new LinkedHashSet<>()).addAll(fields);
        }
        appliedOps.add(opName + ":" + id);
    }

    private static Map<String, Object> targetNode(PatchOperation op, String prefix,
                                                  Map<String, Map<String, Object>> nodes, Scope scope,
                                                  List<GenerationValidationIssue> issues) {
        if (!nodes.containsKey(op.id())) {
            issues.add(issue(prefix + ".id", "PATCH_TARGET_NOT_FOUND",
                    "目标节点不存在: " + op.id(), "op.id 必须是页面中已存在的节点 id（新增请用 add）"));
            return null;
        }
        if (!scope.allows(op.id())) {
            issues.add(issue(prefix + ".id", "PATCH_OUT_OF_SELECTION",
                    "目标节点不在选区作用域内: " + op.id(), "仅允许编辑选中节点及其子孙节点（或 bounds 相交区域）"));
            return null;
        }
        return nodes.get(op.id());
    }

    private static boolean checkParent(PatchOperation op, String prefix, Map<String, Map<String, Object>> nodes,
                                       Scope scope, List<GenerationValidationIssue> issues) {
        if (!op.hasParent() || op.parentId() == null) {
            return true;
        }
        String parentId = op.parentId();
        if (parentId.equals(op.id())) {
            issues.add(issue(prefix + ".parentId", "PATCH_INVALID", "节点不能以自身为父节点"));
            return false;
        }
        if (!nodes.containsKey(parentId)) {
            issues.add(issue(prefix + ".parentId", "PATCH_TARGET_NOT_FOUND", "父节点不存在: " + parentId));
            return false;
        }
        if (!scope.allows(parentId)) {
            issues.add(issue(prefix + ".parentId", "PATCH_OUT_OF_SELECTION",
                    "父节点不在选区作用域内: " + parentId));
            return false;
        }
        return true;
    }

    private static void syncRadiusOpacity(Map<String, Object> node) {
        Map<String, Object> props = asMap(node.get("props"));
        if (props.get("radius") instanceof Number number && Double.isFinite(number.doubleValue())) {
            node.put("radius", number.doubleValue());
        }
        if (props.get("opacity") instanceof Number number && Double.isFinite(number.doubleValue())) {
            node.put("opacity", number.doubleValue());
        }
    }

    private static Map<String, Object> toCanvasNode(AiGeneratedNode node) {
        Map<String, Object> props = new LinkedHashMap<>(node.props());
        Map<String, Object> canvas = new LinkedHashMap<>();
        canvas.put("id", node.id());
        canvas.put("type", node.type());
        canvas.put("left", node.left());
        canvas.put("top", node.top());
        canvas.put("width", node.width());
        canvas.put("height", node.height());
        canvas.put("rotate", node.rotate());
        canvas.put("name", node.name());
        canvas.put("zIndex", 0);
        canvas.put("locked", false);
        canvas.put("hidden", false);
        canvas.put("groupId", null);
        canvas.put("parentId", node.parentId());
        canvas.put("style", StudioAiDraftApplicationService.normalizeStyle(node.style()));
        canvas.put("radius", props.get("radius") instanceof Number number ? number.doubleValue() : 0d);
        canvas.put("opacity", props.get("opacity") instanceof Number number ? number.doubleValue() : 1d);
        canvas.put("props", props);
        return canvas;
    }

    private static AiGeneratedNode toAiNode(String id, Map<String, Object> node) {
        String parentId = str(node.get("parentId"));
        return new AiGeneratedNode(
                id,
                node.get("type") == null ? "" : String.valueOf(node.get("type")),
                parentId == null || parentId.isBlank() ? null : parentId,
                node.get("name") == null ? "" : String.valueOf(node.get("name")),
                number(node.get("left")),
                number(node.get("top")),
                number(node.get("width")),
                number(node.get("height")),
                number(node.get("rotate")),
                asMap(node.get("style")),
                asMap(node.get("props")));
    }

    private static List<GenerationValidationIssue> validateGraph(Map<String, Map<String, Object>> nodes) {
        List<GenerationValidationIssue> issues = new ArrayList<>();
        if (nodes.size() > MAX_NODES) {
            issues.add(issue("$", "NODE_GRAPH_INVALID",
                    "节点数量 " + nodes.size() + " 超过上限 " + MAX_NODES));
            return issues;
        }
        for (Map.Entry<String, Map<String, Object>> entry : nodes.entrySet()) {
            String id = entry.getKey();
            String parentId = str(entry.getValue().get("parentId"));
            if (parentId == null || parentId.isBlank()) {
                continue;
            }
            if (parentId.equals(id)) {
                issues.add(issue("nodes[" + id + "].parentId", "NODE_GRAPH_INVALID",
                        "节点不能以自身为父节点"));
                continue;
            }
            if (!nodes.containsKey(parentId)) {
                issues.add(issue("nodes[" + id + "].parentId", "NODE_GRAPH_INVALID",
                        "节点 parentId 不存在: " + parentId));
                continue;
            }
            Set<String> seen = new HashSet<>();
            String cursor = parentId;
            int depth = 0;
            while (cursor != null && !cursor.isBlank()) {
                if (!seen.add(cursor)) {
                    issues.add(issue("nodes[" + id + "].parentId", "NODE_GRAPH_INVALID", "节点层级存在环"));
                    break;
                }
                Map<String, Object> parent = nodes.get(cursor);
                cursor = parent == null ? null : str(parent.get("parentId"));
                depth++;
            }
            if (depth > MAX_DEPTH) {
                issues.add(issue("nodes[" + id + "].parentId", "NODE_GRAPH_INVALID",
                        "节点父链深度超过上限 " + MAX_DEPTH));
            }
        }
        return issues;
    }

    private static JsonNode parseContent(String content) {
        if (content == null || content.isBlank()) {
            return MAPPER.createObjectNode().set("nodes", MAPPER.createArrayNode());
        }
        try {
            JsonNode root = MAPPER.readTree(content);
            return root != null && root.isObject() ? root : null;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(JsonNode node) {
        Map<String, Object> map = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            map.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((k, v) -> copy.put(String.valueOf(k), v));
            return copy;
        }
        return new LinkedHashMap<>();
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static double number(Object value) {
        if (value instanceof Number number) {
            double d = number.doubleValue();
            return Double.isFinite(d) ? d : 0d;
        }
        if (value instanceof String text) {
            try {
                double d = Double.parseDouble(text.trim());
                return Double.isFinite(d) ? d : 0d;
            } catch (NumberFormatException ignored) {
                return 0d;
            }
        }
        return 0d;
    }

    private static Map<String, Object> change(String nodeId, String kind, List<String> fields) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("nodeId", nodeId);
        item.put("kind", kind);
        item.put("fields", fields == null ? List.of() : List.copyOf(fields));
        return item;
    }

    private static GenerationValidationIssue issue(String path, String code, String message) {
        return GenerationValidationIssue.of(path, code, message);
    }

    private static GenerationValidationIssue issue(String path, String code, String message, String hint) {
        return new GenerationValidationIssue(path, code, message, hint);
    }

    /**
     * 选区作用域：选中节点 id + 子孙节点；仅 bounds 时为相交节点 + 子孙节点；无选区则整页允许。
     */
    private record Scope(boolean active, Set<String> allowed) {

        boolean allows(String id) {
            return !active || allowed.contains(id);
        }

        static Scope resolve(String selectionJson, List<String> selectedNodeIds,
                             Map<String, Map<String, Object>> nodes) {
            Set<String> seeds = new LinkedHashSet<>();
            if (selectedNodeIds != null) {
                for (String id : selectedNodeIds) {
                    if (id != null && !id.isBlank()) {
                        seeds.add(id.trim());
                    }
                }
            }
            double[] bounds = null;
            if (selectionJson != null && !selectionJson.isBlank()) {
                try {
                    JsonNode root = MAPPER.readTree(selectionJson.trim());
                    if (root != null && root.isArray()) {
                        collectIds(root, seeds);
                    } else if (root != null && root.isObject()) {
                        collectIds(root.get("nodeIds"), seeds);
                        collectIds(root.get("selectedNodeIds"), seeds);
                        JsonNode boundsNode = root.get("bounds");
                        if (boundsNode == null || !boundsNode.isObject()) {
                            boundsNode = root.get("rect");
                        }
                        if (bounds == null) {
                            if (boundsNode != null && boundsNode.isObject()) {
                                bounds = readBounds(boundsNode);
                            }
                            if (bounds == null) {
                                bounds = readBounds(root);
                            }
                        }
                    }
                } catch (Exception ignored) {
                    // 非法选区 JSON 安全忽略（不扩大也不缩小作用域之外的既有行为：视为无选区）
                }
            }
            if (!seeds.isEmpty()) {
                Set<String> allowed = new LinkedHashSet<>(seeds);
                allowed.addAll(descendants(seeds, nodes));
                return new Scope(true, Collections.unmodifiableSet(allowed));
            }
            if (bounds != null) {
                Set<String> intersecting = new LinkedHashSet<>();
                for (Map.Entry<String, Map<String, Object>> entry : nodes.entrySet()) {
                    Map<String, Object> node = entry.getValue();
                    double left = number(node.get("left"));
                    double top = number(node.get("top"));
                    double width = number(node.get("width"));
                    double height = number(node.get("height"));
                    boolean overlap = left < bounds[0] + bounds[2] && left + width > bounds[0]
                            && top < bounds[1] + bounds[3] && top + height > bounds[1];
                    if (overlap) {
                        intersecting.add(entry.getKey());
                    }
                }
                Set<String> allowed = new LinkedHashSet<>(intersecting);
                allowed.addAll(descendants(intersecting, nodes));
                return new Scope(true, Collections.unmodifiableSet(allowed));
            }
            return new Scope(false, Set.of());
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

        private static double[] readBounds(JsonNode node) {
            Double left = numberOrNull(node, "left");
            if (left == null) {
                left = numberOrNull(node, "x");
            }
            Double top = numberOrNull(node, "top");
            if (top == null) {
                top = numberOrNull(node, "y");
            }
            Double width = numberOrNull(node, "width");
            Double height = numberOrNull(node, "height");
            if (left == null && top == null && width == null && height == null) {
                return null;
            }
            double w = width == null ? 0d : width;
            double h = height == null ? 0d : height;
            if (w <= 0 || h <= 0) {
                return null;
            }
            return new double[]{left == null ? 0d : left, top == null ? 0d : top, w, h};
        }

        private static Double numberOrNull(JsonNode node, String field) {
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

        private static Set<String> descendants(Set<String> seeds, Map<String, Map<String, Object>> nodes) {
            Map<String, List<String>> children = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, Object>> entry : nodes.entrySet()) {
                String parent = str(entry.getValue().get("parentId"));
                if (parent != null && !parent.isBlank()) {
                    children.computeIfAbsent(parent, key -> new ArrayList<>()).add(entry.getKey());
                }
            }
            Set<String> result = new LinkedHashSet<>();
            Deque<String> queue = new ArrayDeque<>(seeds);
            while (!queue.isEmpty()) {
                String current = queue.poll();
                List<String> kids = children.get(current);
                if (kids == null) {
                    continue;
                }
                for (String child : kids) {
                    if (result.add(child)) {
                        queue.add(child);
                    }
                }
            }
            return result;
        }
    }
}
