package org.flowengine.workflow.application.step.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 工作名称表达式DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowWorkNameExpressionDTO {
    private Long id;
    private String procId;
    private String expressionText;
    private String expressionName;
    private Boolean isDefault;
    private Long createUser;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}