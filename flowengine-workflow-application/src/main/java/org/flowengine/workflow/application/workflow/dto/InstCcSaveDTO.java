package org.flowengine.workflow.application.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 抄送保存DTO
 * 
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstCcSaveDTO {
    /** 流程实例ID */
    @NotBlank(message = "实例ID不能为空")
    private String instId;
    
    /** 步骤ID */
    private String stepId;
    
    /** 步骤名称 */
    private String stepName;
    
    /** 任务ID */
    private String taskId;
    
    /** 抄送人ID（发起抄送的人） */
    private String ccFormUserId;
    
    /** 被抄送人ID */
    @NotBlank(message = "被抄送人ID不能为空")
    private String ccUserId;
    
    /** 操作人 */
    private String operator;
    
    /** 抄送意见 */
    private String opinion;
    
    /** 抄送时间 */
    private LocalDateTime ccTime;
}