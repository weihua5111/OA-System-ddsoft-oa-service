package org.flowengine.attendance.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 外勤打卡请求 DTO
 */
@Data
public class OutsideCheckInRequestDTO {

    /**
     * 签到类型（1-出差 2-外出 3-其他）
     */
    @NotBlank(message = "签到类型不能为空")
    private String checkType;

    /**
     * 地点名称
     */
    @NotBlank(message = "地点名称不能为空")
    private String locationName;

    /**
     * 地点地址
     */
    @NotBlank(message = "地点地址不能为空")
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
     * 备注
     */
    private String remark;

    /**
     * 附件URL列表
     */
    private List<String> attachments;
}