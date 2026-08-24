package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 条件表达式保存请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "ConditionExpressionSaveRequest", description = "条件表达式保存请求")
public class ConditionExpressionSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "条件表达式列表")
    private List<ConditionExpressionDTO> expressions;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;
}
