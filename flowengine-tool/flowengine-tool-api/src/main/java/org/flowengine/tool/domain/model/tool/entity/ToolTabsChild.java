package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-选项卡子项实体
 * 迁移自 jeespring-framework/tabs/TabsChild.java
 */
@Data
@TableName("fe_tool_tabs_child")
public class ToolTabsChild implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 父选项卡ID */
    private String tabsId;

    /** 子项名称 */
    private String name;

    /** 子项URL */
    private String url;

    /** 图标 */
    private String icon;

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
