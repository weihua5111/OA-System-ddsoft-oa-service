package org.flowengine.application.oa.menu.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 菜单详情DTO
 *
 * @author ChenWeihua
 */
public record OaMenuDetailDTO(
        Long menuId,
        Long menuTypeId,
        Long parentId,
        String parentIds,
        String menuName,
        String path,
        String component,
        String href,
        String icon,
        Boolean isShow,
        String permission,
        Integer sort,
        Integer menuType,
        String target,
        String routeName,
        Boolean cacheRoute,
        Boolean multiTab,
        String i18nKey,
        Integer verifyType,
        String verifyPassword,
        Long contextMenuId,
        String backgroundColor,
        String fontSize,
        String extData,
        String createBy,
        LocalDateTime createTime,
        String updateBy,
        LocalDateTime updateTime,
        String remark,
        List<OaMenuDetailDTO> children
) {
}