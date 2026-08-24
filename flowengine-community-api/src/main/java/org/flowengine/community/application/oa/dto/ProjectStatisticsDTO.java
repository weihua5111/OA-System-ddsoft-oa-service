package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 项目统计DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "项目统计DTO")
public class ProjectStatisticsDTO {
    @Schema(description = "总项目数") private int totalProjects;
    @Schema(description = "进行中项目数") private int inProgressProjects;
    @Schema(description = "已完成项目数") private int completedProjects;
    @Schema(description = "本月新增项目数") private int newProjectsThisMonth;
    @Schema(description = "总任务数") private int totalTasks;
    @Schema(description = "完成的任务数") private int completedTasks;
    @Schema(description = "逾期任务数") private int overdueTasks;
    @Schema(description = "总成员数") private int totalMembers;
}