package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单详情VO
 *
 * @author ChenWeihua
 */
@Data
public class OrderDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String orderNo;

    private Long userId;

    private String userName;

    private String userPhone;

    private Long addressId;

    private String receiverName;

    private String receiverPhone;

    private String receiverAddress;

    private Long productId;

    private String productName;

    private Long priceId;

    private String skuCode;

    private Integer quantity;

    private BigDecimal unitPrice;

    private BigDecimal amount;

    private BigDecimal freight;

    private BigDecimal payAmount;

    private BigDecimal discountAmount;

    private String couponCode;

    private String status;

    private String statusText;

    private String payMethod;

    private LocalDateTime payTime;

    private String transactionId;

    private LocalDateTime shipTime;

    private String logisticsCompany;

    private String trackingNo;

    private LocalDateTime receiveTime;

    private String writeoffCode;

    private LocalDateTime writeoffTime;

    private LocalDateTime refundTime;

    private BigDecimal refundAmount;

    private String refundReason;

    private String remark;

    private String userRemark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}