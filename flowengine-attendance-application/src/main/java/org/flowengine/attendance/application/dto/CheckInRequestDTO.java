package org.flowengine.attendance.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 打卡请求 DTO
 */
@Data
public class CheckInRequestDTO {

    /**
     * 打卡类型（1-上班打卡 2-下班打卡）
     */
    @NotBlank(message = "打卡类型不能为空")
    private String checkInType;

    /**
     * 数据来源（1-PC 2-手机）
     */
    @NotBlank(message = "数据来源不能为空")
    private String device;

    /**
     * 实际打卡地点
     */
    @NotBlank(message = "实际打卡地点不能为空")
    private String actualAddress;

    /**
     * 实际打卡经度
     */
    @NotNull(message = "实际打卡经度不能为空")
    private Double actualLongitude;

    /**
     * 实际打卡纬度
     */
    @NotNull(message = "实际打卡纬度不能为空")
    private Double actualLatitude;
}