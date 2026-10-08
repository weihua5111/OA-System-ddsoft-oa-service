package org.flowengine.reservation.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.valueobject.OrderStatAggRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 订单聚合只读 Mapper（P5 统计/BI 专用）。
 * 20261007-chenweihua：只 SELECT，不写 fe_rsv_order 一个字段——
 * 订单写路径完全归 A3，这里读的是已提交数据，天然无并发冲突。
 */
@Mapper
public interface FeRsvOrderStatQueryMapper {

    List<OrderStatAggRow> listOrderAgg(@Param("dateFrom") LocalDate dateFrom, @Param("dateTo") LocalDate dateTo);
}
