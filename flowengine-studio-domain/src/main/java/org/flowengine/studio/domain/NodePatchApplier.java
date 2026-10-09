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
 *
 * 20261009-chenweihua：upserts/view 的入参类型从 Jackson 的 JsonNode 改成 **JSON 字符串**。
 * 起因是跨Jackson 大版本：请求体走 Spring 消息转换器（Boot 4 = Jackson 3 / tools.jackson），
 * 而本类内部是 Jackson 2（com.fasterxml）+ 自己的 ObjectMapper。若让 Jackson 3 的节点流进来，
 * Jackson 2 的树里混着别家节点，add/set 时必然抛 ClassCastException；
 * 反之把本类整体迁到 Jackson 3 又会牵动这一整套只为本工具服务的解析代码。
 * 边界上传字符串、内部自己 readTree，是唯一两侧都不用改的解法：
 * 领域层从此不依赖任何 Jackson 版本，上层怎么反序列化都与它无关。
 * 语义不变：字符串承载的仍是同一段节点 JSON，deepCopy 等价于重新解析出的独立节点。
 */
public final class NodePatchApplier {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private NodePatchApplier() {
    }

    /**
     * 把补丁合入页面 content 字符串，返回合并后的新content 字符串。
     *
     * @param content 已有页面 content（JSON 字符串；顶层 nodes 数组承载组件）
     * @param upsertsJson 新增 + 字段有变的完整节点，JSON 数组字符串；每个元素须带非空 id
     * @param deletes 被删节点 id 集合
     * @return 合并后的 content 字符串
     * @throws IllegalArgumentException content 无法解析为对象 / upserts 含无 id 节点 / deletes 含空 id
     */
    public static String apply(String content, List<String> upsertsJson, Set<String> deletes) {
        return apply(content, upsertsJson, deletes, null);
    }

    /**
     * 同上，另支持可选视口覆盖。
     *
     * @param viewJson 画布视口 {x,y,zoom} 的 JSON 对象字符串；null 表示本次补丁不动视口（顶层 view 原样保留）
     * @throws IllegalArgumentException view 非 JSON 对象
     */
    public static String apply(String content, List<String> upsertsJson, Set<String> deletes, String viewJson) {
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

        // 顶层字段权威名是 nodes；兼容旧字段名 components（与StudioPageContentSanitizer 同口径）。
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
        //入参是 JSON 字符串（见类注释的跨版本说明），逐个解析成独立节点再入树，
        // 保证树里只有 Jackson 2 自己的节点类型。
        for (String upsertJson : upsertsJson) {
            JsonNode upsert = parseUpsert(upsertJson);
            if (!upsert.isObject() || !upsert.hasNonNull("id")) {
                throw new IllegalArgumentException("补丁节点缺少 id，无法合入");
            }
            String id = upsert.get("id").asText();
            boolean replaced = false;
            for (int i = 0; i < kept.size(); i++) {
                if (id.equals(kept.get(i).path("id").asText())) {
                    kept.set(i, upsert);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                kept.add(upsert);
            }
        }

        if (viewJson != null) {
            JsonNode view = parseUpsert(viewJson);
            if (!view.isObject()) {
                throw new IllegalArgumentException("补丁的 view 必须是 JSON 对象");
            }
            root.set("view", view);
        }
        root.set("nodes", kept);
        return root.toString();
    }

    /** 解析一段补丁 JSON；非法 JSON 统一转成IllegalArgumentException，避免上层见到原始 Jackson 异常 */
    private static JsonNode parseUpsert(String json) {
        try {
            JsonNode node = MAPPER.readTree(json);
            if (node == null) {
                throw new IllegalArgumentException("补丁节点不是合法 JSON");
            }

            return node;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("补丁节点解析失败: " + e.getMessage(), e);
        }
    }
}
