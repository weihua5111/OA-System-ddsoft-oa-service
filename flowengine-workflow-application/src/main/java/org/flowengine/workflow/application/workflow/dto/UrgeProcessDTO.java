package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 催办流程DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "催办流程请求")
public class UrgeProcessDTO {
    @Schema(description = "流程实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "被催办人ID（单用户催办时使用）")
    private String userId;

    @Schema(description = "催办消息内容")
    private String message;

    @Schema(description = "催办类型: SINGLE-单独催办一人, ALL-催办全部待办人")
    private String urgeType;
}
