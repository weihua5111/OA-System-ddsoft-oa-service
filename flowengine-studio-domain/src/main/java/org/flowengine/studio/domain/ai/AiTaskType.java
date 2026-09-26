package org.flowengine.studio.domain.ai;

/**
 * Studio AI 任务类型。
 *
 * 任务类型在领域层固定，避免接口层通过大量布尔参数拼出不受控的行为。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
public enum AiTaskType {
    /** 根据描述生成可插入的完整页面或局部布局。 */
    UI_GENERATION,
    /** 根据上下文生成或改写文案。 */
    COPYWRITING
}
