package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 产品分类实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_category")
public class OaProductCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 分类名称 */
    private String categoryName;

    /** 父级ID */
    private String parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 显示顺序 */
    private Integer orderNum;

    /** 分类图标 */
    private String icon;

    /** 分类简介 */
    private String description;

    /** 分类类型: 1-产品分类 */
    private String categoryType;

    /** 分类编码 */
    private String categoryCode;

    /** 层级 */
    private Integer level;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remarks;

    /** 状态: 0-正常 1-停用 */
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

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
