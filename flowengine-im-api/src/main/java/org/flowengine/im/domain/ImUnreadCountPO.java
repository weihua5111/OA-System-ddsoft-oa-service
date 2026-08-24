package org.flowengine.im.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM未读消息计数实体类
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_unread_count")
public class ImUnreadCountPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long userId;

    /** 会话未读消息数 */
    private Integer sessionUnreadCount;

    /** 消息未读计数 */
    private Integer messageUnreadCount;

    /** 总未读消息数 */
    private Integer totalUnreadCount;

    /** 最后会话ID */
    private String lastSessionId;

    /** 最后更新时间 */
    private LocalDateTime lastUpdateTime;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
