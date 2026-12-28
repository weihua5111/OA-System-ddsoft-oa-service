package org.flowengine.studio.domain.ai.generation;

/**
 * 批量模块生成中的页面跳转事件：from 页面 key（或 pageId 字符串）上的节点触发后跳转 to 页面 key。
 * 20261227-chenweihua STUDIO-AI-09 WP1
 */
public record DraftNavigationEvent(String from, String nodeId, String trigger, String to) {

    public DraftNavigationEvent {
        nodeId = nodeId == null ? "" : nodeId.trim();
        trigger = trigger == null || trigger.isBlank() ? "click" : trigger.trim();
    }
}
