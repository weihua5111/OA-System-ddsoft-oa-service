package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 流程统计VO
 */
@Data
public class FlowStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 饼图数据 */
    private List<PieChartItemVO> pieData;

    /** 柱状图数据 */
    private List<HistogramItemVO> histogramData;

    /** 流程总数 */
    private Integer totalCount;

    /** 审批中数量 */
    private Integer pendingCount;

    /** 已完成数量 */
    private Integer completedCount;

    /** 已驳回数量 */
    private Integer rejectedCount;

    /** 已撤回数量 */
    private Integer withdrawnCount;
}
