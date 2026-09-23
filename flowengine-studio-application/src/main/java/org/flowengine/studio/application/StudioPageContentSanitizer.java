package org.flowengine.studio.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

/**
 * 页面 content JSON 落库前剔除运行期事件/变量（文档 34 §11.5 / 审计 B5-①）。
 * <p>
 * 权威源已是 {@code studio_event} / {@code studio_variable}；content 再嵌会双写漂移。
 * 前端 omit 仍可能被旧客户端绕过，服务端保存时再 strip 一层。
 * <p>
 * 解析失败则原样返回（不挡保存）。20260923-chenweihua
 *
 * @author chenweihua
 */
@Slf4j
final class StudioPageContentSanitizer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private StudioPageContentSanitizer() {
    }

    /**
     * @param content 页面 content 原文；null/空白原样返回
     * @return 去掉页级 events/variables 与节点树 events 后的 JSON；无变更可返回原串
     */
    static String stripRuntimeEvents(String content) {
        if (content == null || content.isBlank()) {
            return content;
        }
        // 热路径：干净页（FE 已 omit）不含键名则跳过整树 parse。20260923-chenweihua
        if (!content.contains("\"events\"") && !content.contains("\"variables\"")) {
            return content;
        }
        try {
            JsonNode root = MAPPER.readTree(content);
            if (!(root instanceof ObjectNode object)) {
                return content;
            }
            boolean changed = false;
            if (object.remove("events") != null) {
                changed = true;
            }
            if (object.remove("variables") != null) {
                changed = true;
            }
            JsonNode nodes = object.get("nodes");
            if (nodes instanceof ArrayNode array && stripNodeEvents(array)) {
                changed = true;
            }
            // 兼容旧字段名 components
            JsonNode components = object.get("components");
            if (components instanceof ArrayNode array && stripNodeEvents(array)) {
                changed = true;
            }
            if (!changed) {
                return content;
            }
            return MAPPER.writeValueAsString(object);
        } catch (Exception e) {
            log.warn("[StudioPage] content strip 跳过（JSON 无法解析）: {}", e.toString());
            return content;
        }
    }

    /** @return 是否删过任何 events */
    private static boolean stripNodeEvents(ArrayNode nodes) {
        boolean changed = false;
        for (JsonNode node : nodes) {
            if (!(node instanceof ObjectNode object)) {
                continue;
            }
            if (object.remove("events") != null) {
                changed = true;
            }
            JsonNode children = object.get("children");
            if (children instanceof ArrayNode childArr && stripNodeEvents(childArr)) {
                changed = true;
            }
        }
        return changed;
    }
}
