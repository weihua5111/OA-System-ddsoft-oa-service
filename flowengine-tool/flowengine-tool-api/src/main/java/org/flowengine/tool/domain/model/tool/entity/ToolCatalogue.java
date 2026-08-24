package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-目录实体
 * 迁移自 jeespring-framework/catalogue/Catalogue.java
 */
@Data
@TableName("fe_tool_catalogue")
public class ToolCatalogue implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 父目录ID */
    private String parentId;

    /** 目录名称 */
    private String name;

    /** 目录编码 */
    private String code;

    /** 目录图标 */
    private String icon;

    /** 目录URL */
    private String url;

    /** 排序 */
    private Integer sort;

    /** 类型 */
    private String type;

    /** 层级深度 */
    private Integer level;

    /** 完整路径 */
    private String path;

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
