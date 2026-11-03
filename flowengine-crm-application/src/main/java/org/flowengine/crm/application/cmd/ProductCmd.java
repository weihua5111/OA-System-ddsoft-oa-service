package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 产品主数据新增 / 修改入参。
 *
 * <p>20261031-chenweihua：产品主数据是报价与订单的底座，
 * 成本单价也在这里录入 —— 它是「销售成本 / 销售利润」唯一的口径来源，
 * 没有它这两个指标就只能拿售价当成本，利润恒为 0。
 */
@Data
public class ProductCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private Long id;

    /** 产品编号 */
    private String productNo;

    /** 产品名称 */
    private String productName;

    /** 所属分类 id */
    private Long categoryId;

    /** 计量单位 */
    private String unit;

    /** 标准单价（销售价） */
    private BigDecimal standardPrice;

    /** 成本单价（采购成本） */
    private BigDecimal costPrice;

    /** 产品规格 */
    private String spec;

    /** 状态：active / inactive */
    private String status;

    /** 备注 */
    private String remark;
}
