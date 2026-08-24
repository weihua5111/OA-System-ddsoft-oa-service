package org.flowengine.community.application.oa.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品价格视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "产品价格视图对象")
public class ProductPriceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "价格ID")
    private String id;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "规格名称")
    private String specName;

    @Schema(description = "规格编码")
    private String specCode;

    @Schema(description = "单位")
    private String unit;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "现价")
    private BigDecimal currentPrice;

    @Schema(description = "成本价")
    private BigDecimal costPrice;

    @Schema(description = "库存数量")
    private Integer stock;

    @Schema(description = "已售数量")
    private Integer soldCount;

    @Schema(description = "状态: 0-禁用 1-启用")
    private String status;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}