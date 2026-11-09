package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用分类实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_app_classify")
public class AppClassifyEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    // ==================== 分类信息 ====================
    /** 分类名称 */
    @TableField("name")
    @JsonProperty("name")
    private String classifyName;

    /** 分类编码 */
    @TableField("code")
    @JsonProperty("code")
    private String classifyCode;

    /** 分类类型 */
    private String type;

    /** 业务类型 */
    private String businessType;

    /** 父级ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 层级路径 */
    private String path;

    /** 层级 */
    private Integer level;

    /** 排序 */
    private Integer sort;

    /** 图标 */
    private String icon;

    /** 背景色 */
    private String backgroundColor;

    /** 文字颜色 */
    private String textColor;

    /** 边框颜色 */
    private String borderColor;

    /** 边框圆角 */
    private Integer borderRadius;

    /** 头部配置 */
    private String head;

    /** 选中的应用 */
    private String selectApp;

    /** 封面图 */
    private String coverImage;

    /** 用户ID列表 */
    private String userIds;

    /** 部门ID列表 */
    private String deptIds;

    /** 角色ID列表 */
    private String roleIds;

    // ==================== 状态配置 ====================
    /** 状态：0-正常，1-停用（沿用 RuoYi 字典 sys_normal_disable 的取值） */
    private Integer status;

    /** 是否显示：0-隐藏，1-显示 */
    @TableField("is_show")
    private Integer showFlag;

    /** 是否在应用页面显示：0-不显示（默认），1-显示，由应用分类表单的「在应用页面显示」开关维护 */
    @TableField("show_in_apps")
    private String showInApps;

    // ==================== 扩展配置 ====================
    /** 扩展字段1 */
    private String extend1;

    /** 扩展字段2 */
    private String extend2;

    /** 扩展字段3 */
    private String extend3;

    // ==================== 通用字段 ====================
    /** 备注 */
    private String remark;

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

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    // 20261105-chenweihua：本表状态取值沿用 RuoYi 字典 sys_normal_disable（0-正常，1-停用），
    // 依据有三处一致：字典表 sys_dict_data、应用分类管理页的表单与列表渲染（新增默认 0=正常）、
    // 现网数据（信息系统栏目 8 条全部 status=0 且功能正常）。
    // 原先这两个常量取值写反（把 1 当启用），曾导致 listShow() 过滤 status=1 只查到已停用分类。
    public static final int STATUS_ENABLED = 0;  // 正常
    public static final int STATUS_DISABLED = 1; // 停用
    public static final int SHOW_FLAG_HIDE = 0;
    public static final int SHOW_FLAG_SHOW = 1;
}

