package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 项目成员DTO
 *
 */
public record MemberDTO(
    String userId,
    String userName,
    String userPhoto,
    @NotBlank(message = "成员类型不能为空")
    String type,
    Integer sort
) {
}
