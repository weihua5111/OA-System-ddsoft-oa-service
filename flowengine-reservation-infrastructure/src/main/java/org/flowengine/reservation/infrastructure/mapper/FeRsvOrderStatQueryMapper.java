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
 *
 * <p><b>为何保留 XML（规范 §5.7「零 XML」的显式例外）</b>：本查询用
 * {@code COUNT(*) FILTER (WHERE ...)} 一次扫描算出 book/done/cancel/noshow 四个口径，
 * 且 GROUP BY 的是 {@code COALESCE(...)} 表达式。{@code LambdaQueryWrapper} 无法表达
 * 聚合过滤（FILTER），也无法表达「SELECT 表达式与 GROUP BY 表达式逐字一致」这条 PG 硬约束；
 * 改用 {@code select("...")} 拼字符串只会把裸 SQL 从 XML 搬进 Java，可读性更差。
 * 故此处保留 XML，属有意为之而非遗漏。
 */
@Mapper
public interface FeRsvOrderStatQueryMapper {

    List<OrderStatAggRow> listOrderAgg(@Param("dateFrom") LocalDate dateFrom, @Param("dateTo") LocalDate dateTo);
}
