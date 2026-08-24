package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自定义应用配置实体
 * 参照RuoYi Vue Plus CustomProgram实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_custom_program")
public class CustomProgram implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 应用名称 */
    private String name;

    /** 应用编码 */
    private String code;

    /** 应用图标 */
    private String icon;

    /** 应用URL */
    private String url;

    /** 应用类型 */
    private String appType;

    /** 打开方式：_self-当前窗口，_blank-新窗口 */
    private String target;

    /** 是否显示：0-隐藏，1-显示 */
    private String visible;

    /** 排序 */
    private Integer sort;

    /** 应用描述 */
    private String description;

    /** 应用分组 */
    private String groupName;

    /** 是否需要授权 */
    private String needAuthorize;

    /** 权限标识 */
    private String permission;

    /** 关联菜单ID */
    private Long menuId;

    /** 扩展参数(JSON) */
    private String extParams;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================

    public static final String TARGET_SELF = "_self";
    public static final String TARGET_BLANK = "_blank";

    public static final String VISIBLE_SHOW = "1";
    public static final String VISIBLE_HIDE = "0";
}

