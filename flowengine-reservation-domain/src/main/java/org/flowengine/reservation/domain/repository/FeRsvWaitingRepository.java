package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvWaiting;

import java.util.List;

/**
 * 候补队列仓储。
 * 20261007-chenweihua：候补的难点在「并发递补」——一个时段释放一个名额时，
 * 可能有多个取消同时发生，必须保证同一个人不会被通知两次、也不会被两个人同时递补。
 * 因此递补的通知动作也走条件更新（status 从 waiting 变 offered），
 * 影响行数 0 就说明这条已经被别人处理了，直接跳过。
 */
public interface FeRsvWaitingRepository {

    /**
     * 加入候补队列。
     *
     * @param waiting 候补条目
     * @return 影响行数
     */
    int insert(FeRsvWaiting waiting);

    /**
     * 更新候补条目。
     *
     * @param waiting 候补条目，必须带 id
     * @return 影响行数
     */
    int update(FeRsvWaiting waiting);

    /**
     * 取用户在某时段的候补条目。
     *
     * @param slotId 时段主键
     * @param userId 用户主键
     * @return 候补条目，无则返回 null
     */
    FeRsvWaiting selectBySlotAndUser(Long slotId, Long userId);

    /**
     * 列出时段上排队中的候补（按序号升序）。
     *
     * @param slotId 时段主键
     * @return 候补条目列表
     */
    List<FeRsvWaiting> listWaitingBySlot(Long slotId);

    /**
     * 取时段的下一个排队序号。
     *
     * @param slotId 时段主键
     * @return 新序号（当前最大序号 + 1）
     */
    int nextSeq(Long slotId);

    /**
     * 条件通知首位候补（waiting → offered）。
     *
     * @param id            候补条目主键
     * @param expectStatus  期望的当前状态
     * @param expireTime    递补确认截止时间
     * @return 影响行数，0 表示已被他人处理
     */
    int offer(Long id, String expectStatus, java.time.LocalDateTime expireTime);

    /**
     * 列出已通知但超时的候补（定时任务顺延用）。
     *
     * @param now   当前时间
     * @param limit 单次上限
     * @return 候补条目列表
     */
    List<FeRsvWaiting> listOfferExpired(java.time.LocalDateTime now, int limit);

    /**
     * 统计用户在时段的候补数量（防重复排队）。
     *
     * @param slotId 时段主键
     * @param userId 用户主键
     * @return 条数
     */
    long countBySlotAndUser(Long slotId, Long userId);

    /**
     * 对某时段的候补序号加互斥锁（须在事务内调用，锁随事务结束释放）。
     * 20261007-chenweihua：{@link #nextSeq} 取的是 {@code MAX(seq)+1}，
     * 并发加入候补会算出同一序号，导致「前面还有几位」算错。
     *
     * @param slotId 时段主键
     */
    void lockSeq(Long slotId);
}
