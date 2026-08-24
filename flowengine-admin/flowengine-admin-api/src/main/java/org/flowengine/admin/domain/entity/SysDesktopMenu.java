package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 桌面菜单实体
 * 参照oa-jees… DesktopMenu实体
 */
@Data
@TableName("sys_desktop_menu")
public class SysDesktopMenu implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("menu_id")
    private Long menuId;

    /** 桌面配置ID */
    private Long configId;

    /** 菜单ID（关联系统菜单） */
    private Long sysMenuId;

    /** 菜单名称 */
    private String name;

    /** 菜单URL */
    private String url;

    /** 图标 */
    private String icon;

    /** 菜单类型 */
    private String menuType;

    /** 布局位置 */
    private String position;

    /** X坐标 */
    private Integer posX;

    /** Y坐标 */
    private Integer posY;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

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

    // ==================== 常量定义 ====================

    public static final String POSITION_TOP = "top";      // 顶部
    public static final String POSITION_LEFT = "left";    // 左侧
    public static final String POSITION_CENTER = "center"; // 中心
    public static final String POSITION_RIGHT = "right";  // 右侧
    public static final String POSITION_BOTTOM = "bottom"; // 底部

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
