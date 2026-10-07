package org.flowengine.reservation.domain.repository.impl;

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
        return queueMapper.insert(ticket);
    }

    @Override
    public int update(FeRsvQueueTicket ticket) {
        LambdaUpdateWrapper<FeRsvQueueTicket> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getId, ticket.getId())
            .eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED);
        return queueMapper.update(ticket, wrapper);
    }

    @Override
    public int updateStatus(Long id, String expectStatus, String newStatus, Long windowId) {
        LambdaUpdateWrapper<FeRsvQueueTicket> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getId, id)
            .eq(FeRsvQueueTicket::getStatus, expectStatus)
            .eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED)
            .set(FeRsvQueueTicket::getStatus, newStatus)
            .set(windowId != null, FeRsvQueueTicket::getWindowId, windowId)
            .set(FeRsvQueueTicket::getCalledTime, LocalDateTime.now())
            .setSql("call_count = call_count + 1")
            .set(FeRsvQueueTicket::getUpdateTime, LocalDateTime.now());
        return queueMapper.update(null, wrapper);
    }

    @Override
    public FeRsvQueueTicket selectByTicketNo(String ticketNo) {
        if (StringUtils.isBlank(ticketNo)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvQueueTicket> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getTicketNo, ticketNo.trim())
            .eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return queueMapper.selectOne(wrapper);
    }

    @Override
    public FeRsvQueueTicket selectByOrder(Long orderId) {
        if (orderId == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvQueueTicket> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getOrderId, orderId)
            .eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvQueueTicket::getId)
            .last("LIMIT 1");
        return queueMapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvQueueTicket> listQueue(String queueType, List<String> statuses, int limit) {
        LambdaQueryWrapper<FeRsvQueueTicket> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(queueType), FeRsvQueueTicket::getQueueType, queueType)
            .in(statuses != null && !statuses.isEmpty(), FeRsvQueueTicket::getStatus, statuses)
            .orderByAsc(FeRsvQueueTicket::getCreateTime)
            .last("LIMIT " + Math.min(limit <= 0 ? MAX_BATCH : limit, 500));
        return queueMapper.selectList(wrapper);
    }

    @Override
    public int countSince(String queueType, LocalDateTime since) {
        LambdaQueryWrapper<FeRsvQueueTicket> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvQueueTicket::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(queueType), FeRsvQueueTicket::getQueueType, queueType)
            .ge(since != null, FeRsvQueueTicket::getCreateTime, since);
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
