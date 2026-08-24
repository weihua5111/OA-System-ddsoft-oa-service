package org.flowengine.application.oa.menu.vo;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;

import java.time.LocalDateTime;

/**
 * 菜单导出VO
 *
 * @author ChenWeihua
 */
public record OaMenuExportVO(
        @ExcelProperty("菜单ID")
        @ColumnWidth(10)
        Long menuId,

        @ExcelProperty("菜单名称")
        @ColumnWidth(20)
        String menuName,

        @ExcelProperty("父菜单ID")
        @ColumnWidth(10)
        Long parentId,

        @ExcelProperty("父菜单名称")
        @ColumnWidth(20)
        String parentName,

        @ExcelProperty("菜单类型")
        @ColumnWidth(10)
        Integer menuType,

        @ExcelProperty("菜单类型名称")
        @ColumnWidth(15)
        String menuTypeName,

        @ExcelProperty("路由路径")
        @ColumnWidth(25)
        String path,

        @ExcelProperty("组件路径")
        @ColumnWidth(30)
        String component,

        @ExcelProperty("外链地址")
        @ColumnWidth(30)
        String href,

        @ExcelProperty("菜单图标")
        @ColumnWidth(15)
        String icon,

        @ExcelProperty("是否显示")
        @ColumnWidth(10)
        Boolean isShow,

        @ExcelProperty("显示状态")
        @ColumnWidth(10)
        String isShowText,

        @ExcelProperty("权限标识")
        @ColumnWidth(25)
        String permission,

        @ExcelProperty("排序")
        @ColumnWidth(10)
        Integer sort,

        @ExcelProperty("打开方式")
        @ColumnWidth(10)
        String target,

        @ExcelProperty("路由名称")
        @ColumnWidth(20)
        String routeName,

        @ExcelProperty("验证类型")
        @ColumnWidth(10)
        Integer verifyType,

        @ExcelProperty("验证类型名称")
        @ColumnWidth(15)
        String verifyTypeName,

        @ExcelProperty("右键菜单ID")
        @ColumnWidth(15)
        String contextMenuId,

        @ExcelProperty("背景颜色")
        @ColumnWidth(15)
        String backgroundColor,

        @ExcelProperty("字体大小")
        @ColumnWidth(10)
        String fontSize,

        @ExcelProperty("创建者")
        @ColumnWidth(15)
        String createBy,

        @ExcelProperty("创建时间")
        @ColumnWidth(20)
        LocalDateTime createTime,

        @ExcelProperty("更新者")
        @ColumnWidth(15)
        String updateBy,

        @ExcelProperty("更新时间")
        @ColumnWidth(20)
        LocalDateTime updateTime,

        @ExcelProperty("备注")
        @ColumnWidth(30)
        String remark
) {
}
