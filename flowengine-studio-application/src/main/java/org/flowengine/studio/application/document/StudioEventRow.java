package org.flowengine.studio.application.document;

/**
 * STUDIO-AI-03-WP2：studio_event 行映射视图（字段与前端 StudioEventRecord 及表列一一对应）。
 * <p>
 * 真实表列：id / project_id / page_id / node_id / scope / trigger / trigger_param / actions /
 * sort_no / enabled / revision；页面事件 scope='page' 且 nodeId=''，节点事件 scope='component' 且 nodeId=节点 id；
 * actions 为 JSON 文本；enabled 为 '1'/'0'。
 * 20261227-chenweihua
 */
public record StudioEventRow(
        String id,
        String projectId,
        String pageId,
        String nodeId,
        String scope,
        String trigger,
        String triggerParam,
        String actions,
        int sortNo,
        String enabled,
        int revision) {
}
