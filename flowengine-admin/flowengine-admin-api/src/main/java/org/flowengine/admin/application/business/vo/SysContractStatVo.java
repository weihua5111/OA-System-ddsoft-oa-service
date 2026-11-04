package org.flowengine.admin.application.business.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 合同统计出参集合
 *
 * <p>20261104-chenweihua 说明：合同首页/列表页的 5 个统计口径字段都很少，
 * 集中成内部类放在同一个文件里，避免为一个 DTO 建 5 个空壳类；
 * 字段名严格对齐前端 types.ts 的 ContractDashboardStatistics、ContractStatistics、
 * ContractStatusItem、HealthIndicator、YearContractData。</p>
 *
 * <p>注意：本项目全局 Jackson 配置把所有 Number 序列化成 String（防前端 JS 精度丢失），
 * 因此以下所有计数/金额在 JSON 里都是字符串，前端消费处需 Number() 转换。</p>
 */
public final class SysContractStatVo {

    private SysContractStatVo() {
    }

    /** 合同首页六张卡片 */
    @Data
    public static class DashboardVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** 我新建的合同 */
        private long myCreate;
        /** 抄送我的 */
        private long caosong;
        /** 我参与的 */
        private long canyu;
        /** 即将到期 */
        private long expiringSoon;
        /** 风险合同（已违约） */
        private long atRisk;
        /** 已归档 */
        private long archived;
    }

    /** 合同总量与收付金额 */
    @Data
    public static class SummaryVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private long total;
        /** 履行中 */
        private long inProgress;
        /** 已违约 */
        private long breached;
        /** 即将到期 */
        private long expiringSoon;
        /** 已到期 */
        private long expired;
        /** 有风险（口径与首页卡片一致） */
        private long atRisk;
        /** 待收款 = 收款合同金额合计 - 已收款合计 */
        private BigDecimal daishou;
        /** 已收款 */
        private BigDecimal yishou;
        /** 应付 */
        private BigDecimal yingfu;
        /** 已付 */
        private BigDecimal yifu;
    }

    /** 列表页状态卡片：一个状态一档 */
    @Data
    public static class StatusItemVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** 状态值（0草稿 1履行中 2已违约 3已到期 4已完成 5已归档） */
        private long id;
        private String name;
        /** 该状态合同数 */
        private long count;
        /** 该状态合同金额合计 */
        private BigDecimal num;
        /** 金额占比百分数 */
        private BigDecimal percent;
    }

    /** 健康度指标 */
    @Data
    public static class HealthItemVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String name;
        /** 百分数 */
        private BigDecimal num;
    }

    /** 年度合同量柱状图 */
    @Data
    public static class YearCountVo implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String year;
        /** 1~12 月合同数，缺失月补 0 */
        private List<Long> month;
    }
}
