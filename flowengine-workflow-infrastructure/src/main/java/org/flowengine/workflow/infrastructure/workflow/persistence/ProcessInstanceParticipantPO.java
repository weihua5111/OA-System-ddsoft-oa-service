package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例参与者持久化对象
 */
@Data
@TableName("fe_wf_instance_participant")
public class ProcessInstanceParticipantPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String instanceId;
    private String userId;
    private String participantType;
    private String participantRole;
    private String createBy;
    private LocalDateTime createTime;
    private Integer delFlag;
}
