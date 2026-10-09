package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.reservation.infrastructure.persistence.FeRsvWaitingPO;
import org.flowengine.reservation.domain.entity.FeRsvWaiting;

/**
 * FeRsvWaiting 数据访问。
 * 20261007-chenweihua：除一个锁原语外，只继承 BaseMapper，不额外声明方法。
 * MyBatis-Plus 的条件构造器已覆盖本表全部读写形态（含 version 乐观锁条件更新），
 * 再多写一个方法就等于把 SQL 从仓储实现挪到 Mapper，
 * 结果是「del_flag 在哪里过滤」变成两处都能写、两处都可能漏。
 */
public interface FeRsvWaitingMapper extends BaseMapper<FeRsvWaitingPO> {

    /**
     * 候补序号互斥锁（PostgreSQL 事务级咨询锁）。
     *
     * <p>与 {@link FeRsvQueueTicketMapper#lockTicketSeq} 同理：锁原语不是表读写，
     * 不涉及 {@code del_flag}，故不受上面那条约定的约束。
     *
     * <p>候补序号是「前面还有几位」的计算依据。原先靠「取 MAX(seq)+1」在并发下可能
     * 两人拿到同一序号——虽然不会多发名额，但会让大屏与用户端显示错的排队位置，
     * 而用户正是据此决定「要不要等」。按时段加锁即可消除。
     *
     * @param slotId 时段主键，不同时段之间互不影响
     */
    @Select("SELECT pg_advisory_xact_lock(hashtext(concat('rsv:waiting:seq:', #{slotId})))::text")
    String lockWaitingSeq(@Param("slotId") Long slotId);
}
