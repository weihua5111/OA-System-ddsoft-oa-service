package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 任务验收单映射，记录人工验收结论与评语。 */
@Data
@TableName("collab_task_acceptance")
public class CollabTaskAcceptance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;
    private String mode;
    private String acceptanceItems;
    private Integer result;
    private Integer score;
    private String comment;
    private Long approverId;
    private String approverName;
    private Integer passCount;
    private Integer requiredCount;
    private LocalDateTime approveTime;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String tenantId;
}
