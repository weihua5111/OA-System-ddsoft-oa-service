package org.flowengine.attendance.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 考勤规则请求 DTO
 */
@Data
public class AttendanceRuleRequestDTO {

    /**
     * 主键ID（更新时必填）
     */
    private Long id;

    /**
     * 规则名称
     */
    @NotBlank(message = "规则名称不能为空")
    private String ruleName;

    /**
     * 上班时间（如：09:00:00）
     */
    @NotBlank(message = "上班时间不能为空")
    private String workStartTime;

    /**
     * 下班时间（如：18:00:00）
     */
    @NotBlank(message = "下班时间不能为空")
    private String workEndTime;

    /**
     * 允许迟到时间（分钟）
     */
    @NotNull(message = "允许迟到时间不能为空")
    private Integer lateAllowMinutes;

    /**
     * 允许早退时间（分钟）
     */
    @NotNull(message = "允许早退时间不能为空")
    private Integer earlyLeaveAllowMinutes;

    /**
     * 是否启用（0-否 1-是）
     */
    private String enable;

    /**
     * 考勤组ID
     */
    @NotNull(message = "考勤组ID不能为空")
    private Long groupId;

    /**
     * 备注
     */
    private String remark;
}