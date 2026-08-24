package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 更新工作名称DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "更新工作名称请求")
public class UpdateWorkNameDTO {
    @Schema(description = "流程实例ID")
    @NotBlank(message = "实例ID不能为空")
    private String instId;

    @Schema(description = "新的工作名称")
    @NotBlank(message = "工作名称不能为空")
    private String workName;
}
