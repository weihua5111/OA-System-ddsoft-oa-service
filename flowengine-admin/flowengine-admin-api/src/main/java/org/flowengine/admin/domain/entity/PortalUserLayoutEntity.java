package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户用户布局实体
 * 对应前端 PortalUserLayout 类型
 */
@Data
@TableName("sys_portal_user_layout")
public class PortalUserLayoutEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private String id;

    /** 用户ID */
    private Long userId;

    /** 布局名称 */
    private String layoutName;

    /** 布局类型（home=首页, project=项目页） */
    private String layoutType;

    /** 布局配置JSON */
    private String layoutConfig;

    /** 是否默认布局（0=否，1=是） */
    private String isDefault;

    /** 状态（0=正常，1=停用） */
    private String status;

    /** 排序号 */
    private Integer sortNo;

    /** 备注 */
    private String remark;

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

    public static final String LAYOUT_TYPE_HOME = "home";
    public static final String LAYOUT_TYPE_PROJECT = "project";

    public static final String IS_DEFAULT_NO = "0";
    public static final String IS_DEFAULT_YES = "1";

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
