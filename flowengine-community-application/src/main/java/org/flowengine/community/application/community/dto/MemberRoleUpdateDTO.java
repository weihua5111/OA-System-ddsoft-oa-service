package org.flowengine.community.application.community.dto;

import lombok.Data;

/**
 * 成员角色设置 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MemberRoleUpdateDTO {

    /**
     * 成员ID
     */
    private Long memberId;

    /**
     * 身份：1-创建者 2-管理员 3-普通成员
     */
    private String identity;

    /**
     * 操作类型：1-设置身份 2-禁言 3-解除禁言
     */
    private String operateType;

    /**
     * 禁言结束时间
     */
    private java.time.LocalDateTime muteEndTime;
}
