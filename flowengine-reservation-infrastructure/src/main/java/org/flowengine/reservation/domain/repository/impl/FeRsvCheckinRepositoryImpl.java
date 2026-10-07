package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvCheckin;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.repository.FeRsvCheckinRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvCheckinMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 签到记录仓储实现。
 * 20261007-chenweihua：{@link #countNoshow} 统计的是「订单被标定为爽约」的次数，
 * 而爽约标记落在 fe_rsv_order.noshow_flag 上、签到记录本身并不区分爽约——
 * 所以这里按订单表统计，不是签到表。放在本仓储是因为调用方问的是「签到相关的爽约」，
 * 让它自己去订单仓储查反而更容易把口径写错。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvCheckinRepositoryImpl implements FeRsvCheckinRepository {

    private final FeRsvCheckinMapper checkinMapper;
    private final FeRsvOrderMapper orderMapper;

    private static final String NOT_DELETED = "0";
    private static final String NOSHOW_YES = "1";

    @Override
    public int insert(FeRsvCheckin checkin) {
        return checkinMapper.insert(checkin);
    }

    @Override
    public List<FeRsvCheckin> listByOrder(Long orderId) {
        LambdaQueryWrapper<FeRsvCheckin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvCheckin::getOrderId, orderId)
            .eq(FeRsvCheckin::getDelFlag, NOT_DELETED)
            .orderByAsc(FeRsvCheckin::getCheckinTime);
        return checkinMapper.selectList(wrapper);
    }

    @Override
    public boolean existsSuccess(Long orderId) {
        LambdaQueryWrapper<FeRsvCheckin> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvCheckin::getId)
            .eq(FeRsvCheckin::getOrderId, orderId)
            .eq(FeRsvCheckin::getDelFlag, NOT_DELETED)
            .in(FeRsvCheckin::getResult, List.of("success", "late"))
            .last("LIMIT 1");
        return checkinMapper.selectCount(wrapper) > 0;
    }

    @Override
    public long countNoshow(Long userId, Long serviceId, LocalDateTime from) {
        if (userId == null) {
            return 0L;
        }
        LambdaQueryWrapper<FeRsvOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrder::getApplicantUserId, userId)
            .eq(FeRsvOrder::getNoshowFlag, NOSHOW_YES)
            .eq(FeRsvOrder::getDelFlag, NOT_DELETED)
            .eq(serviceId != null, FeRsvOrder::getServiceId, serviceId)
            .ge(from != null, FeRsvOrder::getStartTime, from);
        return orderMapper.selectCount(wrapper);
    }
}
