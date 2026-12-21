package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.stat.AssetDashboardStat;

import java.util.List;

/**
 * 工作台指标聚合端口。20261220-chenweihua：每个方法一条聚合 SQL，
 * 禁止在应用层循环查明细拼指标。
 */
public interface AssetDashboardRepository {

    AssetDashboardStat.Kpi kpi(String tenantId);

    List<AssetDashboardStat.StatusCount> statusCounts(String tenantId);

    List<AssetDashboardStat.CategoryValue> categoryValues(String tenantId, int limit);

    /** 按期间倒序取最近 limit 期，调用方负责反转成时间升序。 */
    List<AssetDashboardStat.PeriodAmount> depreciationByPeriod(String tenantId, int limit);

    List<AssetDashboardStat.RepairTop> repairTop(String tenantId, int limit);

    long inflightBillCount(String tenantId);

    List<AssetDashboardStat.BillTodo> inflightBills(String tenantId, int limit);

    long spareShortageCount(String tenantId);

    List<AssetDashboardStat.SpareShortage> spareShortages(String tenantId, int limit);

    AssetDashboardStat.InventoryBrief inventoryBrief(String tenantId);

    List<AssetDashboardStat.EventItem> recentEvents(String tenantId, int limit);
}
