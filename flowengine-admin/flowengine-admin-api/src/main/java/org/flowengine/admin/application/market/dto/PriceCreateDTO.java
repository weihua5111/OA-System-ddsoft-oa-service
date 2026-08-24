package org.flowengine.admin.application.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格创建DTO
 *
 * @author ChenWeihua
 */
@Data
public class PriceCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "价格编码不能为空")
    @Size(max = 50, message = "价格编码长度不能超过50")
    private String priceCode;

    @NotBlank(message = "价格名称不能为空")
    @Size(max = 100, message = "价格名称长度不能超过100")
    private String priceName;

    @NotNull(message = "商品ID不能为空")
    private Long productId;

    private Long specId;

    @Size(max = 100, message = "规格名称长度不能超过100")
    private String specName;

    @Size(max = 50, message = "SKU编码长度不能超过50")
    private String skuCode;

    private BigDecimal purchasePrice;

    @NotNull(message = "销售价格不能为空")
    private BigDecimal salePrice;

    private BigDecimal originalPrice;

    private BigDecimal discountRate;

    private BigDecimal costPrice;

    private Integer stock;

    private Integer warningStock;

    private String remark;
}