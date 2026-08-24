package org.flowengine.dynamic.infrastructure.dynamic.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-动态字段属性实体
 */
@Data
@TableName("fe_dynamic_attribute")
public class FeDynamicAttributePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 表标识 */
    private String tableSign;

    /** 字段标识 */
    private String signName;

    /** 显示名称 */
    private String showName;

    /** 字段类型 */
    private String fieldType;

    /** 字段长度 */
    private Integer fieldLength;

    /** 小数长度 */
    private Integer fieldDecimalLength;

    /** 默认值 */
    private String fieldDefault;

    /** 是否必填 */
    private Integer isRequired;

    /** 是否唯一 */
    private Integer isUnique;

    /** 是否索引 */
    private Integer isIndex;

    /** 列表显示 */
    private Integer showInList;

    /** 表单显示 */
    private Integer showInForm;

    /** 查询显示 */
    private Integer showInQuery;

    /** 查询方式 */
    private String queryType;

    /** 可导出 */
    private Integer exportable;

    /** 禁用 */
    private Integer disabled;

    /** 排序 */
    private Integer sortOrder;

    /** 选项值 */
    private String optionValues;

    /** 正则表达式 */
    private String regexp;

    /** 正则消息 */
    private String regexpMsg;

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

    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
