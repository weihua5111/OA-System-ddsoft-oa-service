package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博评论实体 - 对应表 community_microblog_comment
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_microblog_comment")
public class MicroblogCommentEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 微博ID */
    private Long microblogId;

    /** 评论内容 */
    private String content;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 回复ID（回复某条评论） */
    private Long replyId;

    /** 回复用户名 */
    private String replyUserName;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
