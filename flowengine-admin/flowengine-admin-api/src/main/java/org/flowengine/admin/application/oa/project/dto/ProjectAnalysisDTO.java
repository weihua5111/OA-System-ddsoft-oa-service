package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目分析数据DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectAnalysisDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目总数 */
    private Integer totalProjects;

    /** 进行中项目数 */
    private Integer ongoingProjects;

    /** 已完成项目数 */
    private Integer completedProjects;

    /** 逾期项目数 */
    private Integer overdueProjects;

    /** 总任务数 */
    private Integer totalTasks;

    /** 已完成任务数 */
    private Integer completedTasks;

    /** 逾期任务数 */
    private Integer overdueTasks;

    /** 任务完成率 */
    private Double taskCompletionRate;

    /** 平均项目周期(天) */
    private Double avgProjectDuration;

    /** 成员总数 */
    private Integer totalMembers;
}
