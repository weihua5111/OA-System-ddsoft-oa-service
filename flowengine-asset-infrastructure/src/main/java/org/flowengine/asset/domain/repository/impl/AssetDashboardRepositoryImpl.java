package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.repository.AssetDashboardRepository;
import org.flowengine.asset.domain.model.stat.AssetDashboardStat;
import org.flowengine.asset.domain.service.BillPolicy;
import org.flowengine.infrastructure.asset.mapper.AssetBillMapper;
import org.flowengine.infrastructure.asset.mapper.AssetDashboardMapper;
import org.flowengine.infrastructure.asset.mapper.AssetEventMapper;
import org.flowengine.infrastructure.asset.mapper.AssetInfoMapper;
import org.flowengine.infrastructure.asset.mapper.AssetSparePartMapper;
import org.flowengine.infrastructure.asset.persistence.AssetBillPO;
import org.flowengine.infrastructure.asset.persistence.AssetDashboardPO;
import org.flowengine.infrastructure.asset.persistence.AssetEventPO;
import org.flowengine.infrastructure.asset.persistence.AssetInfoPO;
import org.flowengine.infrastructure.asset.persistence.AssetSparePartPO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * 工作台聚合仓储。20261220-chenweihua：列表型指标只取用得到的列（规范 §3.1 禁 SELECT *），
 * 金额聚合走 AssetDashboardMapper 的一次往返，不逐行回表。
 */
@Repository
@RequiredArgsConstructor
public class AssetDashboardRepositoryImpl implements AssetDashboardRepository {

    private final AssetDashboardMapper dashboardMapper;
    private final AssetInfoMapper infoMapper;
    private final AssetBillMapper billMapper;
    private final AssetSparePartMapper sparePartMapper;
    private final AssetEventMapper eventMapper;

    @Override
    public AssetDashboardStat.Kpi kpi(String tenantId) {
        AssetDashboardPO.Kpi po = dashboardMapper.kpi(tenantId);
        return new AssetDashboardStat.Kpi(
                longOf(po.getAssetTotal()), longOf(po.getFixedCnt()), longOf(po.getFinalCnt()),
                longOf(po.getActiveCnt()), longOf(po.getIdleCnt()), longOf(po.getLongIdleCnt()),
                decimalOf(po.getOriginalValue()), decimalOf(po.getNetValue()),
                decimalOf(po.getAccumulatedDepreciation()),
                decimalOf(po.getActiveOriginalValue()), decimalOf(po.getIdleOriginalValue()));
    }

    @Override
    public List<AssetDashboardStat.StatusCount> statusCounts(String tenantId) {
        return dashboardMapper.statusCounts(tenantId).stream()
                .map(po -> new AssetDashboardStat.StatusCount(po.getStatus(), longOf(po.getCnt())))
                .toList();
    }

    @Override
    public List<AssetDashboardStat.CategoryValue> categoryValues(String tenantId, int limit) {
        return dashboardMapper.categoryValues(tenantId, limit).stream()
                .map(po -> new AssetDashboardStat.CategoryValue(po.getCategoryId(), longOf(po.getAssetCount()),
                        decimalOf(po.getOriginalValue())))
                .toList();
    }

    @Override
    public List<AssetDashboardStat.PeriodAmount> depreciationByPeriod(String tenantId, int limit) {
        return dashboardMapper.depreciationByPeriod(tenantId, limit).stream()
                .map(po -> new AssetDashboardStat.PeriodAmount(po.getPeriod(), decimalOf(po.getAmount())))
                .toList();
    }

    @Override
    public List<AssetDashboardStat.RepairTop> repairTop(String tenantId, int limit) {
        List<AssetInfoPO> rows = infoMapper.selectList(new LambdaQueryWrapper<AssetInfoPO>()
                .select(AssetInfoPO::getAssetNo, AssetInfoPO::getAssetName,
                        AssetInfoPO::getRepairCost, AssetInfoPO::getRepairCount,
                        AssetInfoPO::getDowntimeHours, AssetInfoPO::getOriginalValue)
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0")
                .gt(AssetInfoPO::getRepairCost, BigDecimal.ZERO)
                .orderByDesc(AssetInfoPO::getRepairCost)
                .last("LIMIT " + limit));
        return rows.stream()
                .map(po -> new AssetDashboardStat.RepairTop(po.getAssetNo(), po.getAssetName(),
                        decimalOf(po.getRepairCost()), po.getRepairCount() == null ? 0 : po.getRepairCount(),
                        decimalOf(po.getDowntimeHours()), decimalOf(po.getOriginalValue())))
                .toList();
    }

    @Override
    public long inflightBillCount(String tenantId) {
        return billMapper.selectCount(inflightBillWhere(tenantId));
    }

    @Override
    public List<AssetDashboardStat.BillTodo> inflightBills(String tenantId, int limit) {
        List<AssetBillPO> rows = billMapper.selectList(inflightBillWhere(tenantId)
                .select(AssetBillPO::getBillNo, AssetBillPO::getBillType, AssetBillPO::getTitle,
                        AssetBillPO::getApplicantName, AssetBillPO::getApplyTime, AssetBillPO::getExpectedDate,
                        AssetBillPO::getApproveStatus)
                .orderByAsc(AssetBillPO::getApplyTime)
                .last("LIMIT " + limit));
        return rows.stream()
                .map(po -> new AssetDashboardStat.BillTodo(po.getBillNo(), po.getBillType(),
                        po.getTitle(), po.getApplicantName(), po.getApplyTime(), po.getExpectedDate(),
                        po.getApproveStatus()))
                .toList();
    }

    @Override
    public long spareShortageCount(String tenantId) {
        return sparePartMapper.selectCount(spareShortageWhere(tenantId));
    }

    @Override
    public List<AssetDashboardStat.SpareShortage> spareShortages(String tenantId, int limit) {
        List<AssetSparePartPO> rows = sparePartMapper.selectList(spareShortageWhere(tenantId)
                .select(AssetSparePartPO::getPartCode, AssetSparePartPO::getPartName,
                        AssetSparePartPO::getOnHand, AssetSparePartPO::getReserved, AssetSparePartPO::getSafetyStock)
                .last("LIMIT " + limit));
        return rows.stream()
                .map(po -> new AssetDashboardStat.SpareShortage(po.getPartCode(), po.getPartName(),
                        intOf(po.getOnHand()), intOf(po.getReserved()), intOf(po.getSafetyStock())))
                .toList();
    }

    @Override
    public AssetDashboardStat.InventoryBrief inventoryBrief(String tenantId) {
        AssetDashboardPO.InventoryBrief po = dashboardMapper.inventoryBrief(tenantId);
        return new AssetDashboardStat.InventoryBrief(longOf(po.getDoingTasks()), longOf(po.getPendingTasks()),
                longOf(po.getDiffTotal()));
    }

    @Override
    public List<AssetDashboardStat.EventItem> recentEvents(String tenantId, int limit) {
        List<AssetEventPO> rows = eventMapper.selectList(new LambdaQueryWrapper<AssetEventPO>()
                .select(AssetEventPO::getAssetNo, AssetEventPO::getEventType,
                        AssetEventPO::getEventTime, AssetEventPO::getOperatorName)
                .eq(AssetEventPO::getTenantId, tenantId)
                .eq(AssetEventPO::getDelFlag, "0")
                .orderByDesc(AssetEventPO::getEventTime)
                .last("LIMIT " + limit));
        return rows.stream()
                .map(po -> new AssetDashboardStat.EventItem(po.getAssetNo(), po.getEventType(),
                        po.getEventTime(), po.getOperatorName()))
                .toList();
    }

    /** 在途 = 02 册 R-BL-010：审批中/已通过且未生效；后端 effect_status 只有 NONE / EFFECTED 两值。 */
    private LambdaQueryWrapper<AssetBillPO> inflightBillWhere(String tenantId) {
        return new LambdaQueryWrapper<AssetBillPO>()
                .eq(AssetBillPO::getTenantId, tenantId)
                .eq(AssetBillPO::getDelFlag, "0")
                .in(AssetBillPO::getApproveStatus, List.of(BillPolicy.APPROVING, BillPolicy.APPROVED))
                .eq(AssetBillPO::getEffectStatus, BillPolicy.NONE);
    }

    /** 可用库存低于安全库存；列间比较只能走 apply，条件是常量表达式、不含用户输入。 */
    private LambdaQueryWrapper<AssetSparePartPO> spareShortageWhere(String tenantId) {
        return new LambdaQueryWrapper<AssetSparePartPO>()
                .eq(AssetSparePartPO::getTenantId, tenantId)
                .eq(AssetSparePartPO::getDelFlag, "0")
                .apply("COALESCE(safety_stock, 0) > (COALESCE(on_hand, 0) - COALESCE(reserved, 0))");
    }

    private long longOf(Long value) {
        return value == null ? 0L : value;
    }

    private int intOf(Integer value) {
        return value == null ? 0 : value;
    }

    private BigDecimal decimalOf(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
