package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付 / 退费流水。
 * 20261007-chenweihua：P5，对应功能方案 §8.2.38 与表 fe_rsv_order_pay。
 *
 * <p>本期不做三方网关直连（涉及商户号/对账/合规），只做「支付状态机 +
 * 渠道占位 + 线下收款确认 + 退费规则」，真实网关通过 payChannel + tradeNo 占位，
 * uk(order_id, direction, trade_no) 天然防重复回调。
 *
 * <p>amount 恒为正数，方向由 direction 决定——金额带符号会让
 * 「退款总额」变成一堆负数求和，对账 SQL 没法读。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_pay")
public class FeRsvOrderPay implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    /** 单号快照（对账时不用回查订单表） */
    private String orderNo;

    private BigDecimal amount;

    /** pay 支付 / refund 退费 */
    private String direction;

    /** wechat / alipay / union / offline / transfer */
    private String payChannel;

    /** 外部交易号，与 orderId+direction 组成唯一约束 */
    private String tradeNo;

    /** full 全额 / ratio 扣费 / none 不退 */
    private String refundRule;

    /** 退费手续费（ratio 时用） */
    private BigDecimal refundFee;

    /** pending 待付 / success 成功 / failed 失败 / refunded 已退 */
    private String status;

    /** 线下确认操作人（线上渠道为空） */
    private Long operatorUserId;
    private LocalDateTime paidTime;
    private LocalDateTime refundTime;
    private String remark;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
