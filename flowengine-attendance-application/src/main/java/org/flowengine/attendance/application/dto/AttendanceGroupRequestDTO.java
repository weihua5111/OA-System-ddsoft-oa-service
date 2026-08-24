package org.flowengine.attendance.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 考勤组请求 DTO
 */
@Data
public class AttendanceGroupRequestDTO {

    /**
     * 主键ID（更新时必填）
     */
    private Long id;

    /**
     * 考勤组名称
     */
    @NotBlank(message = "考勤组名称不能为空")
    private String groupName;

    /**
     * 开始时间（如：09:00:00）
     */
    @NotBlank(message = "开始时间不能为空")
    private String startTime;

    /**
     * 结束时间（如：18:00:00）
     */
    @NotBlank(message = "结束时间不能为空")
    private String endTime;

    /**
     * 是否启用（0-否 1-是）
     */
    private String enable;

    /**
     * 关联用户ID列表
     */
    private List<Long> userIds;
}