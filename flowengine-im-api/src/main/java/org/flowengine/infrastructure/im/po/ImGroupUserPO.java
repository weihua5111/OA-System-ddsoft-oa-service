package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组成员PO
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_group_user")
public class ImGroupUserPO extends org.flowengine.im.domain.BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String groupId;

    private Long userId;

    private String userName;

    private String role;

    private String isInGroup;

    private LocalDateTime joinTime;

    private LocalDateTime leaveTime;
}