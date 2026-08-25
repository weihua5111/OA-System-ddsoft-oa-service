package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 论坛回复PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_forum_reply")
public class MarketForumReplyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 回复ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 所属帖子ID */
    private String postId;

    /** 回复内容 */
    private String content;

    /** 回复用户ID */
    private String userId;

    /** 点赞数量 */
    private Integer likeCount;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableLogic
    private Integer delFlag;
}
