package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品项实体
 * 对应前端 ProductItem 类型
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_item")
public class OaProductItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 产品ID */
    private String productId;

    /** 产品项名称 */
    private String name;

    /** 分类ID */
    private String categoryId;

    /** 规格/规格内容 */
    private String specifications;

    /** 价格 */
    private BigDecimal price;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 单位 */
    private String unit;

    /** 库存 */
    private Integer stock;

    /** 已售数量 */
    private Integer soldCount;

    /** 备注 */
    private String remark;

    /** 排序 */
    private Integer sort;

    /** 状态: 0-禁用 1-启用 */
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

    // ==================== 辅助字段（不映射数据库） ====================

    /** 分类名称（非数据库字段） */
    private String categoryName;

    /** 产品名称（非数据库字段） */
    private String productName;
}
