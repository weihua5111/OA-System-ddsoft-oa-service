package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvNotification;
import org.flowengine.reservation.domain.repository.FeRsvNotificationRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvNotificationMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvNotificationConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvNotificationPO;

/**
 * 通知发送记录仓储实现。
 * 20261007-chenweihua：待重试列表只取 {@code send_status = failed} 且重试次数未超限的记录，
 * 不含 pending——pending 是「还没发」而不是「发失败了」，
 * 把两者混在一起重试会导致同一条通知被并发发送两次。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvNotificationRepositoryImpl implements FeRsvNotificationRepository {

    private final FeRsvNotificationMapper notificationMapper;

    private static final String NOT_DELETED = "0";
    private static final String FAILED = "failed";
    private static final int MAX_BATCH = 200;

    @Override
    public int insert(FeRsvNotification notification) {
        return notificationMapper.insert(FeRsvNotificationConverter.toPO(notification));
    }

    @Override
    public int update(FeRsvNotification notification) {
        LambdaUpdateWrapper<FeRsvNotificationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvNotificationPO::getId, notification.getId())
            .eq(FeRsvNotificationPO::getDelFlag, NOT_DELETED);
        return notificationMapper.update(FeRsvNotificationConverter.toPO(notification), wrapper);
    }

    @Override
    public List<FeRsvNotification> listByOrder(Long orderId) {
        LambdaQueryWrapper<FeRsvNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotificationPO::getOrderId, orderId)
            .eq(FeRsvNotificationPO::getDelFlag, NOT_DELETED)
            .orderByAsc(FeRsvNotificationPO::getId);
        return notificationMapper.selectList(wrapper).stream().map(FeRsvNotificationConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvNotification> listRetryable(int maxRetry, int limit) {
        LambdaQueryWrapper<FeRsvNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotificationPO::getSendStatus, FAILED)
            .eq(FeRsvNotificationPO::getDelFlag, NOT_DELETED)
            .lt(FeRsvNotificationPO::getRetryCount, maxRetry)
            .orderByAsc(FeRsvNotificationPO::getId)
            .last("LIMIT " + Math.min(limit <= 0 ? MAX_BATCH : limit, MAX_BATCH));
        return notificationMapper.selectList(wrapper).stream().map(FeRsvNotificationConverter::toDomain).toList();
    }
}
