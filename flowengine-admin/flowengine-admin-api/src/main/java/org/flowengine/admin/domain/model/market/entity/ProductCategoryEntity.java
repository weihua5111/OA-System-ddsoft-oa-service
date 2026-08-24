package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 产品分类实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("fe_product_category")
public class ProductCategoryEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 父分类ID，0表示顶级分类 */
    private Long parentId;

    /** 分类编码 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 分类图标 */
    private String icon;

    /** 分类描述 */
    private String description;

    /** 排序 */
    private Integer sort;

    /** 是否启用：0-禁用，1-启用 */
    private String enabled;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}
