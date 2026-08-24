package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格详情VO
 *
 * @author ChenWeihua
 */
@Data
public class PriceDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String priceCode;

    private String priceName;

    private Long productId;

    private String productName;

    private Long specId;

    private String specName;

    private String skuCode;

    private BigDecimal purchasePrice;

    private BigDecimal salePrice;

    private BigDecimal originalPrice;

    private BigDecimal discountRate;

    private BigDecimal costPrice;

    private BigDecimal profit;

    private Integer stock;

    private Integer warningStock;

    private String status;

    private String remark;

    private java.time.LocalDateTime createTime;

    private java.time.LocalDateTime updateTime;
}