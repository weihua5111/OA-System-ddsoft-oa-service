package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvNotification;

import java.util.List;

/**
 * 通知发送记录仓储。
 * 20261007-chenweihua：只做留痕与失败重试的查询，不承载任何发送逻辑。
 * 留痕的意义是：用户投诉「没收到提醒」时，运营能查到这一条到底发出去没有、失败原因是什么。
 * 只发不留痕的话，这类问题永远只能靠猜。
 */
public interface FeRsvNotificationRepository {

    /**
     * 写入通知记录。
     *
     * @param notification 通知记录
     * @return 影响行数
     */
    int insert(FeRsvNotification notification);

    /**
     * 更新通知记录（发送结果）。
     *
     * @param notification 通知记录，必须带 id
     * @return 影响行数
     */
    int update(FeRsvNotification notification);

    /**
     * 列出订单的通知记录。
     *
     * @param orderId 订单主键
     * @return 通知记录列表
     */
    List<FeRsvNotification> listByOrder(Long orderId);

    /**
     * 列出待发送且可重试的记录。
     *
     * @param maxRetry 最大重试次数
     * @param limit    单次上限
     * @return 通知记录列表
     */
    List<FeRsvNotification> listRetryable(int maxRetry, int limit);
}
