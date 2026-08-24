package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 菜单批量排序DTO
 *
 * @author ChenWeihua
 */
public record OaMenuBatchSortDTO(
        @NotEmpty(message = "排序列表不能为空")
        List<MenuSortItem> sortList
) {
    /**
     * 菜单排序项
     */
    public record MenuSortItem(
            Long menuId,
            Integer sort
    ) {
    }
}
