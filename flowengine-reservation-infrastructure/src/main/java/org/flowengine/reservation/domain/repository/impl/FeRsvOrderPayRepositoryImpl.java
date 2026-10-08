package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvOrderPay;
import org.flowengine.reservation.domain.repository.FeRsvOrderPayRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderPayMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 支付/退费流水仓储实现。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvOrderPayRepositoryImpl implements FeRsvOrderPayRepository {

    private final FeRsvOrderPayMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvOrderPay selectById(Long id) {
        return id == null ? null : mapper.selectById(id);
    }

    @Override
    public FeRsvOrderPay selectByTrade(Long orderId, String direction, String tradeNo) {
        return mapper.selectOne(new LambdaQueryWrapper<FeRsvOrderPay>()
                .eq(FeRsvOrderPay::getOrderId, orderId)
                .eq(FeRsvOrderPay::getDirection, direction)
                .eq(FeRsvOrderPay::getTradeNo, tradeNo)
                .eq(FeRsvOrderPay::getDelFlag, NOT_DELETED)
                .last("LIMIT 1"));
    }

    @Override
    public int insert(FeRsvOrderPay pay) {
        return mapper.insert(pay);
    }

    @Override
    public int transitionStatus(Long id, String expectStatus, String nextStatus,
                                java.time.LocalDateTime timePoint, Long operatorUserId) {
        return mapper.transitionStatus(id, expectStatus, nextStatus, timePoint, operatorUserId);
    }

    @Override
    public List<FeRsvOrderPay> listByOrder(Long orderId) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvOrderPay>()
                .eq(FeRsvOrderPay::getOrderId, orderId)
                .eq(FeRsvOrderPay::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvOrderPay::getCreateTime));
    }
}
