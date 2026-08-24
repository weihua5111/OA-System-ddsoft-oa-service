package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程任务持久化对象
 */
@Data
@TableName("fe_wf_task")
public class TaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String taskId;
    private String name;
    private String description;
    private String processInstanceId;
    private String definitionKey;
    private String executionId;
    private String assignee;
    private String owner;
    private String candidateUser;
    private String candidateGroup;
    private String priority;
    private String category;
    private LocalDateTime createTime;
    private LocalDateTime dueDate;
    private LocalDateTime claimTime;
    private String suspensionState;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime2;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
