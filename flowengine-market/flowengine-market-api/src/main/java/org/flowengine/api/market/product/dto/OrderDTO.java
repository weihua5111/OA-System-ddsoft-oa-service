package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订单详情 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "订单详情")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDTO {

    @Schema(description = "订单ID")
    private String id;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "产品图片")
    private String productImage;

    @Schema(description = "价格ID")
    private String priceId;

    @Schema(description = "价格名称/规格")
    private String priceName;

    @Schema(description = "数量")
    private Integer quantity;

    @Schema(description = "单价")
    private java.math.BigDecimal unitPrice;

    @Schema(description = "总价")
    private java.math.BigDecimal totalAmount;

    @Schema(description = "优惠金额")
    private java.math.BigDecimal discountAmount;

    @Schema(description = "实付金额")
    private java.math.BigDecimal payAmount;

    @Schema(description = "订单状态: 0-待支付, 1-已支付, 2-已完成, 3-已取消, 4-已退款")
    private Integer orderStatus;

    @Schema(description = "支付状态: 0-未支付, 1-已支付, 2-已退款, 3-部分退款")
    private Integer payStatus;

    @Schema(description = "支付方式: 1-微信, 2-支付宝, 3-银行卡, 4-余额, 5-线下转账")
    private Integer payMethod;

    @Schema(description = "支付时间")
    private String payTime;

    @Schema(description = "买家ID")
    private String buyerId;

    @Schema(description = "买家名称")
    private String buyerName;

    @Schema(description = "买家手机")
    private String buyerPhone;

    @Schema(description = "买家地址")
    private String buyerAddress;

    @Schema(description = "核销码")
    private String verifyCode;

    @Schema(description = "核销时间")
    private String writeoffTime;

    @Schema(description = "核销人")
    private String writeoffBy;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "来源: 1-APP, 2-H5, 3-小程序, 4-网页")
    private Integer source;

    @Schema(description = "订单类型: 1-普通订单, 2-预售订单, 3-团购订单")
    private Integer orderType;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;
}