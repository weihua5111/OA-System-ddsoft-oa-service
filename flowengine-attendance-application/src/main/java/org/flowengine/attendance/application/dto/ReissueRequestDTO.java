package org.flowengine.attendance.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/**
 * 补签申请请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "补签申请请求")
public class ReissueRequestDTO {

    @Schema(description = "用户ID")
    private String userId;

    @NotBlank(message = "补签类型不能为空")
    @Schema(description = "补签类型: CHECK_IN-补签到, CHECK_OUT-补签退")
    private String type;

    @NotBlank(message = "补签日期不能为空")
    @Schema(description = "补签日期")
    private LocalDate reissueDate;

    @Schema(description = "补签时间")
    private String reissueTime;

    @Schema(description = "补签原因")
    private String reason;

    @Schema(description = "附件URL")
    private String attachmentUrl;
}