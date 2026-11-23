package org.flowengine.workai.application.dto;

/**
 * 前端模型下拉用的视图（不含任何凭证字段）。
 *
 * <p>{@code key} 是「供应商键:模型名」，前端选中后原样回传；这样同一端点下的多个模型
 * 能被唯一识别，而前端不需要理解供应商的层次结构。
 */
public record WaModelView(
        String key,
        String label,
        String providerKey,
        String providerName,
        String description,
        boolean available) {
}
