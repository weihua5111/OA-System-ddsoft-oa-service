package org.flowengine.wiki.infrastructure.wiki.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 词条持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_wiki_article")
public class WikiArticlePO extends WikiBaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条标题 */
    private String entryTitle;

    /** 词条内容 */
    private String entryContent;

    /** 分类ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 标签(JSON数组) */
    private String tags;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 版本号 */
    private Integer version;

    /** 阅读次数 */
    private Integer readCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 收藏次数 */
    private Integer favoriteCount;

    /** 状态: draft-草稿 published-已发布 deleted-已删除 */
    private String status;

    /** 审核状态: pending-待审核 approved-已通过 rejected-已拒绝 */
    private String auditStatus;

    /** 是否置顶: 0-否 1-是 */
    private String topStatus;

    /** 是否精华: 0-否 1-是 */
    private String essenceStatus;

    /** 删除标记 */
    private String delFlag;
}
