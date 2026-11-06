package org.flowengine.admin.infrastructure.business.mapper;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 合同纠纷统计聚合行
 *
 * 20261106-chenweihua 与 {@link SysContractRiskAggRow} 同理：MyBatis 无法把结果集映射进 record（无 setter），
 * 聚合 SQL 的返回类型统一为可变 bean，由仓储适配器转成对外 record。
 */
public final class SysContractDisputeAggRow {

    private SysContractDisputeAggRow() {
    }

    /** stats：一段 FILTER 扫描出案件全口径 + 争议金额合计 */
    @Data
    public static class Stats {
        private long totalCases;
        private long negotiatingCount;
        private long litigatingCount;
        private long arbitratingCount;
        private long closedCount;
        private BigDecimal totalDisputeAmount;
    }
}