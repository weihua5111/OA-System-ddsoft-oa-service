package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS评论持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_comment")
public class FeCmsCommentPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 文档ID */
    private Long documentId;

    /** 文档类型 */
    private String documentType;

    /** 评论内容 */
    private String content;

    /** 回复内容 */
    private String replyContent;

    /** 回复人 */
    private String replyBy;

    /** 回复时间 */
    private String replyDate;

    /** 评论者IP */
    private String commentIp;

    /** 评论者UserAgent */
    private String userAgent;

    /** 删除标记: 0-正常 1-删除 2-待审核 */
    private String delFlag;

    /** 审核状态: 0-待审核 1-已审核 2-驳回 */
    private String auditStatus;

    /** 父评论ID */
    private Long parentId;

    /** 顶级评论ID */
    private Long topId;

    /** 点赞数 */
    private Integer likeCount;

    /** 反对数 */
    private Integer dislikeCount;
}