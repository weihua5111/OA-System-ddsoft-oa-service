package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 成员信息 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class MemberDTO {

    /**
     * 成员ID
     */
    private Long id;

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
     * 身份：1-创建者 2-管理员 3-普通成员
     */
    private String identity;

    /**
     * 身份名称
     */
    private String identityName;

    /**
     * 讨论数
     */
    private Integer discussCount;

    /**
     * 回复数
     */
    private Integer replyCount;

    /**
     * 禁言状态
     */
    private String muteStatus;

    /**
     * 禁言结束时间
     */
    private LocalDateTime muteEndTime;

    /**
     * 加入方式
     */
    private String joinType;

    /**
     * 加入时间
     */
    private LocalDateTime joinTime;
}
