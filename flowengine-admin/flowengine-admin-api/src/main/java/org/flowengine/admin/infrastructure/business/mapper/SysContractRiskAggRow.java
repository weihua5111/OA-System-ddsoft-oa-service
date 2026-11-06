package org.flowengine.admin.infrastructure.business.mapper;

import lombok.Data;

import java.util.List;

/**
 * 合同风险统计聚合行
 *
 * 20261106-chenweihua 与 {@link SysContractAggRow} 同理：MyBatis 无法把结果集映射进 record（无 setter），
 * 聚合 SQL 的返回类型统一为可变 bean，由仓储适配器转成对外 record。
 */
public final class SysContractRiskAggRow {

    private SysContractRiskAggRow() {
    }

    /** stats 七数：一条 FILTER 扫描出全部风险口径 */
    @Data
    public static class Stats {
        private long totalRisks;
        private long extremeRisks;
        private long highRisks;
        private long mediumRisks;
        private long lowRisks;
        private long resolvedRisks;
        private long handlingRisks;
    }

    /** 按类别分组的风险数（percentage 由调用方按总数补齐） */
    @Data
    public static class Distribution {
        private String category;
        private long count;
    }

    /** 单月新增/解决数（total 由调用方按月份累加） */
    @Data
    public static class Trend {
        private String month;
        private long newCount;
        private long resolvedCount;
    }

    /** scan 命中行：规则ID与命中次数（用于去重展示） */
    @Data
    public static class ScanHit {
        private Long ruleId;
        private String ruleName;
        private String conditionType;
        private String category;
        private String level;
        private String description;
        private String reason;
    }

    /** 供前端展示的候选风险（scan 不落库） */
    @Data
    public static class ScanCandidate {
        private String title;
        private String category;
        private String categoryName;
        private String level;
        private String levelName;
        private String conditionType;
        private String description;
        private String reason;
    }

    /** 风险规则（scan 数据源） */
    @Data
    public static class RuleRow {
        private Long id;
        private String ruleName;
        private String category;
        private String conditionType;
        private Integer thresholdDays;
        private java.math.BigDecimal thresholdAmount;
        private String level;
        private String description;
    }

    /** 规则列表 */
    @Data
    public static class RuleList {
        private List<RuleRow> rules;
    }
}