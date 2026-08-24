package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户考勤统计 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "用户考勤统计")
public class UserStatisticsVO {

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "出勤天数")
    private Integer actualDays;

    @Schema(description = "出勤率")
    private Double attendanceRate;

    @Schema(description = "迟到次数")
    private Integer lateCount;

    @Schema(description = "早退次数")
    private Integer earlyCount;

    @Schema(description = "缺勤次数")
    private Integer absentCount;

    @Schema(description = "工作时长")
    private Double workHours;
}