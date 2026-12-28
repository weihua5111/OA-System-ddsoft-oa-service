package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * STUDIO-AI-11-WP2：部分成功降级策略（返回可预览的合法节点 + 错误卡 + 可选重试标记）。
 * <p>
 * 策略：
 * <ul>
 *   <li>输入候选文档取校验器归一化后的文档（无则用原文档）；</li>
 *   <li>逐个节点检查阻塞错误路径（error 级别）：自身或子树存在阻塞错误的节点被移除，
 *       因父节点被移除而悬空的子节点一并移除并追加 NODE_DROPPED_PARENT_INVALID 说明；</li>
 *   <li>dataSources/variables/events/actions 中带阻塞错误的条目被过滤；</li>
 *   <li>结果 errors 始终完整保留校验器全部问题（error + warning），不静默丢错误；</li>
 *   <li>retryable = 存在阻塞错误且已用修复轮次 &lt; 2（{@link StudioAiRepairOrchestrator#MAX_REPAIR_ROUNDS}）。</li>
 * </ul>
 * 20261227-chenweihua
 */
public final class StudioAiDegradationPolicy {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final StudioAiValidationMetrics metrics;

    public StudioAiDegradationPolicy() {
        this(StudioAiValidationMetrics.defaults());
    }

    public StudioAiDegradationPolicy(StudioAiValidationMetrics metrics) {
        this.metrics = metrics == null ? StudioAiValidationMetrics.noop() : metrics;
    }

    public StudioAiDegradationResult degrade(JsonNode document, StudioAiValidationResult validation) {
        return degrade(document, validation, 0);
    }

    /**
     * @param repairRoundsUsed 已消耗的修复轮次（默认 0；用于计算可选重试标记）
     */
    public StudioAiDegradationResult degrade(JsonNode document, StudioAiValidationResult validation,
                                             int repairRoundsUsed) {
        Objects.requireNonNull(validation, "validation");
        List<StudioAiValidationIssue> allIssues = new ArrayList<>(validation.issues());
        List<StudioAiValidationIssue> blocking = validation.issues().stream()
                .filter(StudioAiValidationIssue::isError)
                .toList();
        JsonNode source = validation.normalizedDocument() != null
                ? validation.normalizedDocument() : document;
        List<JsonNode> previewableNodes = new ArrayList<>();
        JsonNode previewDocument = source == null ? null : source.deepCopy();
        if (source != null && source.isObject() && previewDocument != null && previewDocument.isObject()) {
            ObjectNode preview = (ObjectNode) previewDocument;
            JsonNode rawNodes = source.get("nodes");
            if (rawNodes != null && rawNodes.isArray()) {
                List<KeptNode> kept = new ArrayList<>();
                filterNodeArray((ArrayNode) rawNodes, "$.nodes", blocking, kept);
                boolean changed = true;
                while (changed) {
                    changed = false;
                    Set<String> keptIds = collectKeptIds(kept);
                    Iterator<KeptNode> iterator = kept.iterator();
                    while (iterator.hasNext()) {
                        KeptNode candidate = iterator.next();
                        String parentId = text(candidate.node().get("parentId"));
                        if (parentId != null && !keptIds.contains(parentId)) {
                            iterator.remove();
                            changed = true;
                            addDropIssue(allIssues, candidate.path(), "NODE_DROPPED_PARENT_INVALID",
                                    "父节点 " + parentId + " 已被降级移除，子节点 "
                                            + text(candidate.node().get("id")) + " 无法孤悬预览，已一并移除");
                        }
                    }
                }
                ArrayNode keptArray = MAPPER.createArrayNode();
                for (KeptNode item : kept) {
                    keptArray.add(item.node());
                    previewableNodes.add(item.node().deepCopy());
                }
                preview.set("nodes", keptArray);
            }
            filterDocumentArray(preview, source, "dataSources", blocking);
            filterDocumentArray(preview, source, "variables", blocking);
            filterDocumentArray(preview, source, "events", blocking);
            filterDocumentArray(preview, source, "actions", blocking);
        }
        boolean degraded = !validation.ok();
        boolean partial = degraded && !previewableNodes.isEmpty();
        boolean retryable = degraded && repairRoundsUsed < StudioAiRepairOrchestrator.MAX_REPAIR_ROUNDS;
        FailureCategory failureCategory = validation.primaryFailureCategory();
        metrics.recordDegradation(partial, retryable);
        return new StudioAiDegradationResult(degraded, partial, retryable,
                List.copyOf(previewableNodes), previewDocument, List.copyOf(allIssues), failureCategory);
    }

    private record KeptNode(ObjectNode node, String path) {
    }

    private void filterNodeArray(ArrayNode nodes, String basePath,
                                 List<StudioAiValidationIssue> blocking, List<KeptNode> kept) {
        for (int index = 0; index < nodes.size(); index++) {
            JsonNode raw = nodes.get(index);
            String nodePath = basePath + "[" + index + "]";
            if (raw == null || !raw.isObject() || hasBlockingAt(blocking, nodePath)) {
                continue;
            }
            ObjectNode node = ((ObjectNode) raw).deepCopy();
            JsonNode children = node.get("children");
            if (children != null && children.isArray()) {
                List<KeptNode> keptChildren = new ArrayList<>();
                filterNodeArray((ArrayNode) children, nodePath + ".children", blocking, keptChildren);
                ArrayNode filteredChildren = MAPPER.createArrayNode();
                for (KeptNode child : keptChildren) {
                    filteredChildren.add(child.node());
                }
                if (filteredChildren.isEmpty()) {
                    node.remove("children");
                } else {
                    node.set("children", filteredChildren);
                }
            }
            kept.add(new KeptNode(node, nodePath));
        }
    }

    private void filterDocumentArray(ObjectNode preview, JsonNode source, String field,
                                     List<StudioAiValidationIssue> blocking) {
        JsonNode raw = source.get(field);
        if (raw == null || !raw.isArray()) {
            return;
        }
        ArrayNode kept = MAPPER.createArrayNode();
        for (int index = 0; index < raw.size(); index++) {
            String itemPath = "$." + field + "[" + index + "]";
            if (!hasBlockingAt(blocking, itemPath)) {
                kept.add(raw.get(index).deepCopy());
            }
        }
        preview.set(field, kept);
    }

    private static boolean hasBlockingAt(List<StudioAiValidationIssue> blocking, String targetPath) {
        for (StudioAiValidationIssue issue : blocking) {
            String path = issue.path();
            if (path != null && (path.equals(targetPath)
                    || path.startsWith(targetPath + ".")
                    || path.startsWith(targetPath + "["))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> collectKeptIds(List<KeptNode> kept) {
        Set<String> ids = new LinkedHashSet<>();
        for (KeptNode item : kept) {
            collectIdsRecursive(item.node(), ids);
        }
        return ids;
    }

    private static void collectIdsRecursive(JsonNode node, Set<String> ids) {
        String id = text(node.get("id"));
        if (id != null) {
            ids.add(id);
        }
        JsonNode children = node.get("children");
        if (children != null && children.isArray()) {
            for (JsonNode child : children) {
                collectIdsRecursive(child, ids);
            }
        }
    }

    private static void addDropIssue(List<StudioAiValidationIssue> issues, String path,
                                     String code, String message) {
        for (StudioAiValidationIssue existing : issues) {
            if (existing.path().equals(path) && existing.code().equals(code)) {
                return;
            }
        }
        issues.add(StudioAiValidationIssue.error(path, code, message,
                "修复父节点错误后重试，或删除依赖该父节点的子节点", FailureCategory.REFERENCE_INVALID));
    }

    private static String text(JsonNode node) {
        if (node == null || !node.isTextual()) {
            return null;
        }
        String value = node.textValue();
        return value.isBlank() ? null : value;
    }
}
