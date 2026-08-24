package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 服务专题创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record ServiceSpecialCreateDTO(
        String id,
        @NotBlank(message = "专题名称不能为空")
        String comprehensiveName,
        String comprehensiveColumnId,
        String comprehensiveColumnName,
        String comprehensiveType,
        String comprehensiveTypeName,
        String comprehensiveImage,
        String showRight,
        String headTitle,
        String headColor,
        String headWidth,
        String headHeight,
        String headImage,
        String headContent,
        String headType,
        String headBackgroundType,
        String headGradient,
        String tabType,
        String rightType,
        String backgroundType,
        String gradient,
        String userList,
        String deptList,
        String roleList
) {
}
