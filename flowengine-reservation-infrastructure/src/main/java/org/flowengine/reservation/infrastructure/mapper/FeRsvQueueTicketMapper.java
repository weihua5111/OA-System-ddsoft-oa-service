package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.reservation.infrastructure.persistence.FeRsvQueueTicketPO;
import org.flowengine.reservation.domain.entity.FeRsvQueueTicket;

/**
 * FeRsvQueueTicket 数据访问。
 * 20261007-chenweihua：除一个锁原语外，只继承 BaseMapper，不额外声明方法。
 * MyBatis-Plus 的条件构造器已覆盖本表全部读写形态（含 version 乐观锁条件更新），
 * 再多写一个方法就等于把 SQL 从仓储实现挪到 Mapper，
 * 结果是「del_flag 在哪里过滤」变成两处都能写、两处都可能漏。
 */
public interface FeRsvQueueTicketMapper extends BaseMapper<FeRsvQueueTicketPO> {

    /**
     * 取号序号互斥锁（PostgreSQL 事务级咨询锁）。
     *
     * <p><b>为什么这里破例声明方法</b>：它不是一次表读写，不涉及 {@code del_flag} 过滤，
     * 而是一个纯锁原语——上面那条「不额外声明方法」的理由（避免过滤条件散落两处）对它不适用。
     *
     * <p><b>为什么需要锁</b>：「当天已发票数 + 1」与「插入」之间没有锁，
     * 并发取号会算出同一序号；而 {@code ticket_no} 上有唯一索引 {@code uk_rsv_queue_no}，
     * 撞上就是一个数据库约束错，用户看到 500。加锁后「算序号 + 插入」对同一队列串行。
     *
     * <p>锁随事务提交/回滚自动释放，不需要手工解锁。键前缀 {@code rsv:queue:ticket:}
     * 用于与其它模块的咨询锁编号隔离，避免无意中互斥。
     *
     * @param queueType 队列类型，不同队列之间互不影响
     */
    @Select("SELECT pg_advisory_xact_lock(hashtext(concat('rsv:queue:ticket:', #{queueType})))::text")
    String lockTicketSeq(@Param("queueType") String queueType);
}
