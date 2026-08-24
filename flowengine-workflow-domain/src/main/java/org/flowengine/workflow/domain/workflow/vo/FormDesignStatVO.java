package org.flowengine.workflow.domain.workflow.vo;

/**
 * 表单设计统计VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public record FormDesignStatVO(
    /** 表单总数 */
    Long totalForms,
    /** 已发布数 */
    Long publishedForms,
    /** 草稿数 */
    Long draftForms,
    /** 总数字段数 */
    Long totalFields,
    /** 流程分析数据 */
    Object processAnalysisData,
    /** 人员效率数据 */
    Object personnelEfficiencyData,
    /** 单位分析数据 */
    Object unitAnalysisData
) {
    /**
     * 创建空统计
     */
    public static FormDesignStatVO empty() {
        return new FormDesignStatVO(0L, 0L, 0L, 0L, null, null, null);
    }
}
