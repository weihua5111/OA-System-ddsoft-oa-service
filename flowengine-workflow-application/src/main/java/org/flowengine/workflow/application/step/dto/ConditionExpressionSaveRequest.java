package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 条件表达式保存请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "ConditionExpressionSaveRequest", description = "条件表达式保存请求")
public class ConditionExpressionSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "条件表达式列表")
    private List<ConditionExpressionDTO> expressions;
}
