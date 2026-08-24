package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 修改紧急程度请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "修改紧急程度请求")
public class ChangeUrgencyRequest {
    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "新紧急程度: general-普通, urgent-紧急, very_urgent-非常紧急")
    private String urgency;

    @Schema(description = "变更原因")
    private String reason;
}
