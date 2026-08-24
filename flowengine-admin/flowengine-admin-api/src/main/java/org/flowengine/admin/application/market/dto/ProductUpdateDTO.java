package org.flowengine.admin.application.market.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商品更新DTO
 *
 * @author ChenWeihua
 */
@Data
public class ProductUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @Size(max = 50, message = "商品编码长度不能超过50")
    private String productCode;

    @Size(max = 200, message = "商品名称长度不能超过200")
    private String productName;

    private Long categoryId;

    @Size(max = 200, message = "商品副标题长度不能超过200")
    private String subtitle;

    private String description;

    private String coverImage;

    private String images;

    @Size(max = 20, message = "单位长度不能超过20")
    private String unit;

    private java.math.BigDecimal originalPrice;

    private java.math.BigDecimal price;

    private java.math.BigDecimal costPrice;

    private Integer stock;

    private Integer sort;

    private String remark;
}