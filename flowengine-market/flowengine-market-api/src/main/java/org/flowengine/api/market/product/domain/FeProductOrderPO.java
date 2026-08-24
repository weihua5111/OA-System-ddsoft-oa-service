package org.flowengine.api.market.product.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品订单实体
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_product_order")
public class FeProductOrderPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 订单编号 */
    private String orderNo;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户电话 */
    private String userPhone;

    /** 产品ID */
    private String productId;

    /** 产品名称 */
    private String productName;

    /** 产品图片 */
    private String productImage;

    /** 价格ID */
    private String priceId;

    /** 价格名称 */
    private String priceName;

    /** SKU编码 */
    private String skuCode;

    /** 购买数量 */
    private Integer quantity;

    /** 单价 */
    private BigDecimal unitPrice;

    /** 订单总金额 */
    private BigDecimal totalAmount;

    /** 优惠金额 */
    private BigDecimal discountAmount;

    /** 实付金额 */
    private BigDecimal payAmount;

    /** 运费 */
    private BigDecimal freight;

    /** 优惠码 */
    private String couponCode;

    /** 订单状态(0-待支付 1-已支付 2-已完成 3-已取消 4-已退款) */
    private Integer orderStatus;

    /** 支付状态(0-未支付 1-已支付 2-已退款 3-部分退款) */
    private Integer payStatus;

    /** 支付方式(1-微信 2-支付宝 3-银行卡 4-余额 5-线下转账) */
    private Integer payMethod;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 支付流水号 */
    private String transactionId;

    /** 核销码 */
    private String verifyCode;

    /** 核销时间 */
    private LocalDateTime writeoffTime;

    /** 核销人ID */
    private Long writeoffUserId;

    /** 核销人名称 */
    private String writeoffBy;

    /** 退款时间 */
    private LocalDateTime refundTime;

    /** 退款金额 */
    private BigDecimal refundAmount;

    /** 退款原因 */
    private String refundReason;

    /** 订单来源(1-APP 2-H5 3-小程序 4-网页) */
    private Integer source;

    /** 订单类型(1-普通订单 2-预售订单 3-团购订单) */
    private Integer orderType;

    /** 买家ID */
    private String buyerId;

    /** 买家名称 */
    private String buyerName;

    /** 买家电话 */
    private String buyerPhone;

    /** 买家地址 */
    private String buyerAddress;

    /** 卖家ID */
    private String sellerId;

    /** 卖家名称 */
    private String sellerName;

    /** 订单备注 */
    private String remark;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志(0-存在 1-删除) */
    @TableLogic
    private Integer delFlag;

    public static final Integer STATUS_PENDING = 0;
    public static final Integer STATUS_PAID = 1;
    public static final Integer STATUS_COMPLETED = 2;
    public static final Integer STATUS_CANCELLED = 3;
    public static final Integer STATUS_REFUNDED = 4;
}
