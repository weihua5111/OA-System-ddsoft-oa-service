package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 社区小组申请记录表
 * <p>
 * 存储用户申请/邀请加入小组的记录
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Getter
@Setter
@TableName("community_group_apply")
public class CommunityGroupApplyPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 申请用户ID
     */
    private String userId;

    /**
     * 申请用户名称
     */
    private String userName;

    /**
     * 邀请用户ID（被邀请的用户）
     */
    private String invitedUserId;

    /**
     * 邀请用户名称
     */
    private String invitedUserName;

    /**
     * 申请状态：1-申请中待审批 2-已拒绝 3-已通过 4-成员邀请中 5-成员邀请已同意 6-成员邀请已拒绝
     * 7-管理员邀请中 8-管理员邀请已同意 9-管理员邀请已拒绝 10-已在小组
     */
    private String applyStatus;

    /**
     * 申请类型：1-用户申请 2-成员邀请 3-管理员邀请
     */
    private String applyType;

    /**
     * 申请理由
     */
    private String applyReason;

    /**
     * 处理人ID
     */
    private String handlerId;

    /**
     * 处理人名称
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
}
