package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组文章表
 * <p>
 * 存储文章与小组的关联关系及审核状态
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_article")
public class CommunityGroupArticlePO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 文章ID
     */
    private Long articleId;

    /**
     * 投稿用户ID
     */
    private String userId;

    /**
     * 投稿用户名称
     */
    private String userName;

    /**
     * 审核状态：0-待审核 1-已通过 2-已拒绝
     */
    private String auditStatus;

    /**
     * 审核人ID
     */
    private String auditorId;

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
     * 是否置顶：0-否 1-是
     */
    private String topFlag;

    /**
     * 置顶排序
     */
    private Integer topSort;

    /**
     * 是否推荐：0-否 1-是
     */
    private String recommendFlag;
}
