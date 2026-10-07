package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvWaiting;
import org.flowengine.reservation.domain.enums.WaitingStatusEnum;
import org.flowengine.reservation.domain.repository.FeRsvWaitingRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvWaitingMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 候补队列仓储实现。
 * 20261007-chenweihua：{@link #offer} 用条件更新而不是直接 updateById，
 * 原因与抢单一致——时段释放时可能同时触发多次递补，
 * 若两个线程都读到「首位是 waiting」，就会给同一个人发两条递补通知并各占一个名额。
 * 条件更新让第二个线程影响行数为 0，直接跳过。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvWaitingRepositoryImpl implements FeRsvWaitingRepository {

    private final FeRsvWaitingMapper waitingMapper;

    private static final String NOT_DELETED = "0";
    private static final int MAX_BATCH = 500;

    @Override
    public int insert(FeRsvWaiting waiting) {
        return waitingMapper.insert(waiting);
    }

    @Override
    public int update(FeRsvWaiting waiting) {
        LambdaUpdateWrapper<FeRsvWaiting> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvWaiting::getId, waiting.getId())
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED);
        return waitingMapper.update(waiting, wrapper);
    }

    @Override
    public FeRsvWaiting selectBySlotAndUser(Long slotId, Long userId) {
        LambdaQueryWrapper<FeRsvWaiting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvWaiting::getSlotId, slotId)
            .eq(FeRsvWaiting::getUserId, userId)
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return waitingMapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvWaiting> listWaitingBySlot(Long slotId) {
        LambdaQueryWrapper<FeRsvWaiting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvWaiting::getSlotId, slotId)
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .in(FeRsvWaiting::getStatus, WaitingStatusEnum.WAITING.getCode(),
                WaitingStatusEnum.OFFERED.getCode())
            .orderByAsc(FeRsvWaiting::getSeq);
        return waitingMapper.selectList(wrapper);
    }

    @Override
    public int nextSeq(Long slotId) {
        // 取当前最大序号 +1。并发下两人可能拿到同一个序号，靠唯一约束 (slot_id, user_id) 与
        // 递补时的条件更新兜底——序号只是排队顺序的展示，重复序号不会导致名额多发。
        // 20261007-chenweihua 补充：调用方（joinWaiting）已先取 lockSeq 的时段级互斥锁，
        // 因此本方法的「读最大值」与随后的「插入」在同一把锁内，不再产生重复序号。
        LambdaQueryWrapper<FeRsvWaiting> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvWaiting::getSeq)
            .eq(FeRsvWaiting::getSlotId, slotId)
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvWaiting::getSeq)
            .last("LIMIT 1");
        FeRsvWaiting last = waitingMapper.selectOne(wrapper);
        return last == null || last.getSeq() == null ? 1 : last.getSeq() + 1;
    }

    @Override
    public void lockSeq(Long slotId) {
        waitingMapper.lockWaitingSeq(slotId == null ? 0L : slotId);
    }

    @Override
    public int offer(Long id, String expectStatus, LocalDateTime expireTime) {
        LambdaUpdateWrapper<FeRsvWaiting> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvWaiting::getId, id)
            .eq(FeRsvWaiting::getStatus, expectStatus)
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .set(FeRsvWaiting::getStatus, WaitingStatusEnum.OFFERED.getCode())
            .set(FeRsvWaiting::getOfferTime, LocalDateTime.now())
            .set(FeRsvWaiting::getOfferExpireTime, expireTime)
            .setSql("notify_count = notify_count + 1")
            .set(FeRsvWaiting::getUpdateTime, LocalDateTime.now());
        return waitingMapper.update(null, wrapper);
    }

    @Override
    public List<FeRsvWaiting> listOfferExpired(LocalDateTime now, int limit) {
        LambdaQueryWrapper<FeRsvWaiting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvWaiting::getStatus, WaitingStatusEnum.OFFERED.getCode())
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .le(FeRsvWaiting::getOfferExpireTime, now)
            .orderByAsc(FeRsvWaiting::getSeq)
            .last("LIMIT " + Math.min(limit <= 0 ? MAX_BATCH : limit, MAX_BATCH));
        return waitingMapper.selectList(wrapper);
    }

    @Override
    public long countBySlotAndUser(Long slotId, Long userId) {
        LambdaQueryWrapper<FeRsvWaiting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvWaiting::getSlotId, slotId)
            .eq(FeRsvWaiting::getUserId, userId)
            .eq(FeRsvWaiting::getDelFlag, NOT_DELETED)
            .in(FeRsvWaiting::getStatus, WaitingStatusEnum.WAITING.getCode(),
                WaitingStatusEnum.OFFERED.getCode());
        return waitingMapper.selectCount(wrapper);
    }
}
