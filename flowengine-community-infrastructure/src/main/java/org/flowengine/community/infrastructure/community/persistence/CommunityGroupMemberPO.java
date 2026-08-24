package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组成员表
 * <p>
 * 存储小组成员的关联关系
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_member")
public class CommunityGroupMemberPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 成员身份：1-创建者 2-管理员 3-普通成员
     */
    private String identity;

    /**
     * 讨论数
     */
    private Integer discussCount;

    /**
     * 回复数
     */
    private Integer replyCount;

    /**
     * 禁言状态：0-正常 1-禁言
     */
    private String muteStatus;

    /**
     * 禁言结束时间
     */
    private LocalDateTime muteEndTime;

    /**
     * 加入方式：1-申请加入 2-邀请加入 3-创建
     */
    private String joinType;

    /**
     * 加入时间
     */
    private LocalDateTime joinTime;
}
