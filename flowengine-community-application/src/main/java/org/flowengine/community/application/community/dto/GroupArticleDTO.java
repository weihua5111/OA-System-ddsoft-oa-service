package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小组文章 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class GroupArticleDTO {

    /**
     * 关联ID
     */
    private Long id;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 文章ID
     */
    private Long articleId;

    /**
     * 文章标题
     */
    private String articleTitle;

    /**
     * 文章封面
     */
    private String articleCover;

    /**
     * 投稿用户ID
     */
    private String userId;

    /**
     * 投稿用户名称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 审核状态：0-待审核 1-已通过 2-已拒绝
     */
    private String auditStatus;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 审核人名称
     */
    private String auditorName;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 审核备注
     */
    private String auditRemark;

    /**
     * 是否置顶
     */
    private String topFlag;

    /**
     * 是否推荐
     */
    private String recommendFlag;

    /**
     * 投稿时间
     */
    private LocalDateTime createTime;
}
