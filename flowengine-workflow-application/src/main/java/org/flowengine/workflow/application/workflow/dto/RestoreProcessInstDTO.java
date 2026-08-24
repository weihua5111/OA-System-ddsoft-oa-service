package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 恢复流程实例DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "恢复流程实例请求")
public class RestoreProcessInstDTO {
    @Schema(description = "流程实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "操作人ID")
    private String operatorId;
}
