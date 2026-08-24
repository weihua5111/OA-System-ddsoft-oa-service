package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-悬浮框实体
 * 迁移自 jeespring-framework/suspension/Suspension.java
 */
@Data
@TableName("fe_tool_suspension")
public class ToolSuspension implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 悬浮框名称 */
    private String name;

    /** 悬浮框类型 */
    private String type;

    /** 图标 */
    private String icon;

    /** 图标颜色 */
    private String color;

    /** 显示文字 */
    private String text;

    /** 链接URL */
    private String url;

    /** 位置（left/right） */
    private String position;

    /** 距离顶部 */
    private Integer top;

    /** 距离底部 */
    private Integer bottom;

    /** 距离左/右边 */
    private Integer side;

    /** 显示条件 */
    private String showCondition;

    /** 状态（0:禁用 1:启用） */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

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

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
