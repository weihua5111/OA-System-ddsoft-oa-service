package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 加签验证结果DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "加签验证结果")
public class StepSignVerifyDTO {
    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "是否可以加签")
    private Boolean canSign;

    @Schema(description = "是否为当前步骤办理人")
    private Boolean currentStepHandler;

    @Schema(description = "是否为加签人")
    private Boolean signUser;

    @Schema(description = "是否为流程发起人")
    private Boolean starter;

    @Schema(description = "验证消息")
    private String message;
}
