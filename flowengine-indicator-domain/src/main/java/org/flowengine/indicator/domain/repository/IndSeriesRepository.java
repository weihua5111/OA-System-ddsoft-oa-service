package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndMonthSeries;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 月度序列仓储端口。取每指标最大 stat_year 的 HQ 口径 12 期序列，
 * 未出数月份 thisYear 元素为 null（保留 12 槽，趋势图自然断点）。
 */
public interface IndSeriesRepository {

    /** 单指标最新年度序列；无数据返回 null */
    IndMonthSeries findLatest(String indicatorId);

    /** 批量：key = indicatorId；无数据的指标不出现在 map 中 */
    Map<String, IndMonthSeries> findLatestByIndicatorIds(Collection<String> indicatorIds);

    /** 覆盖最新年度 HQ 口径的月度计划（缺行插入）；plan 须恰好 12 项，由应用层校验 */
    void savePlan(String indicatorId, List<Double> plan);
}