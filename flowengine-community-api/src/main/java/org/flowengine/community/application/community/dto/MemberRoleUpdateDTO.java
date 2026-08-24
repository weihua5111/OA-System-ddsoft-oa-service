package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 成员角色更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "成员角色更新DTO")
public class MemberRoleUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "成员ID")
    private Long memberId;

    @Schema(description = "小组ID")
    private Long groupId;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "角色: 0-普通成员, 1-管理员, 2-组长")
    private Integer role;
}
