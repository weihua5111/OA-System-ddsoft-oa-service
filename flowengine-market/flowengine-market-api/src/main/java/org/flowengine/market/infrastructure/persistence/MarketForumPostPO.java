package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 论坛帖子PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_forum_post")
public class MarketForumPostPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 帖子ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 帖子标题 */
    private String title;

    /** 帖子内容 */
    private String content;

    /** 所属分类：tech-技术交流/experience-经验分享/qa-问答/resource-资源共享 */
    private String category;

    /** 发帖用户ID */
    private String userId;

    /** 回复数量 */
    private Integer replyCount;

    /** 浏览数量 */
    private Integer viewCount;

    /** 点赞数量 */
    private Integer likeCount;

    /** 是否精华：0-否/1-是 */
    private String isEssence;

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
