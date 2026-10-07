package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvOrderChange;
import org.flowengine.reservation.domain.entity.FeRsvOrderTrace;

import java.util.List;

/**
 * 轨迹与变更记录仓储。
 * 20261007-chenweihua：轨迹（状态怎么变的）与变更（内容怎么变的）总是一起写——
 * 改约要同时落「状态未变但时间改了」的轨迹与「旧值/新值」的变更记录，
 * 分开两个仓储会让调用方有概率漏写其中一条，而漏写的结果是这单从此无法解释。
 */
public interface FeRsvOrderTraceRepository {

    /**
     * 追加一条轨迹（只插入，永不更新）。
     *
     * @param trace 轨迹
     * @return 影响行数
     */
    int insertTrace(FeRsvOrderTrace trace);

    /**
     * 列出订单的全部轨迹，按发生顺序升序。
     *
     * @param orderId 订单主键
     * @return 轨迹列表
     */
    List<FeRsvOrderTrace> listTrace(Long orderId);

    /**
     * 写入一条变更记录。
     *
     * @param change 变更记录
     * @return 影响行数
     */
    int insertChange(FeRsvOrderChange change);

    /**
     * 列出订单的全部变更记录。
     *
     * @param orderId 订单主键
     * @return 变更记录列表
     */
    List<FeRsvOrderChange> listChange(Long orderId);

    /**
     * 统计某类型的变更次数（改约次数上限校验用）。
     *
     * @param orderId    订单主键
     * @param changeType 变更类型
     * @return 次数
     */
    long countChange(Long orderId, String changeType);
}
