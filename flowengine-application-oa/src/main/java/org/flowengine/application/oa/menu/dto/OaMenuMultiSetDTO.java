package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 多级菜单管理DTO
 *
 * @author ChenWeihua
 */
public record OaMenuMultiSetDTO(
        @NotNull(message = "角色ID不能为空")
        Long roleId,
        @NotNull(message = "菜单类型ID不能为空")
        Long menuTypeId,
        List<Long> menuIds
) {
}
