package org.flowengine.community.application.community.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 申请记录 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class ApplyDTO {

    /**
     * 申请ID
     */
    private Long id;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 小组名称
     */
    private String groupName;

    /**
     * 小组图标
     */
    private String groupIcon;

    /**
     * 申请用户ID
     */
    private String userId;

    /**
     * 申请用户名称
     */
    private String userName;

    /**
     * 用户头像
     */
    private String userAvatar;

    /**
     * 被邀请用户ID
     */
    private String invitedUserId;

    /**
     * 被邀请用户名称
     */
    private String invitedUserName;

    /**
     * 申请状态：1-申请中 2-已拒绝 3-已通过 4-邀请中 5-邀请已同意 6-邀请已拒绝
     */
    private String applyStatus;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 申请类型：1-用户申请 2-成员邀请 3-管理员邀请
     */
    private String applyType;

    /**
     * 申请理由
     */
    private String applyReason;

    /**
     * 处理人
     */
    private String handlerName;

    /**
     * 处理时间
     */
    private LocalDateTime handleTime;

    /**
     * 处理备注
     */
    private String handleRemark;

    /**
     * 申请时间
     */
    private LocalDateTime createTime;
}
