package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvOrderPay;

/**
 * 支付/退费流水仓储。P5。
 */
public interface FeRsvOrderPayRepository {

    FeRsvOrderPay selectById(Long id);

    /**
     * 按唯一键查（orderId+direction+tradeNo）：防重复回调的唯一手段，
     * 插入前先查 + uk 兜底双保险。
     */
    FeRsvOrderPay selectByTrade(Long orderId, String direction, String tradeNo);

    /** 新增流水 */
    int insert(FeRsvOrderPay pay);

    /** 状态推进（pending→success / success→refunded），带当前状态谓词防并发回退 */
    int transitionStatus(Long id, String expectStatus, String nextStatus,
                         java.time.LocalDateTime timePoint, Long operatorUserId);

    /** 按订单查流水（订单详情支付区块） */
    java.util.List<FeRsvOrderPay> listByOrder(Long orderId);
}
