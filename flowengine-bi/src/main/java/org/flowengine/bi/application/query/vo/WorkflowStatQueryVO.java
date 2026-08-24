package org.flowengine.bi.application.query.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 工作流统计聚合结果VO
 * <p>
 * 封装工作流（流程）统计查询的完整聚合结果，供 BI 仪表盘和报表使用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class WorkflowStatQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ========== 基础计数 ==========

    /** 流程实例总数 */
    private Long totalCount;

    /** 运行中流程数 */
    private Long runningCount;

    /** 已完成流程数 */
    private Long completedCount;

    /** 已取消流程数 */
    private Long cancelledCount;

    // ========== 效率数据 ==========

    /** 平均处理时长(小时) */
    private BigDecimal avgProcessTime;

    /** 最快处理时长(小时) */
    private BigDecimal minProcessTime;

    /** 最慢处理时长(小时) */
    private BigDecimal maxProcessTime;

    /** 按时完成率(%) */
    private BigDecimal onTimeRate;

    // ========== 维度聚合 ==========

    /** 按流程类型分组统计 */
    private Map<String, Long> byType;

    /** 按部门分组统计（仅取Top10） */
    private List<DeptStatItem> byDept;

    // ========== 趋势数据 ==========

    /** 按时间趋势数据 */
    private List<TrendItem> trend;

    // ========== 排名数据 ==========

    /** 流程排名（按发起数，仅取Top20） */
    private List<WorkflowRankingItem> ranking;

    // ========== 内部类 ==========

    @Data
    public static class DeptStatItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long deptId;
        private String deptName;
        private Long count;
        private Double percentage;
    }

    @Data
    public static class TrendItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String date;
        private Long count;
        private BigDecimal value;
        private BigDecimal chainRate;
        private BigDecimal yearOnYearRate;
    }

    @Data
    public static class WorkflowRankingItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String processDefinitionId;
        private String processName;
        private Long startCount;
        private BigDecimal avgProcessTime;
        private BigDecimal completionRate;
        private Integer rank;
    }
}
