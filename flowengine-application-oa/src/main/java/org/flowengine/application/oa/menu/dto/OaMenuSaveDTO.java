package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 菜单保存DTO
 *
 * @author ChenWeihua
 */
public record OaMenuSaveDTO(
        Long menuId,
        @NotNull(message = "菜单类型不能为空")
        Long menuTypeId,
        Long parentId,
        @NotBlank(message = "菜单名称不能为空")
        @Size(max = 100, message = "菜单名称长度不能超过100")
        String menuName,
        @Size(max = 200, message = "路由路径长度不能超过200")
        String path,
        @Size(max = 255, message = "组件路径长度不能超过255")
        String component,
        @Size(max = 500, message = "链接地址长度不能超过500")
        String href,
        @Size(max = 100, message = "菜单图标长度不能超过100")
        String icon,
        Boolean isShow,
        @Size(max = 100, message = "权限标识长度不能超过100")
        String permission,
        Integer sort,
        Integer menuType,
        @Size(max = 20, message = "打开方式长度不能超过20")
        String target,
        @Size(max = 100, message = "路由名称长度不能超过100")
        String routeName,
        Boolean cacheRoute,
        Boolean multiTab,
        @Size(max = 100, message = "国际化Key长度不能超过100")
        String i18nKey,
        Integer verifyType,
        String verifyPassword,
        Long contextMenuId,
        @Size(max = 20, message = "背景颜色长度不能超过20")
        String backgroundColor,
        @Size(max = 10, message = "字体大小长度不能超过10")
        String fontSize,
        String extData,
        String remark
) {
}
