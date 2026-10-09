package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvQueueTicket;
import org.flowengine.reservation.domain.repository.FeRsvQueueTicketRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvQueueTicketMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvQueueTicketConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvQueueTicketPO;

/**
 * 排队叫号票仓储实现。
 * 20261007-chenweihua：{@link #updateStatus} 带状态谓词，
 * 因为叫号是「多个窗口同时点同一张票」的高发场景：
 * 若直接 updateById，两个窗口都会显示「正在呼叫 A003」，
 * 现场就会出现两个人同时被叫号、都站起来的情况。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvQueueTicketRepositoryImpl implements FeRsvQueueTicketRepository {

    private final FeRsvQueueTicketMapper queueMapper;

    private static final String NOT_DELETED = "0";
    private static final int MAX_BATCH = 200;

    @Override
    public int insert(FeRsvQueueTicket ticket) {
        return queueMapper.insert(FeRsvQueueTicketConverter.toPO(ticket));
    }

    @Override
    public int update(FeRsvQueueTicket ticket) {
        LambdaUpdateWrapper<FeRsvQueueTicketPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getId, ticket.getId())
            .eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED);
        return queueMapper.update(FeRsvQueueTicketConverter.toPO(ticket), wrapper);
    }

    @Override
    public int updateStatus(Long id, String expectStatus, String newStatus, Long windowId) {
        LambdaUpdateWrapper<FeRsvQueueTicketPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getId, id)
            .eq(FeRsvQueueTicketPO::getStatus, expectStatus)
            .eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED)
            .set(FeRsvQueueTicketPO::getStatus, newStatus)
            .set(windowId != null, FeRsvQueueTicketPO::getWindowId, windowId)
            .set(FeRsvQueueTicketPO::getCalledTime, LocalDateTime.now())
            .setSql("call_count = call_count + 1")
            .set(FeRsvQueueTicketPO::getUpdateTime, LocalDateTime.now());
        return queueMapper.update(FeRsvQueueTicketConverter.toPO(null), wrapper);
    }

    @Override
    public FeRsvQueueTicket selectByTicketNo(String ticketNo) {
        if (StringUtils.isBlank(ticketNo)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvQueueTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getTicketNo, ticketNo.trim())
            .eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return FeRsvQueueTicketConverter.toDomain(queueMapper.selectOne(wrapper));
    }

    @Override
    public FeRsvQueueTicket selectByOrder(Long orderId) {
        if (orderId == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvQueueTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getOrderId, orderId)
            .eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvQueueTicketPO::getId)
            .last("LIMIT 1");
        return FeRsvQueueTicketConverter.toDomain(queueMapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvQueueTicket> listQueue(String queueType, List<String> statuses, int limit) {
        LambdaQueryWrapper<FeRsvQueueTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(queueType), FeRsvQueueTicketPO::getQueueType, queueType)
            .in(statuses != null && !statuses.isEmpty(), FeRsvQueueTicketPO::getStatus, statuses)
            .orderByAsc(FeRsvQueueTicketPO::getCreateTime)
            .last("LIMIT " + Math.min(limit <= 0 ? MAX_BATCH : limit, 500));
        return queueMapper.selectList(wrapper).stream().map(FeRsvQueueTicketConverter::toDomain).toList();
    }

    @Override
    public int countSince(String queueType, LocalDateTime since) {
        LambdaQueryWrapper<FeRsvQueueTicketPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicketPO::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(queueType), FeRsvQueueTicketPO::getQueueType, queueType)
            .ge(since != null, FeRsvQueueTicketPO::getCreateTime, since);
        // selectCount 返回 Long；票数不会超过 int 范围，超了说明业务已经跑飞，
        // 这里截断而不是抛错——取号失败比票号重复更容易被现场感知
        Long count = queueMapper.selectCount(wrapper);
        return count == null ? 0 : Math.toIntExact(Math.min(count, Integer.MAX_VALUE));
    }

    @Override
    public void lockSeq(String queueType) {
        // 空队列类型也要加锁：它会被 nextTicketNo 归一成 default，两边必须用同一个键，
        // 否则「传空」与「传 default」会各自拿到一把锁，等于没锁
        queueMapper.lockTicketSeq(StringUtils.isBlank(queueType) ? "default" : queueType);
    }
}
