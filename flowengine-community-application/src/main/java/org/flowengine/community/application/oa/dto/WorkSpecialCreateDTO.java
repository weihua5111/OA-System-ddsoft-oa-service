package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 办事专题创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record WorkSpecialCreateDTO(
        String id,
        @NotBlank(message = "专题名称不能为空")
        String name,
        String columnId,
        String columnName,
        String type,
        String typeName,
        String logo,
        String image,
        String defaultApp,
        String applicationId,
        String classification,
        String backgroundType,
        String gradient,
        String showRight,
        String menuId,
        String style,
        String roleButton,
        String userList,
        String deptList,
        String roleList
) {
}
