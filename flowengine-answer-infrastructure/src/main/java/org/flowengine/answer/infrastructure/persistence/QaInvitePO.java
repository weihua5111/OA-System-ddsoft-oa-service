package org.flowengine.answer.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261126-chenweihua
 * 邀请回答持久化对象（qa_invite）——字段与 V20261126_01 迁移列一一对应。
 * (question_id, invitee_id) 局部唯一防重复邀请；status=pending/answered。
 */
@Data
@Accessors(chain = true)
@TableName("qa_invite")
public class QaInvitePO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long questionId;

    private Long inviterId;

    private Long inviteeId;

    /** pending（待回答）/ answered（已回答） */
    private String status;

    private String tenantId;

    /** 逻辑删除标记 char(1)：0 存在 / 1 删除 */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
