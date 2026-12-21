package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.vo.AssetDashboardVO;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.repository.AssetCategoryRepository;
import org.flowengine.asset.domain.model.repository.AssetDashboardRepository;
import org.flowengine.asset.domain.model.stat.AssetDashboardStat;
import org.flowengine.asset.domain.service.AssetDashboardPolicy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 资产工作台聚合编排。20261220-chenweihua：只搬运仓储聚合结果与分类名称，
 * 比率口径一律交给领域层 AssetDashboardPolicy，应用层不写业务规则。
 */
@Service
@RequiredArgsConstructor
public class AssetDashboardAppService {

    /** 分类原值分布取前 6 类，与页面「取前 6 类」文案一致。 */
    private static final int CATEGORY_LIMIT = 6;
    private static final int PERIOD_LIMIT = 6;
    private static final int REPAIR_TOP_LIMIT = 5;
    private static final int TODO_LIMIT = 5;
    private static final int EVENT_LIMIT = 6;

    private final AssetDashboardRepository dashboardRepository;
    private final AssetCategoryRepository categoryRepository;

    public AssetDashboardVO summary(AssetContext ctx) {
        String tenantId = ctx.tenantId();
        AssetDashboardVO vo = new AssetDashboardVO();
        vo.setAsOf(LocalDateTime.now());
        vo.setKpi(toKpi(ctx, dashboardRepository.kpi(tenantId)));
        vo.setStatusDistribution(dashboardRepository.statusCounts(tenantId).stream()
                .map(row -> {
                    AssetDashboardVO.StatusCount item = new AssetDashboardVO.StatusCount();
                    item.setStatus(row.status());
                    item.setCount(row.count());
                    return item;
                }).toList());
        vo.setCategoryValues(toCategoryValues(ctx, dashboardRepository.categoryValues(tenantId, CATEGORY_LIMIT)));
        vo.setDepreciationTrend(toTrend(ctx, dashboardRepository.depreciationByPeriod(tenantId, PERIOD_LIMIT)));
        vo.setRepairTop(toRepairTop(ctx, dashboardRepository.repairTop(tenantId, REPAIR_TOP_LIMIT)));
        vo.setBillInflightCount(dashboardRepository.inflightBillCount(tenantId));
        vo.setBillTodos(dashboardRepository.inflightBills(tenantId, TODO_LIMIT).stream()
                .map(AssetDashboardAppService::toBillTodo).toList());
        vo.setSpareShortageCount(dashboardRepository.spareShortageCount(tenantId));
        vo.setSpareShortages(dashboardRepository.spareShortages(tenantId, TODO_LIMIT).stream()
                .map(AssetDashboardAppService::toSpareShortage).toList());
        vo.setInventory(toInventory(dashboardRepository.inventoryBrief(tenantId)));
        vo.setRecentEvents(dashboardRepository.recentEvents(tenantId, EVENT_LIMIT).stream()
                .map(AssetDashboardAppService::toEvent).toList());
        return vo;
    }

    private AssetDashboardVO.Kpi toKpi(AssetContext ctx, AssetDashboardStat.Kpi stat) {
        AssetDashboardVO.Kpi kpi = new AssetDashboardVO.Kpi();
        kpi.setAssetTotal(stat.assetTotal());
        kpi.setFixedAssetCount(stat.fixedAssetCount());
        kpi.setFinalCount(stat.finalCount());
        kpi.setActiveCount(stat.activeCount());
        kpi.setIdleCount(stat.idleCount());
        kpi.setLongIdleCount(stat.longIdleCount());
        kpi.setIdleRate(AssetDashboardPolicy.idleRate(stat.idleCount(), stat.activeCount()));
        if (ctx.sensitive()) {
            kpi.setOriginalValue(stat.originalValue());
            kpi.setNetValue(stat.netValue());
            kpi.setAccumulatedDepreciation(stat.accumulatedDepreciation());
            kpi.setNetValueRate(AssetDashboardPolicy.netValueRate(stat.netValue(), stat.originalValue()));
            kpi.setIdleValueRate(AssetDashboardPolicy.idleValueRate(stat.idleOriginalValue(),
                    stat.activeOriginalValue()));
        }
        return kpi;
    }

    private List<AssetDashboardVO.CategoryValue> toCategoryValues(AssetContext ctx,
                                                                 List<AssetDashboardStat.CategoryValue> rows) {
        List<Long> ids = rows.stream().map(AssetDashboardStat.CategoryValue::categoryId).toList();
        Map<Long, AssetCategory> categories = ids.isEmpty() ? Map.of()
                : categoryRepository.findByIds(ctx.tenantId(), ids).stream()
                        .collect(Collectors.toMap(AssetCategory::getId, Function.identity(), (a, b) -> a));
        return rows.stream().map(row -> {
            AssetDashboardVO.CategoryValue item = new AssetDashboardVO.CategoryValue();
            item.setCategoryId(String.valueOf(row.categoryId()));
            AssetCategory category = categories.get(row.categoryId());
            item.setCategoryName(category == null ? "未分类" : category.getCategoryName());
            item.setAssetCount(row.assetCount());
            item.setOriginalValue(ctx.sensitive() ? row.originalValue() : null);
            return item;
        }).toList();
    }

    /** 仓储按期间倒序取最近 N 期，这里反转成时间升序供趋势图使用。 */
    private List<AssetDashboardVO.PeriodAmount> toTrend(AssetContext ctx,
                                                        List<AssetDashboardStat.PeriodAmount> rows) {
        List<AssetDashboardStat.PeriodAmount> ordered = new ArrayList<>(rows);
        Collections.reverse(ordered);
        return ordered.stream().map(row -> {
            AssetDashboardVO.PeriodAmount item = new AssetDashboardVO.PeriodAmount();
            item.setPeriod(row.period());
            item.setAmount(ctx.sensitive() ? row.amount() : null);
            return item;
        }).toList();
    }

    private List<AssetDashboardVO.RepairTop> toRepairTop(AssetContext ctx,
                                                         List<AssetDashboardStat.RepairTop> rows) {
        return rows.stream().map(row -> {
            AssetDashboardVO.RepairTop item = new AssetDashboardVO.RepairTop();
            item.setAssetNo(row.assetNo());
            item.setAssetName(row.assetName());
            item.setRepairCount(row.repairCount());
            item.setDowntimeHours(row.downtimeHours());
            if (ctx.sensitive()) {
                item.setRepairCost(row.repairCost());
                item.setOriginalValue(row.originalValue());
            }
            return item;
        }).toList();
    }

    private static AssetDashboardVO.BillTodo toBillTodo(AssetDashboardStat.BillTodo row) {
        AssetDashboardVO.BillTodo item = new AssetDashboardVO.BillTodo();
        item.setBillNo(row.billNo());
        item.setBillType(row.billType());
        item.setTitle(row.title());
        item.setApplicantName(row.applicantName());
        item.setApplyTime(row.applyTime());
        item.setExpectedDate(row.expectedDate());
        item.setApproveStatus(row.approveStatus());
        return item;
    }

    private static AssetDashboardVO.SpareShortage toSpareShortage(AssetDashboardStat.SpareShortage row) {
        AssetDashboardVO.SpareShortage item = new AssetDashboardVO.SpareShortage();
        item.setPartCode(row.partCode());
        item.setPartName(row.partName());
        item.setOnHand(row.onHand());
        item.setReserved(row.reserved());
        item.setSafetyStock(row.safetyStock());
        return item;
    }

    private static AssetDashboardVO.InventoryBrief toInventory(AssetDashboardStat.InventoryBrief row) {
        AssetDashboardVO.InventoryBrief item = new AssetDashboardVO.InventoryBrief();
        item.setDoingTasks(row.doingTasks());
        item.setPendingTasks(row.pendingTasks());
        item.setDiffTotal(row.diffTotal());
        return item;
    }

    private static AssetDashboardVO.EventItem toEvent(AssetDashboardStat.EventItem row) {
        AssetDashboardVO.EventItem item = new AssetDashboardVO.EventItem();
        item.setAssetNo(row.assetNo());
        item.setEventType(row.eventType());
        item.setEventTime(row.eventTime());
        item.setOperatorName(row.operatorName());
        return item;
    }
}
