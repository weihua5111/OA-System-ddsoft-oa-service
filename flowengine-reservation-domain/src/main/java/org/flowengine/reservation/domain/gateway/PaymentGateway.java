package org.flowengine.reservation.domain.gateway;

import java.math.BigDecimal;

/**
 * 支付端口（运行域 → 支付子域）。
 * 20261007-chenweihua：支付与退费的流水落 fe_rsv_order_pay（P5/A5 管），
 * 运行域只在两个时机调用——线下收款确认（把单从待支付推进下去）与取消触发退费。
 *
 * <p>运行域<b>不自己算退费金额</b>：退款规则（全额退 / 扣手续费 / 不退）与渠道能力
 * （是否支持原路退）都由支付子域掌握，运行域只传「为什么要退」。
 * 若在运行域算，会出现「规则改了但订单按旧规则退了」的对不上账问题。
 */
public interface PaymentGateway {

    /**
     * 线下收款确认（窗口缴费、对公转账等无线上回调的场景）。
     *
     * @param orderId 预约单主键
     * @param amount  实收金额
     * @param channel 渠道码
     * @param tradeNo 外部交易号，可空
     */
    void confirmOfflinePayment(Long orderId, BigDecimal amount, String channel, String tradeNo);

    /**
     * 触发退费。
     *
     * @param orderId 预约单主键
     * @param reason  退费原因，落流水备查
     */
    void refund(Long orderId, String reason);
}
