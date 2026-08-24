package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户面板配置实体
 * 对应前端 PortalPanel 类型
 */
@Data
@TableName("sys_portal_panel")
public class PortalPanelEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private String id;

    /** 面板编码（唯一标识） */
    private String panelCode;

    /** 面板名称 */
    private String panelName;

    /** 面板类型（flow=流程类, project=项目类, custom=自定义） */
    private String panelType;

    /** 分类 */
    private String category;

    /** 图标 */
    private String icon;

    /** 描述 */
    private String description;

    /** 配置JSON */
    private String configJson;

    /** 数据API */
    private String dataApi;

    /** 组件路径 */
    private String componentPath;

    /** 排序号 */
    private Integer sortNo;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 是否用户可配置（0=否，1=是） */
    private String userConfigurable;

    /** 默认宽度 */
    private Integer defaultSpan;

    /** 默认高度 */
    private Integer defaultHeight;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志（0=存在，1=删除） */
    @TableField("del_flag")
    private String delFlag;

    // ==================== 常量定义 ====================

    public static final String PANEL_TYPE_FLOW = "flow";
    public static final String PANEL_TYPE_PROJECT = "project";
    public static final String PANEL_TYPE_CUSTOM = "custom";
    public static final String PANEL_TYPE_DATA = "data";

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";

    public static final String USER_CONFIGURABLE_NO = "0";
    public static final String USER_CONFIGURABLE_YES = "1";

    // 预定义面板编码
    public static final String CODE_FLOW_TODO = "flow_todo";
    public static final String CODE_FLOW_PIE = "flow_pie";
    public static final String CODE_USER_INFO = "user_info";
    public static final String CODE_PROJECT = "project";
    public static final String CODE_EXCEL_DATA = "excel_data";
    public static final String CODE_CUSTOM_LAYOUT = "custom_layout";
    public static final String CODE_CHECKING_IN = "checking_in";
    public static final String CODE_WEATHER = "weather";
    public static final String CODE_CALENDAR = "calendar";
    public static final String CODE_APP_CAROUSEL = "app_carousel";
    public static final String CODE_TODO_LIST = "todo_list";
    public static final String CODE_NOTICE = "notice";
    public static final String CODE_QUICK_ENTRY = "quick_entry";
    public static final String CODE_DUTY_MANAGEMENT = "duty_management";
    public static final String CODE_MEAL = "meal";
    public static final String CODE_DATA_CENTER = "data_center";
    public static final String CODE_RANKING = "ranking";
}
