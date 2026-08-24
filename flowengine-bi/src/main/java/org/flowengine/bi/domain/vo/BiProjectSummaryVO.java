package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * BI项目汇总视图对象
 * <p>
 * 与业务模块解耦的聚合视图，仅包含BI展示所需的字段
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiProjectSummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private Long projectId;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    private String projectName;

    /** 项目状态: 0-未开始 1-进行中 2-超期 3-已完成 4-已暂停 */
    private String status;

    /** 状态描述 */
    private String statusText;

    /** 项目进度(%) */
    private Integer progress;

    /** 任务总数 */
    private Integer taskCount;

    /** 已完成任务数 */
    private Integer completedCount;

    /** 超期任务数 */
    private Integer overdueCount;

    /** 完成率(%) */
    private Double completionRate;

    /** 负责人ID */
    private Long leaderId;

    /** 负责人名称 */
    private String leaderName;

    /** 负责人部门ID */
    private Long deptId;

    /** 负责人部门名称 */
    private String deptName;

    /** 创建时间 */
    private String createTime;

    /** 计划结束时间 */
    private String endTime;

    /** 延期天数 */
    private Integer delayedDays;

    /** 是否逾期 */
    private Boolean overdue;

    /** 关联工作流实例数 */
    private Long workflowInstanceCount;

    /** 项目排名(可选) */
    private Integer rank;
}
