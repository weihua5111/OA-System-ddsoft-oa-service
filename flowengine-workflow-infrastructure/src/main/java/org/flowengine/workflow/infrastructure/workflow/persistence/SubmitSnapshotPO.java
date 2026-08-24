package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fe_wf_submit_snapshot")
public class SubmitSnapshotPO {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String instId;
    private String taskId;
    private String stepId;
    private String userId;
    private String action;
    private String beforeJson;
    private String afterJson;
    private String dbStateJson;
    private Boolean healthy;
    private String issues;
    private LocalDateTime createdAt;
}