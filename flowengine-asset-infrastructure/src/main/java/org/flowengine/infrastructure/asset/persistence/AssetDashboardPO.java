package org.flowengine.infrastructure.asset.persistence;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 工作台聚合承接 PO。20261220-chenweihua：列别名一律小写下划线，
 * PG 把未加引号别名折叠成小写，靠全局 mapUnderscoreToCamelCase 落到驼峰字段。
 */
@Data
public class AssetDashboardPO {

    @Data
    public static class Kpi {
        private Long assetTotal;
        private Long fixedCnt;
        private Long finalCnt;
        private Long activeCnt;
        private Long idleCnt;
        private Long longIdleCnt;
        private BigDecimal originalValue;
        private BigDecimal netValue;
        private BigDecimal accumulatedDepreciation;
        private BigDecimal activeOriginalValue;
        private BigDecimal idleOriginalValue;
    }

    @Data
    public static class StatusCount {
        private String status;
        private Long cnt;
    }

    @Data
    public static class CategoryValue {
        private Long categoryId;
        private Long assetCount;
        private BigDecimal originalValue;
    }

    @Data
    public static class PeriodAmount {
        private String period;
        private BigDecimal amount;
    }

    @Data
    public static class InventoryBrief {
        private Long doingTasks;
        private Long pendingTasks;
        private Long diffTotal;
    }
}
