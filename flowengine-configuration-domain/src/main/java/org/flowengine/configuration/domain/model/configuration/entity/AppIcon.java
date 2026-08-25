package org.flowengine.configuration.domain.model.configuration.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-应用图标实体
 * 迁移自 jeespring-framework AppIcon
 */
@Data
@Accessors(chain = true)
@TableName("sys_app_icon")
public class AppIcon implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图标ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 图标名称 */
    private String name;

    /** 图标URL */
    private String iconUrl;

    /** 背景色 */
    private String backgroundColor;

    /** 跳转URL */
    private String jumpUrl;

    /** 打开方式 */
    private String openMode;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态 */
    private Integer status;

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

    /** 删除标志 */
    @TableLogic
    private Integer delFlag;

    /** 租户编号 */
    private String tenantCode;
}
