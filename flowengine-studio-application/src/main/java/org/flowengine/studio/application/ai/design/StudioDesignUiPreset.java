package org.flowengine.studio.application.ai.design;

/**
 * Studio 设计系统 UI Preset 可选项只读视图（来自前端 templates/uiPresets.ts，仅可序列化字段）。
 * 开发日期：2026-12-27
 */
public record StudioDesignUiPreset(
        String id,
        String group,
        String groupLabel,
        String label,
        String desc
) {
}
