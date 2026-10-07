package org.flowengine.reservation.infrastructure.gateway;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.exception.ReservationDomainException;
import org.flowengine.reservation.domain.gateway.SlotInventoryGateway;
import org.flowengine.reservation.domain.valueobject.SlotReservation;
import org.flowengine.reservation.infrastructure.mapper.RsvSlotStockMapper;
import org.flowengine.reservation.infrastructure.po.RsvSlotStockPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 时段库存端口的默认实现。
 * 20261007-chenweihua：配置域（P2-13/P2-14）的 SlotInventoryService 尚未交付，
 * 但「占位不能超卖」是运行域的核心正确性，不能先留空实现等对方。
 * 因此这里用一条条件更新把语义做全，A2 的实现上线后本 Bean 自动让位。
 *
 * <p><b>本实现与 A2 的分工边界</b>：只做 fe_rsv_slot 的 booked_count 增减，
 * 不生成时段、不碰 locked_count（锁位是配置域的下单前临时占位机制）。
 * 运行域用不到锁位——它在下单事务里直接占正式库存，失败即整单回滚。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnMissingBean(SlotInventoryGateway.class)
public class DefaultSlotInventoryGateway implements SlotInventoryGateway {

    private final RsvSlotStockMapper slotStockMapper;

    /**
     * 单次占位的最大份数。
     * 20261007-chenweihua：取 1000 是为了挡住明显异常的入参（如前端传了 999999），
     * 避免一条 UPDATE 把 booked_count 顶穿 capacity 之后又被后续条件更新回滚，
     * 白白锁住整行。
     */
    private static final int MAX_QUANTITY = 1000;

    @Override
    public void reserve(Long orderId, List<SlotReservation> reservations) {
        if (reservations == null || reservations.isEmpty()) {
            return;
        }
        for (SlotReservation reservation : reservations) {
            int quantity = normalizeQuantity(reservation.getQuantity());
            RsvSlotStockPO stock = slotStockMapper.selectStock(reservation.getSlotId());
            if (stock == null) {
                throw new ServiceException("所选时段不存在或已下架，请重新选择时段");
            }
            int capacity = stock.getCapacity() == null ? 0 : stock.getCapacity();
            int version = stock.getVersion() == null ? 0 : stock.getVersion();
            int rows = slotStockMapper.reserve(reservation.getSlotId(), quantity, capacity, version);
            if (rows == 0) {
                // 走到这里就是抢位失败：容量不足或版本被他人推进。
                // 两种原因对用户是同一件事（这个时段没了），故统一提示，不再区分——
                // 区分只会让用户看到「请刷新重试」这种无用信息
                log.info("时段 {} 占位失败，order={} 需 {} 份", reservation.getSlotId(), orderId, quantity);
                throw ReservationDomainException.slotFull();
            }
        }
    }

    @Override
    public void release(Long orderId, List<SlotReservation> reservations) {
        if (reservations == null || reservations.isEmpty()) {
            return;
        }
        for (SlotReservation reservation : reservations) {
            int quantity = normalizeQuantity(reservation.getQuantity());
            RsvSlotStockPO stock = slotStockMapper.selectStock(reservation.getSlotId());
            if (stock == null) {
                // 时段已被删除（如运营清理历史库存）时不再报错：
                // 释放是善后动作，此时抛异常会让取消订单整体失败，
                // 结果是用户取消不了、名额也回不来，比静默跳过更糟
                log.warn("释放库存时时段 {} 已不存在，跳过，order={}", reservation.getSlotId(), orderId);
                continue;
            }
            int version = stock.getVersion() == null ? 0 : stock.getVersion();
            int rows = slotStockMapper.release(reservation.getSlotId(), quantity, version);
            if (rows == 0) {
                log.warn("释放库存未生效（版本冲突），order={} slot={}", orderId, reservation.getSlotId());
            }
        }
    }

    private static int normalizeQuantity(int quantity) {
        if (quantity <= 0) {
            return 1;
        }
        return Math.min(quantity, MAX_QUANTITY);
    }
}
