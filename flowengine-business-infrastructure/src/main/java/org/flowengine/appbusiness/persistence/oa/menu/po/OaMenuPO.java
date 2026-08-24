package org.flowengine.appbusiness.persistence.oa.menu.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA菜单持久化对象
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_oa_menu")
public class OaMenuPO extends BaseEntityPO {

    /** 菜单ID */
    @TableId(value = "menu_id", type = IdType.AUTO)
    private Long menuId;

    /** 菜单类型ID */
    @TableField("menu_type_id")
    private Long menuTypeId;

    /** 父菜单ID */
    @TableField("parent_id")
    private Long parentId;

    /** 所有祖级ID */
    @TableField("parent_ids")
    private String parentIds;

    /** 菜单名称 */
    @TableField("menu_name")
    private String menuName;

    /** 路由路径 */
    @TableField("path")
    private String path;

    /** 组件路径 */
    @TableField("component")
    private String component;

    /** 链接地址 */
    @TableField("href")
    private String href;

    /** 菜单图标 */
    @TableField("icon")
    private String icon;

    /** 是否显示：0-隐藏 1-显示 */
    @TableField("is_show")
    private Boolean isShow;

    /** 权限标识 */
    @TableField("permission")
    private String permission;

    /** 排序号 */
    @TableField("sort")
    private Integer sort;

    /** 菜单类型：0-目录 1-菜单 2-按钮 3-链接 */
    @TableField("menu_type")
    private Integer menuType;

    /** 打开方式 */
    @TableField("target")
    private String target;

    /** 路由名称 */
    @TableField("route_name")
    private String routeName;

    /** 是否缓存路由 */
    @TableField("cache_route")
    private Boolean cacheRoute;

    /** 是否支持多标签页 */
    @TableField("multi_tab")
    private Boolean multiTab;

    /** 国际化key */
    @TableField("i18n_key")
    private String i18nKey;

    /** 菜单验证类型 */
    @TableField("verify_type")
    private Integer verifyType;

    /** 验证密码 */
    @TableField("verify_password")
    private String verifyPassword;

    /** 右键菜单ID */
    @TableField("context_menu_id")
    private Long contextMenuId;

    /** 背景颜色 */
    @TableField("background_color")
    private String backgroundColor;

    /** 字体大小 */
    @TableField("font_size")
    private String fontSize;

    /** 扩展数据 */
    @TableField("ext_data")
    private String extData;

    /** 创建者 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableField("del_flag")
    @TableLogic
    private Boolean delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;
}
