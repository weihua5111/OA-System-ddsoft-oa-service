package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvOrderPay;
import org.flowengine.reservation.domain.repository.FeRsvOrderPayRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderPayMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderPayConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPayPO;

/**
 * 支付/退费流水仓储实现。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvOrderPayRepositoryImpl implements FeRsvOrderPayRepository {

    private final FeRsvOrderPayMapper mapper;

    private static final String NOT_DELETED = "0";
    /** 支付成功：该方向落 paid_time */
    private static final String SUCCESS = "success";
    /** 退费完成：该方向落 refund_time */
    private static final String REFUNDED = "refunded";

    @Override
    public FeRsvOrderPay selectById(Long id) {
        return id == null ? null : FeRsvOrderPayConverter.toDomain(mapper.selectById(id));
    }

    @Override
    public FeRsvOrderPay selectByTrade(Long orderId, String direction, String tradeNo) {
        return FeRsvOrderPayConverter.toDomain(mapper.selectOne(new LambdaQueryWrapper<FeRsvOrderPayPO>()
                .eq(FeRsvOrderPayPO::getOrderId, orderId)
                .eq(FeRsvOrderPayPO::getDirection, direction)
                .eq(FeRsvOrderPayPO::getTradeNo, tradeNo)
                .eq(FeRsvOrderPayPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1")));
    }

    @Override
    public int insert(FeRsvOrderPay pay) {
        return mapper.insert(FeRsvOrderPayConverter.toPO(pay));
    }

    /**
     * 状态推进。
     * 20261009-chenweihua：原先走 XML（规范 §5.7 要求零 XML），改用条件构造器表达同一语义：
     * <ul>
     *   <li>{@code expectStatus} 谓词原样保留——没有它就会出现并发回退与重复回调；</li>
     *   <li>原 SQL 的 {@code paid_time = CASE WHEN next='success' THEN COALESCE(#{timePoint}, now()) ELSE paid_time END}
     *       等价于「仅当方向为 success 时才 set 该列」，未 set 即保持原值；</li>
     *   <li>{@code COALESCE(#{operatorUserId}, operator_user_id)} 同理，operatorUserId 为空时不下发该 set。</li>
     * </ul>
     */
    @Override
    public int transitionStatus(Long id, String expectStatus, String nextStatus,
                                java.time.LocalDateTime timePoint, Long operatorUserId) {
        LambdaUpdateWrapper<FeRsvOrderPayPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderPayPO::getId, id)
                .eq(FeRsvOrderPayPO::getStatus, expectStatus)
                .eq(FeRsvOrderPayPO::getDelFlag, NOT_DELETED)
                .set(FeRsvOrderPayPO::getStatus, nextStatus)
                .set(FeRsvOrderPayPO::getUpdateTime, java.time.LocalDateTime.now());
        if (SUCCESS.equals(nextStatus)) {
            wrapper.set(FeRsvOrderPayPO::getPaidTime,
                    timePoint != null ? timePoint : java.time.LocalDateTime.now());
        }
        if (REFUNDED.equals(nextStatus)) {
            wrapper.set(FeRsvOrderPayPO::getRefundTime,
                    timePoint != null ? timePoint : java.time.LocalDateTime.now());
        }
        if (operatorUserId != null) {
            wrapper.set(FeRsvOrderPayPO::getOperatorUserId, operatorUserId);
        }
        return mapper.update(FeRsvOrderPayConverter.toPO(null), wrapper);
    }

    @Override
    public List<FeRsvOrderPay> listByOrder(Long orderId) {
        return mapper.selectList(new LambdaQueryWrapper<FeRsvOrderPayPO>()
                .eq(FeRsvOrderPayPO::getOrderId, orderId)
                .eq(FeRsvOrderPayPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvOrderPayPO::getCreateTime)).stream().map(FeRsvOrderPayConverter::toDomain).toList();
    }
}
