package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvGrabPool;
import org.flowengine.reservation.domain.entity.FeRsvOrderConfirm;
import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.domain.entity.FeRsvOrderTask;

import java.util.List;

/**
 * 派单、确认与受约人待办仓储。
 * 20261007-chenweihua：派单记录、双确认记录、受约人待办、抢单池四张表是
 * 「把单交给谁、对方答不答应」这一件事的四个侧面，收口在一个仓储里，
 * 才能让一次派单的写操作落在同一处事务边界内。
 */
public interface FeRsvOrderDispatchRepository {

    // ===== 派单记录 =====

    /**
     * 写入派单记录。
     *
     * @param dispatch 派单记录
     * @return 影响行数
     */
    int insertDispatch(FeRsvOrderDispatch dispatch);

    /**
     * 更新派单记录的接单结果。
     *
     * @param dispatch 派单记录，必须带 id
     * @return 影响行数
     */
    int updateDispatch(FeRsvOrderDispatch dispatch);

    /**
     * 列出订单的全部派单记录（按序号升序）。
     *
     * @param orderId 订单主键
     * @return 派单记录列表
     */
    List<FeRsvOrderDispatch> listDispatch(Long orderId);

    /**
     * 取订单当前待接单的那条派单记录。
     *
     * @param orderId 订单主键
     * @return 派单记录，无则返回 null
     */
    FeRsvOrderDispatch selectPendingDispatch(Long orderId);

    /**
     * 该订单已被派过几次（顺延次数上限校验用）。
     *
     * @param orderId 订单主键
     * @return 派单次数
     */
    long countDispatch(Long orderId);

    // ===== 确认记录 =====

    /**
     * 写入确认记录。
     *
     * @param confirm 确认记录
     * @return 影响行数
     */
    int insertConfirm(FeRsvOrderConfirm confirm);

    /**
     * 列出订单的确认记录。
     *
     * @param orderId 订单主键
     * @return 确认记录列表
     */
    List<FeRsvOrderConfirm> listConfirm(Long orderId);

    // ===== 受约人待办 =====

    /**
     * 写入受约人待办。
     *
     * @param task 待办
     * @return 影响行数
     */
    int insertTask(FeRsvOrderTask task);

    /**
     * 更新待办。
     *
     * @param task 待办，必须带 id
     * @return 影响行数
     */
    int updateTask(FeRsvOrderTask task);

    /**
     * 取受约人在某订单上的待处理任务。
     *
     * @param orderId   订单主键
     * @param assigneeId 受约人
     * @param taskType  任务类型
     * @return 待办，无则返回 null
     */
    FeRsvOrderTask selectPendingTask(Long orderId, Long assigneeId, String taskType);

    /**
     * 按主键取待办。
     * 20261007-chenweihua：受约人端以「待办」为入口，点击时手上只有待办主键，
     * 若没有这个方法就得把该受约人的全部待办拉回来在内存里找——
     * 待办量大时那是几百行数据换一行主键查询。
     *
     * @param id 待办主键
     * @return 待办，无则返回 null
     */
    FeRsvOrderTask selectTaskById(Long id);

    /**
     * 列出受约人的待办任务。
     *
     * @param assigneeId 受约人
     * @param statuses   任务状态
     * @return 待办列表
     */
    List<FeRsvOrderTask> listTaskByAssignee(Long assigneeId, List<String> statuses);

    /**
     * 列出某订单下的待办任务。
     * 20261007-chenweihua：履约完成时要关掉该单上未完成的受约人待办。
     * 不能用「按受约人查全部待办再在内存里按 orderId 过滤」——受约人手上可能有几十单，
     * 为了找 1 条而拉回几十条，且过滤逻辑散在应用层，容易漏掉「同一单多个待办」的情况。
     *
     * @param orderId  订单主键
     * @param statuses 任务状态，为空表示不限
     * @return 待办列表
     */
    List<FeRsvOrderTask> listTaskByOrder(Long orderId, List<String> statuses);

    // ===== 抢单池 =====

    /**
     * 放入抢单池。
     *
     * @param pool 抢单池条目
     * @return 影响行数
     */
    int insertGrabPool(FeRsvGrabPool pool);

    /**
     * 抢单（条件更新，先到先得）。
     * 实现必须是单条 UPDATE 带 {@code status='in_pool' AND version=?} 谓词，
     * 影响行数 0 即已被他人抢走，调用方必须转成明确提示。
     *
     * @param orderId      订单主键
     * @param userId       抢单人
     * @param expectVersion 期望的当前版本号
     * @return 影响行数，0 表示已被抢走或超时
     */
    int claimGrabPool(Long orderId, Long userId, int expectVersion);

    /**
     * 取抢单池条目。
     *
     * @param orderId 订单主键
     * @return 条目，无则返回 null
     */
    FeRsvGrabPool selectGrabPool(Long orderId);

    /**
     * 更新抢单池条目。
     *
     * @param pool 条目，必须带 id
     * @return 影响行数
     */
    int updateGrabPool(FeRsvGrabPool pool);

    /**
     * 列出在池中的条目（抢单池页面与超时任务用）。
     *
     * @param deadline 领取截止早于该值（超时判定）
     * @param limit    单次上限
     * @return 条目列表
     */
    List<FeRsvGrabPool> listInPool(java.time.LocalDateTime deadline, int limit);
}
