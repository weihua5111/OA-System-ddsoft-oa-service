package org.flowengine.reservation.application.cmd;

import java.math.BigDecimal;

/**
 * 退费入参。
 * 20261007-chenweihua：P3-8。refundFee 是本次要退的金额而不是手续费，
 * 手续费由支付子域按渠道费率算——运行域算手续费会出现「规则改了但按旧费率退了」的对不上账。
 *
 * @param orderId   订单主键
 * @param refundFee 退费金额
 * @param reason    退费原因
 */
public record PayRefundCmd(Long orderId, BigDecimal refundFee, String reason) {
}
