package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改紧急程度DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "修改紧急程度请求")
public class ChangeUrgencyDTO {
    @Schema(description = "流程实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "紧急程度: general-一般, urgent-紧急, very_urgent-非常紧急")
    @NotBlank(message = "紧急程度不能为空")
    private String urgency;

    @Schema(description = "更改原因")
    private String reason;
}
