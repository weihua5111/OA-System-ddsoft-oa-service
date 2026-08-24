package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 主题配置实体
 * 参考oa-jees… themeOption模块
 */
@Data
@Accessors(chain = true)
@TableName("sys_theme_option")
public class SysThemeOption implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主题ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 导航主题：light-明亮，dark-暗色 */
    private String navTheme;

    /** 色盲模式：0-关闭，1-开启 */
    private String colorWeak;

    /** 主题色 */
    private String primaryColor;

    /** Logo背景颜色 */
    private String logoBgColor;

    /** Logo文字颜色 */
    private String logoTextColor;

    /** 头部背景颜色1 */
    private String headerBgColor1;

    /** 头部背景颜色2 */
    private String headerBgColor2;

    /** 头部菜单一级背景颜色1 */
    private String headerMenuOneBgColor1;

    /** 头部菜单一级背景颜色2 */
    private String headerMenuOneBgColor2;

    /** 头部菜单一级文字默认颜色 */
    private String headerMenuOneTextColor;

    /** 头部菜单一级背景鼠标滑过颜色1 */
    private String headerMenuOneHoverBgColor1;

    /** 头部菜单一级背景鼠标滑过颜色2 */
    private String headerMenuOneHoverBgColor2;

    /** 头部菜单一级文字鼠标滑过颜色 */
    private String headerMenuOneHoverTextColor;

    /** 头部菜单一级背景选中颜色1 */
    private String headerMenuOneSelectedBgColor1;

    /** 头部菜单一级背景选中颜色2 */
    private String headerMenuOneSelectedBgColor2;

    /** 头部菜单一级文字选中颜色 */
    private String headerMenuOneSelectedTextColor;

    /** 头部菜单其他级背景颜色1 */
    private String headerMenuOtherBgColor1;

    /** 头部菜单其他级背景颜色2 */
    private String headerMenuOtherBgColor2;

    /** 头部菜单其他级文字默认颜色 */
    private String headerMenuOtherTextColor;

    /** 头部菜单其他级背景鼠标滑过颜色1 */
    private String headerMenuOtherHoverBgColor1;

    /** 头部菜单其他级背景鼠标滑过颜色2 */
    private String headerMenuOtherHoverBgColor2;

    /** 头部菜单其他级文字鼠标滑过颜色 */
    private String headerMenuOtherHoverTextColor;

    /** 头部菜单其他级背景选中颜色1 */
    private String headerMenuOtherSelectedBgColor1;

    /** 头部菜单其他级背景选中颜色2 */
    private String headerMenuOtherSelectedBgColor2;

    /** 头部菜单其他级文字选中颜色 */
    private String headerMenuOtherSelectedTextColor;

    /** 头部右侧操作区背景颜色 */
    private String headerRightBgColor;

    /** 头部右侧操作区文字颜色 */
    private String headerRightTextColor;

    /** 头部右侧操作区鼠标经过背景颜色 */
    private String headerRightHoverBgColor;

    /** 头部右侧操作区鼠标经过文字颜色 */
    private String headerRightHoverTextColor;

    /** 侧边背景颜色1 */
    private String siderBgColor1;

    /** 侧边背景颜色2 */
    private String siderBgColor2;

    /** 侧边菜单一级背景颜色1 */
    private String siderMenuOneBgColor1;

    /** 侧边菜单一级背景颜色2 */
    private String siderMenuOneBgColor2;

    /** 侧边菜单一级文字默认颜色 */
    private String siderMenuOneTextColor;

    /** 侧边菜单一级背景鼠标滑过颜色1 */
    private String siderMenuOneHoverBgColor1;

    /** 侧边菜单一级背景鼠标滑过颜色2 */
    private String siderMenuOneHoverBgColor2;

    /** 侧边菜单一级文字鼠标滑过颜色 */
    private String siderMenuOneHoverTextColor;

    /** 侧边菜单一级背景选中颜色1 */
    private String siderMenuOneSelectedBgColor1;

    /** 侧边菜单一级背景选中颜色2 */
    private String siderMenuOneSelectedBgColor2;

    /** 侧边菜单一级文字选中颜色 */
    private String siderMenuOneSelectedTextColor;

    /** 侧边菜单其他级背景颜色1 */
    private String siderMenuOtherBgColor1;

    /** 侧边菜单其他级背景颜色2 */
    private String siderMenuOtherBgColor2;

    /** 侧边菜单其他级文字默认颜色 */
    private String siderMenuOtherTextColor;

    /** 侧边菜单其他级背景鼠标滑过颜色1 */
    private String siderMenuOtherHoverBgColor1;

    /** 侧边菜单其他级背景鼠标滑过颜色2 */
    private String siderMenuOtherHoverBgColor2;

    /** 侧边菜单其他级文字鼠标滑过颜色 */
    private String siderMenuOtherHoverTextColor;

    /** 侧边菜单其他级背景选中颜色1 */
    private String siderMenuOtherSelectedBgColor1;

    /** 侧边菜单其他级背景选中颜色2 */
    private String siderMenuOtherSelectedBgColor2;

    /** 侧边菜单其他级文字选中颜色 */
    private String siderMenuOtherSelectedTextColor;

    /** 侧边头像区背景颜色 */
    private String siderUserAvatarBgColor;

    /** 侧边头像区文字颜色 */
    private String siderUserAvatarTextColor;

    /** 侧边头像区文字大小 */
    private String siderUserAvatarTextSize;

    /** 侧边头像区头像大小 */
    private String siderUserAvatarHeadPortraitSize;

    /** 侧边头像区头像边框 */
    private String siderUserAvatarHeadPortraitBorder;

    /** 头部vice背景颜色1 */
    private String headerViceBgColor1;

    /** 头部vice背景颜色2 */
    private String headerViceBgColor2;

    /** 导航布局 */
    private String navLayout;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;

    // ==================== 常量定义 ====================

    /** 主题：明亮 */
    public static final String NAV_THEME_LIGHT = "light";

    /** 主题：暗色 */
    public static final String NAV_THEME_DARK = "dark";

    /** 色盲模式：关闭 */
    public static final String COLOR_WEAK_OFF = "0";

    /** 色盲模式：开启 */
    public static final String COLOR_WEAK_ON = "1";

    /** 状态：正常 */
    public static final String STATUS_NORMAL = "0";
}

