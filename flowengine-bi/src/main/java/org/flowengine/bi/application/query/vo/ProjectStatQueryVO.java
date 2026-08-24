package org.flowengine.bi.application.query.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 项目统计聚合结果VO
 * <p>
 * 封装项目统计查询的完整聚合结果，供 BI 仪表盘和报表使用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectStatQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ========== 基础计数 ==========

    /** 项目总数 */
    private Long totalCount;

    /** 正常项目数 */
    private Long normalCount;

    /** 延期项目数 */
    private Long delayedCount;

    /** 已完成项目数 */
    private Long completedCount;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 准时率(%) */
    private BigDecimal onTimeRate;

    /** 平均进度(%) */
    private BigDecimal avgProgress;

    // ========== 维度聚合 ==========

    /** 按状态分组统计 */
    private Map<String, Long> byStatus;

    /** 按部门分组统计（仅取Top10） */
    private List<DeptStatItem> byDept;

    // ========== 趋势数据 ==========

    /** 按时间趋势数据 */
    private List<TrendItem> trend;

    // ========== 排名数据 ==========

    /** 项目排名（按完成率，仅取Top20） */
    private List<ProjectRankingItem> ranking;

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
    public static class ProjectRankingItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long projectId;
        private String projectName;
        private String leaderName;
        private BigDecimal completionRate;
        private Integer delayedDays;
        private Integer rank;
    }
}
