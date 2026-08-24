package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 桌面工具栏实体
 * 参照oa-jees… DesktopTool实体
 */
@Data
@TableName("sys_desktop_toolbar")
public class SysDesktopToolbar implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("toolbar_id")
    private Long toolbarId;

    /** 桌面配置ID */
    private Long configId;

    /** 工具名称 */
    private String name;

    /** 工具图标 */
    private String icon;

    /** 工具URL */
    private String url;

    /** 工具类型 */
    private String toolType;

    /** 是否新窗口打开 */
    private String newWindow;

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

    public static final String TOOL_TYPE_SYSTEM = "system";   // 系统工具
    public static final String TOOL_TYPE_CUSTOM = "custom";   // 自定义工具
    public static final String TOOL_TYPE_QUICK = "quick";     // 快捷工具

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
