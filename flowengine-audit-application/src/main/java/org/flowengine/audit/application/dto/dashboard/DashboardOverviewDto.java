package org.flowengine.audit.application.dto.dashboard;

import lombok.Data;

/**
 * 内控看板总览卡片数据（供 FE-W01-10 首屏 9 个卡片使用）。
 * 每个数值字段均有明确命名；无数据时对应分组内数值为 0、比率为 0.0，不为 null、不抛错。
 */
@Data
public class DashboardOverviewDto {

    private Risk risk;

    private Control control;

    private Rcm rcm;

    private Deficiency deficiency;

    private Csa csa;

    private Sod sod;

    private Cert cert;

    private External external;

    /** 风险分组卡片 */
    @Data
    public static class Risk {
        /** 有效风险总数（排除 CANCELLED） */
        private long totalRisks;
        /** 已评估风险数（ASSESSED/ACTIVE/CLOSED） */
        private long assessedRisks;
        /** 重大风险数（CRITICAL） */
        private long criticalRisks;
        /** 较大风险数（HIGH） */
        private long highRisks;
        /** 风险评估记录次数（audit_risk_assess） */
        private long assessRecords;
    }

    /** 控制分组卡片 */
    @Data
    public static class Control {
        /** 有效控制总数（排除 INVALID） */
        private long totalControls;
        /** 关键控制数 */
        private long keyControls;
        /** 已测试控制数（运行有效性结论 <> NONE） */
        private long testedControls;
        /** 运行有效控制数（EFFECTIVE） */
        private long effectiveControls;
        /** 测试覆盖率 = 已测试 / 有效控制总数（%） */
        private double testCoverageRate;
        /** 测试通过率 = 运行有效 / 已测试（%） */
        private double testPassRate;
    }

    /** RCM 分组卡片 */
    @Data
    public static class Rcm {
        /** RCM 总数 */
        private long totalRcm;
        /** 已发布 RCM 数（PUBLISHED） */
        private long publishedRcm;
        /** 最新已发布 RCM 版本号；无已发布时为 null */
        private Integer latestVersion;
    }

    /** 缺陷分组卡片 */
    @Data
    public static class Deficiency {
        /** 缺陷总数 */
        private long totalDeficiencies;
        /** 重大缺陷（MAJOR） */
        private long majorDeficiencies;
        /** 重要缺陷（IMPORTANT） */
        private long importantDeficiencies;
        /** 一般缺陷（GENERAL） */
        private long generalDeficiencies;
        /** 整改中（RECTIFYING） */
        private long rectifyingDeficiencies;
        /** 已关闭（CLOSED） */
        private long closedDeficiencies;
        /** 整改率 = 已关闭 / 总数（%） */
        private double rectifyRate;
        /** 超期缺陷数（is_overdue=1） */
        private long overdueDeficiencies;
    }

    /** CSA 分组卡片 */
    @Data
    public static class Csa {
        /** CSA 方案数 */
        private long schemeCount;
        /** 任务总数 */
        private long taskTotal;
        /** 已完成任务数（已提交及以上） */
        private long taskDone;
        /** 完成率 = 已完成 / 任务总数（%） */
        private double doneRate;
    }

    /** SoD 分组卡片 */
    @Data
    public static class Sod {
        /** 冲突总数 */
        private long totalConflicts;
        /** 待处理（OPEN） */
        private long openConflicts;
        /** 已豁免（WAIVED） */
        private long waivedConflicts;
        /** 已整改（RESOLVED） */
        private long resolvedConflicts;
    }

    /** 认证分组卡片 */
    @Data
    public static class Cert {
        /** 符合性为符合（COMPLIANT）的去重控制数（分子） */
        private long compliantControls;
        /** 认证-控制映射记录总数（参考） */
        private long certEntries;
        /** 认证率 = 符合控制数 / 关键控制数（%）；无关键控制时为 0.0 */
        private double certRate;
        /** 认证率分母：关键控制数 */
        private long certBaseControls;
    }

    /** 外审发现分组卡片 */
    @Data
    public static class External {
        /** 外审发现总数 */
        private long totalFindings;
        /** 未整改发现数（OPEN / RECTIFYING） */
        private long openFindings;
    }
}
