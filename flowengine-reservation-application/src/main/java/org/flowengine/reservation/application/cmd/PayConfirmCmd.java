package org.flowengine.reservation.application.cmd;

import java.math.BigDecimal;

/**
 * 线下收款确认入参。
 * 20261007-chenweihua：P3-8。窗口缴费、对公转账这类无线上回调的场景，
 * 由收费员确认后把订单从待支付推进下去。
 *
 * @param orderId 订单主键
 * @param amount  实收金额
 * @param channel 渠道码 offline/transfer/wechat/alipay/union
 * @param tradeNo 外部交易号，可空
 */
public record PayConfirmCmd(Long orderId, BigDecimal amount, String channel, String tradeNo) {
}
