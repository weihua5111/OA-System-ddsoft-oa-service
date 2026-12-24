package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 人机确认 / 人工审批 / 双人复核状态机（D1-03-02）。 */
@Data
@TableName("sys_action_hitl")
public class SysActionHitl implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "hitl_id", type = IdType.AUTO)
    private Long hitlId;
    private String tenantId;
    private Long invocationId;
    private String actionCode;
    private String risk;
    private String confirmCode;
    private String state;
    private Long firstApproverId;
    private Long secondApproverId;
    private LocalDateTime approve1At;
    private LocalDateTime approve2At;
    private LocalDateTime expireTime;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
