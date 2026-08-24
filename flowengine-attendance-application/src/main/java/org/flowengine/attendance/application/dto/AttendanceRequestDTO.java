package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考勤请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "考勤签到请求")
public class AttendanceRequestDTO {

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "签到类型: CHECK_IN-签到, CHECK_OUT-签退")
    private String type;

    @Schema(description = "签到地点纬度")
    private Double latitude;

    @Schema(description = "签到地点经度")
    private Double longitude;

    @Schema(description = "签到地点名称")
    private String locationName;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "签到时间 (系统自动获取，可手动指定)")
    private LocalDateTime checkTime;
}