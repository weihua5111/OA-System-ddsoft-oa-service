package org.flowengine.asset.domain.model.stat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工作台聚合结果。20261220-chenweihua：口径一律按需求规格书 07 册 §7.1，
 * 聚合在仓储一次算完，领域层不再回表扫明细。
 * 只带业务编码不带雪花 ID：下钻用 assetNo / billNo / partCode，ID 在 JSON 里可能丢精度。
 */
public interface AssetDashboardStat {

    /**
     * 资产规模与闲置口径。
     *
     * @param activeCount            非终态资产数（闲置率分母，07 册 §7.1.2）
     * @param activeOriginalValue    非终态资产原值合计（闲置率价值口径分母）
     * @param idleOriginalValue      非终态且闲置的资产原值合计
     */
    record Kpi(long assetTotal, long fixedAssetCount, long finalCount, long activeCount,
               long idleCount, long longIdleCount,
               BigDecimal originalValue, BigDecimal netValue, BigDecimal accumulatedDepreciation,
               BigDecimal activeOriginalValue, BigDecimal idleOriginalValue) {
    }

    record StatusCount(String status, long count) {
    }

    record CategoryValue(Long categoryId, long assetCount, BigDecimal originalValue) {
    }

    record PeriodAmount(String period, BigDecimal amount) {
    }

    record RepairTop(String assetNo, String assetName, BigDecimal repairCost,
                     int repairCount, BigDecimal downtimeHours, BigDecimal originalValue) {
    }

    record BillTodo(String billNo, String billType, String title, String applicantName,
                    LocalDateTime applyTime, LocalDate expectedDate, String approveStatus) {
    }

    record SpareShortage(String partCode, String partName, int onHand, int reserved, int safetyStock) {
    }

    record InventoryBrief(long doingTasks, long pendingTasks, long diffTotal) {
    }

    record EventItem(String assetNo, String eventType, LocalDateTime eventTime, String operatorName) {
    }
}
