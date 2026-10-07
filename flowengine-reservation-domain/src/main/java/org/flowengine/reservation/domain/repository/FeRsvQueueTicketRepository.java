package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvQueueTicket;

import java.util.List;

/**
 * 排队叫号票仓储。
 * 20261007-chenweihua：叫号是现场高并发场景（一个大厅几十个窗口同时叫），
 * 状态推进同样走条件更新：{@code status} 从 waiting 到 calling、从 calling 到 done/passed，
 * 影响行数 0 说明这张票刚被别的窗口处理了，必须返回明确提示而不是重复叫号。
 */
public interface FeRsvQueueTicketRepository {

    /**
     * 取号。
     *
     * @param ticket 叫号票
     * @return 影响行数
     */
    int insert(FeRsvQueueTicket ticket);

    /**
     * 更新叫号票。
     *
     * @param ticket 叫号票，必须带 id
     * @return 影响行数
     */
    int update(FeRsvQueueTicket ticket);

    /**
     * 条件推进状态。
     *
     * @param id          叫号票主键
     * @param expectStatus 期望的当前状态
     * @param newStatus   新状态
     * @param windowId    窗口，可空
     * @return 影响行数，0 表示状态已被他人推进
     */
    int updateStatus(Long id, String expectStatus, String newStatus, Long windowId);

    /**
     * 按票号查。
     *
     * @param ticketNo 票号
     * @return 叫号票，无则返回 null
     */
    FeRsvQueueTicket selectByTicketNo(String ticketNo);

    /**
     * 按订单查。
     *
     * @param orderId 订单主键
     * @return 叫号票，无则返回 null
     */
    FeRsvQueueTicket selectByOrder(Long orderId);

    /**
     * 列出队列中的票（大屏展示用）。
     *
     * @param queueType 队列类型，为空则不限
     * @param statuses  状态集合
     * @param limit     条数上限
     * @return 叫号票列表，按取号顺序升序
     */
    List<FeRsvQueueTicket> listQueue(String queueType, List<String> statuses, int limit);

    /**
     * 统计某队列在指定时刻之后已发出的票数（票号序号用）。
     * 20261007-chenweihua：票号形如 {@code A1007003}（队列字母 + MMdd + 3 位序号），
     * 序号必须来自「当天该队列已发多少张」这个计数。原实现用
     * {@code listQueue(...).size() + 1}，而 {@code listQueue} 有 200 条上限——
     * 当天第 201 张票开始序号回落，票号与已有票重复，而 {@code ticket_no} 上有唯一索引，
     * 结果是取号直接报数据库约束错误。用 COUNT 既正确又不必把行拉回来。
     *
     * @param queueType 队列类型，为空则不限
     * @param since     起始时刻（当天 00:00），为空则统计全部
     * @return 票数
     */
    int countSince(String queueType, java.time.LocalDateTime since);

    /**
     * 对某队列的取号序号加互斥锁（须在事务内调用，锁随事务结束释放）。
     * 20261007-chenweihua：{@link #countSince} 与后续 {@code insert} 之间存在竞态，
     * 并发取号会算出同一序号而 {@code ticket_no} 上有唯一索引。
     * 调用方须在「算序号 + 插入」之前获取本锁。
     *
     * @param queueType 队列类型
     */
    void lockSeq(String queueType);
}
