package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 菜单使用对象查询DTO
 *
 * @author ChenWeihua
 */
public record OaMenuUseQueryDTO(
        @NotNull(message = "菜单ID不能为空")
        Long menuId,
        @NotNull(message = "类型不能为空：1-用户 2-部门 3-角色")
        Integer type
) {
}