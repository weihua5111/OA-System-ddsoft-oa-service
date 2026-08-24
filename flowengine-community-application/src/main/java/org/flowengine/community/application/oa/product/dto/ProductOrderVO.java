package org.flowengine.community.application.oa.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品订单视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "产品订单视图对象")
public class ProductOrderVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订单ID")
    private String id;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "价格ID")
    private String priceId;

    @Schema(description = "规格名称")
    private String specName;

    @Schema(description = "购买数量")
    private Integer quantity;

    @Schema(description = "单价")
    private BigDecimal unitPrice;

    @Schema(description = "订单金额")
    private BigDecimal orderAmount;

    @Schema(description = "实付金额")
    private BigDecimal payAmount;

    @Schema(description = "优惠金额")
    private BigDecimal discountAmount;

    @Schema(description = "优惠券编码")
    private String couponCode;

    @Schema(description = "支付方式: 1-微信 2-支付宝 3-银行卡")
    private Integer payType;

    @Schema(description = "支付方式名称")
    private String payTypeName;

    @Schema(description = "支付时间")
    private LocalDateTime payTime;

    @Schema(description = "支付状态: 0-待支付 1-已支付 2-已退款")
    private Integer payStatus;

    @Schema(description = "支付状态名称")
    private String payStatusName;

    @Schema(description = "核销码")
    private String writeoffCode;

    @Schema(description = "核销时间")
    private LocalDateTime writeoffTime;

    @Schema(description = "核销人")
    private String writeoffUserName;

    @Schema(description = "退款时间")
    private LocalDateTime refundTime;

    @Schema(description = "退款金额")
    private BigDecimal refundAmount;

    @Schema(description = "退款原因")
    private String refundReason;

    @Schema(description = "订单状态: pending-待处理 confirmed-已确认 cancelled-已取消")
    private String status;

    @Schema(description = "订单状态名称")
    private String statusName;

    @Schema(description = "客户ID")
    private String customerId;

    @Schema(description = "客户名称")
    private String customerName;

    @Schema(description = "客户手机号")
    private String customerPhone;

    @Schema(description = "客户邮箱")
    private String customerEmail;

    @Schema(description = "收货地址")
    private String deliveryAddress;

    @Schema(description = "收货人")
    private String receiverName;

    @Schema(description = "收货人电话")
    private String receiverPhone;

    @Schema(description = "备注")
    private String remarks;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}