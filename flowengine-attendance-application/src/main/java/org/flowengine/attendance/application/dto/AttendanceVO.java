package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 考勤记录 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "考勤记录")
public class AttendanceVO {

    @Schema(description = "记录ID")
    private String id;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "考勤日期")
    private LocalDate attendanceDate;

    @Schema(description = "上班时间")
    private LocalDateTime checkInTime;

    @Schema(description = "下班时间")
    private LocalDateTime checkOutTime;

    @Schema(description = "上班状态: NORMAL-正常, LATE-迟到, EARLY-早退, ABSENT-缺勤")
    private String checkInStatus;

    @Schema(description = "下班状态")
    private String checkOutStatus;

    @Schema(description = "上班备注")
    private String checkInRemark;

    @Schema(description = "下班备注")
    private String checkOutRemark;

    @Schema(description = "考勤类型: NORMAL-正常, REISSUE-补签, LEAVE-请假")
    private String attendanceType;

    @Schema(description = "工作时长(小时)")
    private Double workHours;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}