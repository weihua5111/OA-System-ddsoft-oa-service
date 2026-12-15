package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM 群邀请链接持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImGroupInvite} 实体）。
 */
@Data
@TableName("im_group_invite")
public class ImGroupInvitePO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String id;
    private String groupId;
    private String token;
    /** 生成邀请的用户 ID（bigint，与 im_group_member.user_id 同口径） */
    private Long inviterId;
    private String inviterName;
    private LocalDateTime expireTime;
    /** 最大使用次数，0 表示不限次数 */
    private Integer maxUses;
    private Integer usedCount;
    private LocalDateTime createTime;
    private String tenantId;
}
