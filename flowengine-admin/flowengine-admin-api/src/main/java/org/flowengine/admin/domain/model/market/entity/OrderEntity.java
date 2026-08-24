package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("fe_product_order")
public class OrderEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 订单编号 */
    private String orderNo;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户手机号 */
    private String userPhone;

    /** 收货地址ID */
    private Long addressId;

    /** 收货人姓名 */
    private String receiverName;

    /** 收货人电话 */
    private String receiverPhone;

    /** 收货地址 */
    private String receiverAddress;

    /** 产品ID */
    private Long productId;

    /** 产品名称 */
    private String productName;

    /** 价格ID */
    private Long priceId;

    /** SKU编码 */
    private String skuCode;

    /** 商品数量 */
    private Integer quantity;

    /** 商品单价 */
    private BigDecimal unitPrice;

    /** 订单金额 */
    private BigDecimal amount;

    /** 运费 */
    private BigDecimal freight;

    /** 实付金额 */
    private BigDecimal payAmount;

    /** 优惠金额 */
    private BigDecimal discountAmount;

    /** 优惠码 */
    private String couponCode;

    /** 订单状态：pending-待支付，paid-已支付，shipped-已发货，completed-已完成，closed-已关闭，refunded-已退款 */
    private String status;

    /** 支付方式 */
    private String payMethod;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 交易流水号 */
    private String transactionId;

    /** 发货时间 */
    private LocalDateTime shipTime;

    /** 物流公司 */
    private String logisticsCompany;

    /** 物流单号 */
    private String trackingNo;

    /** 收货时间 */
    private LocalDateTime receiveTime;

    /** 核销码 */
    private String writeoffCode;

    /** 核销时间 */
    private LocalDateTime writeoffTime;

    /** 退款时间 */
    private LocalDateTime refundTime;

    /** 退款金额 */
    private BigDecimal refundAmount;

    /** 退款原因 */
    private String refundReason;

    /** 订单备注 */
    private String remark;

    /** 用户备注 */
    private String userRemark;

    /** 租户ID */
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_PAID = "paid";
    public static final String STATUS_SHIPPED = "shipped";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_CLOSED = "closed";
    public static final String STATUS_REFUNDED = "refunded";
}
