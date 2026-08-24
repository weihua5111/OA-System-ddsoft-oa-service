package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 活动报名 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "活动报名DTO")
public class ActivityRegistrationDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "活动ID不能为空")
    @Schema(description = "活动ID")
    private Long activityId;

    @Schema(description = "报名信息")
    private String registrationInfo;

    @Schema(description = "联系方式")
    private String contactInfo;

    @Schema(description = "备注")
    private String remark;
}