package org.flowengine.studio.domain;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Set;

/**
 * 页面内容按 id 差分的合并工具（方案 (b)：保存链路瘦身）。
 *
 * 契约：前端只传「新增/变更的完整节点（upserts）」与「被删节点 id（deletes）」，
 * 本工具把二者按 id 合入已有 content 的 nodes 数组 —— 先删 deletes，再按 id 替换或追加
 * upserts；其余顶层字段（comments/background/guides 等）原样保留，绝不动。
 * `view`（画布视口）是例外：视口提交去重后 pan/zoom 只改内存不触发保存，
 * 若 patch 协议带不上 view，服务端会保留旧视口（用户视口丢失）；故 view 有变时
 * 随 patch 可选携带，非 null 时覆盖顶层 view，null 时不动。20261006-chenweihua
 *
 * 为什么按 id 而不是下标：content 的 nodes 是扁平数组，树靠 parentId 表达、渲染按 zIndex
 * 排序，数组顺序不语义化 ⇒ 按 id 差分确定且不漏，重排不构成内容差异。
 *
 * 纯静态、无状态，便于单测；与 CollabApplier 不同，它不重算布局、不封格，只做最朴素的
 * 增删替换 —— 这里的输入来自前端序列化的完整节点，结构就是最终形状，无需再加工。
 *
 * 20261006-chenweihua
 */
public final class NodePatchApplier {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private NodePatchApplier() {
    }

    /**
     * 把补丁合入页面 content 字符串，返回合并后的新 content 字符串。
     *
     * @param content 已有页面 content（JSON 字符串；顶层 nodes 数组承载组件）
     * @param upserts 新增 + 字段有变的完整节点（Jackson JsonNode，每个须带非空 id）
     * @param deletes 被删节点 id 集合
     * @return 合并后的 content 字符串
     * @throws IllegalArgumentException content 无法解析为对象 / upserts 含无 id 节点 / deletes 含空 id
     */
    public static String apply(String content, List<JsonNode> upserts, Set<String> deletes) {
        return apply(content, upserts, deletes, null);
    }

    /**
     * 同上，另支持可选视口覆盖。
     *
     * @param view 画布视口 {x,y,zoom}；null 表示本次补丁不动视口（顶层 view 原样保留）
     * @throws IllegalArgumentException view 非 JSON 对象
     */
    public static String apply(String content, List<JsonNode> upserts, Set<String> deletes, JsonNode view) {
        ObjectNode root;
        try {
            JsonNode parsed = MAPPER.readTree(content);
            if (parsed == null || !parsed.isObject()) {
                throw new IllegalArgumentException("页面内容不是 JSON 对象，无法差分合并");
            }
            root = (ObjectNode) parsed;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("页面内容解析失败，无法差分合并: " + e.getMessage(), e);
        }

        // 顶层字段权威名是 nodes；兼容旧字段名 components（与 StudioPageContentSanitizer 同口径）。
        JsonNode nodesNode = root.has("nodes") ? root.get("nodes") : root.get("components");
        ArrayNode nodes = nodesNode instanceof ArrayNode
                ? (ArrayNode) nodesNode
                : JsonNodeFactory.instance.arrayNode();

        // 1) 先删 deletes
        ArrayNode kept = JsonNodeFactory.instance.arrayNode();
        Set<String> delIds = deletes == null ? Set.of() : deletes;
        for (JsonNode node : nodes) {
            if (delIds.contains(node.path("id").asText())) {
                continue;
            }
            kept.add(node);
        }

        // 2) 再按 id 替换或追加 upserts
        for (JsonNode upsert : upserts) {
            if (!upsert.isObject() || !upsert.hasNonNull("id")) {
                throw new IllegalArgumentException("补丁节点缺少 id，无法合入");
            }
            String id = upsert.get("id").asText();
            boolean replaced = false;
            for (int i = 0; i < kept.size(); i++) {
                if (id.equals(kept.get(i).path("id").asText())) {
                    kept.set(i, upsert.deepCopy());
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                kept.add(upsert.deepCopy());
            }
        }

        if (view != null) {
            if (!view.isObject()) {
                throw new IllegalArgumentException("补丁的 view 必须是 JSON 对象");
            }
            root.set("view", view.deepCopy());
        }
        root.set("nodes", kept);
        return root.toString();
    }
}
