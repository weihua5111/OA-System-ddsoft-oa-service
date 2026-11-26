package org.flowengine.answer.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邀请回答记录。
 * 20261126-chenweihua：纯 POJO，字段与 qa_invite 迁移列一一对应；
 * (question_id, invitee_id) 局部唯一防重复邀请，status=pending/answered。
 */
@Data
public class QaInvite implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long questionId;

    private Long inviterId;

    private Long inviteeId;

    /** pending（待回答）/ answered（已回答） */
    private String status;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
