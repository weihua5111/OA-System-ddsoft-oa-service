package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 打卡请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "打卡请求DTO")
public class CheckinRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "打卡类型不能为空")
    @Schema(description = "打卡类型: 1-上班打卡, 2-下班打卡", required = true)
    private Integer checkinType;

    @Schema(description = "打卡位置")
    private String location;

    @Schema(description = "经度")
    private Double longitude;

    @Schema(description = "纬度")
    private Double latitude;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "设备信息")
    private String deviceInfo;
}
