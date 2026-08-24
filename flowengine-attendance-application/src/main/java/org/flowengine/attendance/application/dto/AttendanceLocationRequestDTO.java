package org.flowengine.attendance.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 考勤地点请求 DTO
 */
@Data
public class AttendanceLocationRequestDTO {

    /**
     * 主键ID（更新时必填）
     */
    private Long id;

    /**
     * 地点名称
     */
    @NotBlank(message = "地点名称不能为空")
    private String locName;

    /**
     * 详细地址
     */
    @NotBlank(message = "详细地址不能为空")
    private String address;

    /**
     * 经度
     */
    @NotNull(message = "经度不能为空")
    private Double longitude;

    /**
     * 纬度
     */
    @NotNull(message = "纬度不能为空")
    private Double latitude;

    /**
     * 打卡范围（米）
     */
    @NotNull(message = "打卡范围不能为空")
    private Integer checkRadius;

    /**
     * 是否允许范围外打卡（0-否 1-是）
     */
    private String allowOutside;

    /**
     * 备注
     */
    private String remark;

    /**
     * 关联用户ID列表
     */
    private List<Long> userIds;
}