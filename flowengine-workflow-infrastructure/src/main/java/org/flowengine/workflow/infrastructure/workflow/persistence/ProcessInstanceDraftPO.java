package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例草稿持久化对象
 */
@Data
@TableName("fe_wf_instance_draft")
public class ProcessInstanceDraftPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String definitionKey;
    private String businessKey;
    private String formData;
    private String draftData;
    private String createUser;
    private Long tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
