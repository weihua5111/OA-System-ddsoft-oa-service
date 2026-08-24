package org.flowengine.form.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20260723-表单物理表字段元数据
 * 记录物理表里每一列的来源（前端字段、组件类型、PG 类型）
 * @author 陈伟华
 */
@Data
@TableName("fe_frm_field_meta")
public class FrmFieldMetaPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 物理表 id（关联 fe_frm_physical_table.id） */
    private Long tableId;

    /** 前端字段名（form schema rule[].field） */
    private String fieldName;

    /** 物理列名（f_xxx） */
    private String dbColumn;

    /** PG 数据类型：VARCHAR/TEXT/BIGINT/NUMERIC/DATE/TIMESTAMP/JSONB/SMALLINT */
    private String dbType;

    /** 长度（VARCHAR 时有效） */
    private Integer dbLength;

    /** 小数位（NUMERIC 时有效） */
    private Integer dbDecimal;

    /** 1=可空, 0=非空 */
    private Short nullable;

    /** 列注释（中文名） */
    private String dbComment;

    /** 默认值 */
    private String defaultValue;

    /** 排序（从 0 开始） */
    private Integer ordinal;

    /** 前端组件类型（input/select/radio/...） */
    @TableField("widget_type")
    private String widgetType;

    private LocalDateTime createdTime;
}
