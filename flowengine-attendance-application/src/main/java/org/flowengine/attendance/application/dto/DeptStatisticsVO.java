package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 部门考勤统计 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "部门考勤统计")
public class DeptStatisticsVO {

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "部门人数")
    private Integer userCount;

    @Schema(description = "出勤人数")
    private Integer actualCount;

    @Schema(description = "出勤率")
    private Double attendanceRate;

    @Schema(description = "迟到次数")
    private Integer lateCount;

    @Schema(description = "早退次数")
    private Integer earlyCount;

    @Schema(description = "缺勤次数")
    private Integer absentCount;
}