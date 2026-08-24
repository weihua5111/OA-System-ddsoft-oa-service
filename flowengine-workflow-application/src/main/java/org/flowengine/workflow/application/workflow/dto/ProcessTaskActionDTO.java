package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 流程任务操作DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程任务操作参数")
public class ProcessTaskActionDTO {
    @Schema(description = "任务ID")
    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    @Schema(description = "操作类型: approve-通过, reject-驳回, back-退回, transfer-转办, delegate-委托, cancel-取消")
    @NotBlank(message = "操作类型不能为空")
    private String actionType;

    @Schema(description = "审批意见")
    private String opinion;

    @Schema(description = "审批结果")
    private String approvalResult;

    @Schema(description = "下一节点ID")
    private String nextStepId;

    @Schema(description = "下一节点办理人用户ID")
    private String targetUserId;

    @Schema(description = "下一节点办理人用户ID列表（多个用逗号分隔）")
    private String[] targetUserIds;

    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    @Schema(description = "表单数据")
    private Map<String, Object> formData;

    @Schema(description = "退回目标节点ID（退回时必填）")
    private String backToTaskId;

    @Schema(description = "转办目标用户ID")
    private String transferTo;

    @Schema(description = "委托目标用户ID")
    private String delegateTo;

    @Schema(description = "附件列表")
    private List<Map<String, Object>> attachments;
}
