package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.valueobject.OrderStatAggRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 订单聚合只读查询端口。
 * 20261007-chenweihua：P5。统计快照生成与 BI 大屏取数只读订单表，
 * 不写订单、不改 A3 的状态机——因此单开一个最小只读端口，
 * 与 A3 负责的 FeRsvOrderRepository（订单生命周期）完全解耦：
 * 本端口只有一条聚合 SQL，A3 后续怎么演进订单仓储都不影响这里。
 */
public interface FeRsvOrderStatQueryRepository {

    /**
     * 按日期区间聚合订单基础计数（按 日期×部门×服务 分组）。
     *
     * @param dateFrom 起始日期（含）
     * @param dateTo   结束日期（含）
     * @return 聚合行列表
     */
    List<OrderStatAggRow> listOrderAgg(LocalDate dateFrom, LocalDate dateTo);
}
