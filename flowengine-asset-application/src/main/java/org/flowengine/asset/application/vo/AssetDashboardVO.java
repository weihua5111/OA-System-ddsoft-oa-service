package org.flowengine.asset.application.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 资产工作台聚合视图。20261220-chenweihua：金额字段在无敏感权限时为 null，
 * 前端按「—」展示，不做假脱敏。
 */
@Data
public class AssetDashboardVO {

    /** 数据截至时间，R-KPI-002 要求页面标注。 */
    private LocalDateTime asOf;
    private Kpi kpi;
    private List<StatusCount> statusDistribution;
    private List<CategoryValue> categoryValues;
    private List<PeriodAmount> depreciationTrend;
    private List<RepairTop> repairTop;
    private long billInflightCount;
    private List<BillTodo> billTodos;
    private long spareShortageCount;
    private List<SpareShortage> spareShortages;
    private InventoryBrief inventory;
    private List<EventItem> recentEvents;

    @Data
    public static class Kpi {
        private long assetTotal;
        private long fixedAssetCount;
        private long finalCount;
        private long activeCount;
        private long idleCount;
        private long longIdleCount;
        private BigDecimal originalValue;
        private BigDecimal netValue;
        private BigDecimal accumulatedDepreciation;
        private BigDecimal netValueRate;
        private BigDecimal idleRate;
        private BigDecimal idleValueRate;
    }

    @Data
    public static class StatusCount {
        private String status;
        private long count;
    }

    @Data
    public static class CategoryValue {
        /** 雪花 ID 以字符串出参，避免前端 JSON 解析丢精度。 */
        private String categoryId;
        private String categoryName;
        private long assetCount;
        private BigDecimal originalValue;
    }

    @Data
    public static class PeriodAmount {
        private String period;
        private BigDecimal amount;
    }

    @Data
    public static class RepairTop {
        private String assetNo;
        private String assetName;
        private BigDecimal repairCost;
        private int repairCount;
        private BigDecimal downtimeHours;
        private BigDecimal originalValue;
    }

    @Data
    public static class BillTodo {
        private String billNo;
        private String billType;
        private String title;
        private String applicantName;
        private LocalDateTime applyTime;
        private LocalDate expectedDate;
        private String approveStatus;
    }

    @Data
    public static class SpareShortage {
        private String partCode;
        private String partName;
        private int onHand;
        private int reserved;
        private int safetyStock;
    }

    @Data
    public static class InventoryBrief {
        private long doingTasks;
        private long pendingTasks;
        private long diffTotal;
    }

    @Data
    public static class EventItem {
        private String assetNo;
        private String eventType;
        private LocalDateTime eventTime;
        private String operatorName;
    }
}
