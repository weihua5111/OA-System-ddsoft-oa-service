package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 考勤统计 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "考勤统计信息")
public class AttendanceStatisticsVO {

    @Schema(description = "统计开始日期")
    private String startDate;

    @Schema(description = "统计结束日期")
    private String endDate;

    @Schema(description = "应出勤天数")
    private Integer totalDays;

    @Schema(description = "实际出勤天数")
    private Integer actualDays;

    @Schema(description = "迟到次数")
    private Integer lateCount;

    @Schema(description = "早退次数")
    private Integer earlyCount;

    @Schema(description = "缺勤次数")
    private Integer absentCount;

    @Schema(description = "请假天数")
    private Double leaveDays;

    @Schema(description = "正常次数")
    private Integer normalCount;

    @Schema(description = "出勤率")
    private Double attendanceRate;

    @Schema(description = "平均工作时长")
    private Double avgWorkHours;

    @Schema(description = "加班时长")
    private Double overtimeHours;

    @Schema(description = "部门统计列表")
    private List<DeptStatisticsVO> deptStatistics;

    @Schema(description = "个人统计列表")
    private List<UserStatisticsVO> userStatistics;
}