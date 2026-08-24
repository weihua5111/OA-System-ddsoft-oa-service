package org.flowengine.community.application.community.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 成员申请/邀请 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MemberApplyDTO {

    /**
     * 申请类型：1-申请加入 2-邀请加入
     */
    @NotBlank(message = "申请类型不能为空")
    private String applyType;

    /**
     * 小组ID
     */
    private Long groupId;

    /**
     * 邀请的用户ID（邀请时必填）
     */
    private String invitedUserId;

    /**
     * 邀请的用户名称
     */
    private String invitedUserName;

    /**
     * 申请理由
     */
    private String applyReason;
}
