package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 考勤统计查询 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "考勤统计查询条件")
public class AttendanceStatQueryDTO {

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;

    @Schema(description = "用户ID (个人统计)")
    private String userId;
}