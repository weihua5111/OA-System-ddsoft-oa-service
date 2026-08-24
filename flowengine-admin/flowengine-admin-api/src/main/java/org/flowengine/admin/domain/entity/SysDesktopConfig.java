package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 桌面配置实体
 * 参照oa-jees… DesktopConfiguration实体
 */
@Data
@TableName("sys_desktop_config")
public class SysDesktopConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("config_id")
    private Long configId;

    /** 配置名称 */
    private String name;

    /** 布局类型（1=传统布局，2=现代化布局，3=简约布局） */
    private String layoutType;

    /** 布局配置JSON */
    private String layoutConfig;

    /** 工具栏配置JSON */
    private String toolbarConfig;

    /** 侧边栏主题 */
    private String asideTheme;

    /** 背景颜色 */
    private String backgroundColor;

    /** 背景图片 */
    private String backgroundImage;

    /** 桌面图标样式 */
    private String iconStyle;

    /** 桌面图标大小 */
    private Integer iconSize;

    /** 每行图标数量 */
    private Integer iconsPerRow;

    /** 是否显示时钟 */
    private String showClock;

    /** 是否显示天气 */
    private String showWeather;

    /** 是否显示快捷入口 */
    private String showQuickEntry;

    /** 是否显示通知 */
    private String showNotification;

    /** 排序 */
    private Integer orderNum;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 常量定义 ====================

    public static final String LAYOUT_TYPE_TRADITIONAL = "1";  // 传统布局
    public static final String LAYOUT_TYPE_MODERN = "2";       // 现代化布局
    public static final String LAYOUT_TYPE_SIMPLE = "3";       // 简约布局

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
