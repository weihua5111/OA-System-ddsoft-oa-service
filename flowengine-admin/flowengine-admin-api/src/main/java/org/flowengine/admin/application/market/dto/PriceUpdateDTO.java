package org.flowengine.admin.application.market.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格更新DTO
 *
 * @author ChenWeihua
 */
@Data
public class PriceUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @Size(max = 50, message = "价格编码长度不能超过50")
    private String priceCode;

    @Size(max = 100, message = "价格名称长度不能超过100")
    private String priceName;

    private Long productId;

    private Long specId;

    @Size(max = 100, message = "规格名称长度不能超过100")
    private String specName;

    @Size(max = 50, message = "SKU编码长度不能超过50")
    private String skuCode;

    private BigDecimal purchasePrice;

    private BigDecimal salePrice;

    private BigDecimal originalPrice;

    private BigDecimal discountRate;

    private BigDecimal costPrice;

    private Integer stock;

    private Integer warningStock;

    private String remark;
}