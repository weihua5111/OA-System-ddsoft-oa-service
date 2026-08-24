package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 项目成员创建DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ProjectMemberCreateDTO(
    @NotBlank(message = "项目ID不能为空")
    String projectId,
    String stageId,
    @NotBlank(message = "用户ID不能为空")
    String userId,
    @NotBlank(message = "用户名称不能为空")
    String userName,
    String userPhoto,
    @NotBlank(message = "成员类型不能为空")
    String type,
    Integer sort
) {
    public ProjectMemberCreateDTO {
        if (sort == null) sort = 0;
    }
}
