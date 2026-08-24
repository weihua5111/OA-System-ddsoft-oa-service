package org.flowengine.bi.application.query.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 任务统计聚合结果VO
 * <p>
 * 封装任务统计查询的完整聚合结果，供 BI 仪表盘和报表使用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskStatQueryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ========== 基础计数 ==========

    /** 任务总数 */
    private Long totalCount;

    /** 待办任务数（状态1+2） */
    private Long todoCount;

    /** 进行中任务数（状态3） */
    private Long inProgressCount;

    /** 已完成任务数（状态5） */
    private Long completedCount;

    /** 超期任务数 */
    private Long overdueCount;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 平均完成时长(小时) */
    private BigDecimal avgCompleteTime;

    // ========== 维度聚合 ==========

    /** 按状态分组统计 */
    private Map<String, Long> byStatus;

    /** 按优先级分组统计 */
    private Map<String, Long> byPriority;

    /** 按部门分组统计（仅取Top10） */
    private List<DeptStatItem> byDept;

    /** 按用户分组统计（仅取Top20） */
    private List<UserStatItem> byUser;

    // ========== 趋势数据 ==========

    /** 按时间趋势数据 */
    private List<TrendItem> trend;

    // ========== 排名数据 ==========

    /** 任务完成数排名（按执行人聚合，仅取Top20） */
    private List<TaskRankingItem> taskRanking;

    /** 个人效率分析（仅取Top50） */
    private List<UserEfficiencyItem> userEfficiency;

    /** 团队工作量分析 */
    private List<TeamWorkloadItem> teamWorkload;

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
    public static class UserStatItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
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
    public static class TaskRankingItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private Long completedCount;
        private Long overdueCount;
        private Integer rank;
    }

    @Data
    public static class UserEfficiencyItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long userId;
        private String userName;
        private Long deptId;
        private String deptName;
        private Long totalTaskCount;
        private Long completedTaskCount;
        private Long overdueTaskCount;
        private BigDecimal avgCompleteTime;
        private BigDecimal completionRate;
        private BigDecimal onTimeRate;
        private BigDecimal efficiencyScore;
    }

    @Data
    public static class TeamWorkloadItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long deptId;
        private String deptName;
        private Integer memberCount;
        private Long totalTaskCount;
        private Long inProgressCount;
        private Long completedCount;
        private Long overdueCount;
        private BigDecimal avgWorkload;
        private String workloadLevel;
    }
}
