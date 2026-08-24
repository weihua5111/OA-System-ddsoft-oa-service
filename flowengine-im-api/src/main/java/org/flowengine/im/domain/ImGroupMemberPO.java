package org.flowengine.im.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM Group Member Entity
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_group_member")
public class ImGroupMemberPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String groupId;

    private Long userId;

    private String userName;

    private String avatar;

    private String nickname;

    private Long deptId;

    private String deptName;

    private String role;

    private String joinType;

    private LocalDateTime joinTime;

    private LocalDateTime lastSpeakTime;

    private Integer speakCount;

    private LocalDateTime muteEndTime;

    private String isInGroup;

    private String isRead;

    private String lastReadMessageId;

    private Integer unreadCount;

    private String extData;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private String remark;
}