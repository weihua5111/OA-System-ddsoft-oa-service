package org.flowengine.reservation.domain.gateway;

import org.flowengine.reservation.domain.valueobject.SlotReservation;

import java.util.List;

/**
 * 时段库存端口（运行域 → 配置域）。
 * 20261007-chenweihua：预约系统最要命的问题就是超卖——两个人同时抢到最后一个名额。
 * 本端口把「占位」与「释放」两个动作收口到库存实现（P2-13 / P2-14），
 * 运行域只管在正确的时机调用，绝不自己写 {@code UPDATE fe_rsv_slot}。
 *
 * <p><b>契约</b>：占位必须是一条条件更新
 * {@code UPDATE fe_rsv_slot SET booked_count = booked_count + n, version = version + 1
 * WHERE id = ? AND booked_count + n <= capacity AND version = ?}，
 * 影响行数 0 时必须抛业务异常让调用方看到「时段已满」。
 * 先查后写在并发下必然超卖，且超卖表现为「两个人都有订单、现场只有一把椅子」，
 * 属于最严重的一类事故，且不会在日志里留下任何异常。
 */
public interface SlotInventoryGateway {

    /**
     * 占用时段库存。
     *
     * @param orderId      预约单主键，用于库存流水的归属
     * @param reservations 要占用的时段与份数
     * @throws org.flowengine.common.core.exception.ServiceException 任一时段容量不足时抛出
     */
    void reserve(Long orderId, List<SlotReservation> reservations);

    /**
     * 释放时段库存（取消 / 改约 / 驳回时调用）。
     *
     * @param orderId      预约单主键
     * @param reservations 要释放的时段与份数；为空表示无占用，直接返回
     */
    void release(Long orderId, List<SlotReservation> reservations);
}
