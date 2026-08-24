package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例持久化对象
 */
@Data
@TableName("fe_wf_process_instance")
public class ProcessInstancePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String instanceId;
    private String definitionId;
    private String definitionKey;
    private String businessKey;
    private String name;
    private String description;
    private String status;
    private String startUserId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String endActivityId;
    private String cancelReason;
    private String cancelUserId;
    private String variables;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
}
