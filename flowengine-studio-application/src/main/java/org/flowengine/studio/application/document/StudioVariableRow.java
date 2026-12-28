package org.flowengine.studio.application.document;

/**
 * STUDIO-AI-03-WP2：studio_variable 行映射视图（字段与前端 StudioVariableRecord 及表列一一对应）。
 * <p>
 * 真实表列：id / project_id / page_id / scope / name / value / value_type / sort_no / revision；
 * id 采用字符串承载文档变量 id（表主键为雪花 Long，落库集成时需按既有批量保存口径映射到 id/tempId）。
 * 20261227-chenweihua
 */
public record StudioVariableRow(
        String id,
        String projectId,
        String pageId,
        String scope,
        String name,
        String value,
        String valueType,
        int sortNo,
        int revision) {
}
