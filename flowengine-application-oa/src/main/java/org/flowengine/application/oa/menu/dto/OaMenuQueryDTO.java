package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 菜单查询DTO
 *
 * @author ChenWeihua
 */
public record OaMenuQueryDTO(
        Long menuTypeId,
        Long parentId,
        String menuName,
        Integer menuType,
        Boolean isShow,
        String permission
) {
}
