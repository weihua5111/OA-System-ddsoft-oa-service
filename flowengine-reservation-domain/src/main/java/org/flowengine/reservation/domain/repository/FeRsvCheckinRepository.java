package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvCheckin;

import java.util.List;

/**
 * 签到记录仓储。
 * 20261007-chenweihua：签到与爽约是一对反命题——有没有签到记录决定了这单算不算爽约，
 * 所以本仓储同时承担「写签到」与「查有没有签到」两个职责，
 * 不拆到订单仓储里，免得爽约判定时要去猜订单表上那个 checkin_time 到底更新过几次。
 */
public interface FeRsvCheckinRepository {

    /**
     * 写入签到记录。
     *
     * @param checkin 签到记录
     * @return 影响行数
     */
    int insert(FeRsvCheckin checkin);

    /**
     * 列出订单的签到记录。
     *
     * @param orderId 订单主键
     * @return 签到记录列表，按时间升序
     */
    List<FeRsvCheckin> listByOrder(Long orderId);

    /**
     * 订单是否已有成功签到（含迟到）。
     *
     * @param orderId 订单主键
     * @return true=已签到
     */
    boolean existsSuccess(Long orderId);

    /**
     * 统计用户在区间内的爽约次数（限制名单累计用）。
     *
     * @param userId  用户主键
     * @param serviceId 服务主键，为空表示不限
     * @param from    起始时间
     * @return 爽约单量
     */
    long countNoshow(Long userId, Long serviceId, java.time.LocalDateTime from);
}
