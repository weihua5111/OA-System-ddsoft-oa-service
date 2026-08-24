package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤实例持久化对象
 */
@Data
@TableName("fe_wf_step_instance")
public class StepInstancePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String stepInstanceId;
    private String processInstanceId;
    private String stepDefinitionId;
    private String stepName;
    private String assignee;
    private String owner;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private LocalDateTime claimTime;
    private LocalDateTime completeTime;
    private String comment;
    private String opinion;
    private String attachment;
    private String formData;
    private String outcome;
    private Integer duration;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
