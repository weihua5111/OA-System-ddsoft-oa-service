package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品项 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 产品ID */
    private String productId;

    /** 产品项名称 */
    private String name;

    /** 分类ID */
    private String categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 产品名称 */
    private String productName;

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
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
