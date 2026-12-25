package org.flowengine.system.service;

import java.util.Map;

/** 支付资金治理能力端口：订单、回调、退款审批与对账。 */
public interface D9PaymentActionPort {

    Map<String, Object> createOrder(String orderNo, long amountCents, String channel, String requestKey, boolean aiOriginated);

    Map<String, Object> handleCallback(String callbackId, String orderNo, String eventType, String payload,
                                       String timestamp, String signature, String secret);

    Map<String, Object> requestRefund(String orderNo, long amountCents, String requestKey,
                                      boolean aiOriginated, boolean humanApproved);

    Map<String, Object> reconcile(String batchNo, String orderNo, long expectedCents, long actualCents);

    Map<String, Object> queryOrders(String status);
}
