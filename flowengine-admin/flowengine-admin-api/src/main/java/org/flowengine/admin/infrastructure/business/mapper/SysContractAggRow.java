package org.flowengine.admin.infrastructure.business.mapper;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 合同统计聚合行
 *
 * 20261104-chenweihua MyBatis 无法把结果集映射进 record（无 setter），故聚合 SQL 的返回类型
 * 统一为可变 bean，由仓储适配器转成 SysContractRepository 里对外的 record。
 * 集中在一个文件里用内部类承载，避免为 6 个只在仓储内部出现的行对象铺 6 个文件。
 */
public final class SysContractAggRow {

    private SysContractAggRow() {
    }

    @Data
    public static class Dashboard {
        private long myCreate;
        private long caosong;
        private long canyu;
        private long expiringSoon;
        private long atRisk;
        private long archived;
    }

    @Data
    public static class StatusAmount {
        private String status;
        private long contractCount;
        private BigDecimal amount;
    }

    @Data
    public static class PriceAmount {
        private BigDecimal daishou;
        private BigDecimal yishou;
        private BigDecimal yingfu;
        private BigDecimal yifu;
    }

    @Data
    public static class MonthCount {
        private int month;
        private long contractCount;
    }

    @Data
    public static class PlanStat {
        private String paymentType;
        private long total;
        private long paid;
        private long overdue;
        private BigDecimal amount;
        private BigDecimal paidAmount;
    }

    @Data
    public static class ContractStat {
        private long total;
        private long normal;
    }
}
