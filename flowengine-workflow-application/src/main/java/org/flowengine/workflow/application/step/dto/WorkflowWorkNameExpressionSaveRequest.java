package org.flowengine.workflow.application.step.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保存工作名称表达式请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowWorkNameExpressionSaveRequest {
    private Long id;
    private String procId;
    private String expressionText;
    private String expressionName;
    private Boolean isDefault;
}