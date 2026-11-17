package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerFinance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 伙伴财务健康度纯计算（契约 05 卷 §5.10 finance，真源 demo/finance.ts financeHealthOf 逐字复刻）。
 * 20261116-chenweihua：纯函数、无状态、不依赖 Spring；阈值口径单一来源，页面只读结论不改判定。
 *
 * <p>公式真源（demo 逐字）：
 * debtRatio = 总负债/总资产（总资产 0 → 1）；profitMargin = 净利润/营收（营收 0 → 0）；
 * debtScore &gt;0.85→35 / &gt;0.7→60 / &gt;0.5→85 / else 100；cashScore &lt;0→30 / ==0→60 / else 100；
 * auditScore 否定→20 / 无法表示→30 / 保留→60 / 带强调→85 / else 100；
 * score = round(debt×0.45 + cash×0.35 + audit×0.2)；
 * isHighRisk = 负债率&gt;0.85 || 现金流&lt;0 || 审计意见∈{否定,无法表示}；
 * level = risk(高风险) / warn(有 issues) / healthy；list 排序 levelWeight(risk0/warn1/healthy2) asc、同级负债率 desc。
 *
 * <p>比率输出 BigDecimal（0–1，scale 6）；边界 0.70/0.85 用严格大于（compareTo&gt;0），等于阈值不进高档。
 */
public final class PartnerFinanceCalc {

    /** 资产负债率关注线（demo FINANCE_DEBT_RATIO_WARN） */
    public static final BigDecimal DEBT_RATIO_WARN = new BigDecimal("0.7");
    /** 资产负债率高风险线（demo FINANCE_DEBT_RATIO_RISK） */
    public static final BigDecimal DEBT_RATIO_RISK = new BigDecimal("0.85");
    /** 负债档位中段线（demo debtScoreOf 0.5） */
    public static final BigDecimal DEBT_RATIO_MID = new BigDecimal("0.5");
    /** 无保留意见（唯一不产生审计 issue 的意见） */
    public static final String OPINION_UNQUALIFIED = "无保留意见";

    private static final int RATIO_SCALE = 6;

    private PartnerFinanceCalc() {
    }

    /** 资产负债率 0–1：总负债/总资产；总资产 0/null → 1（demo debtRatioOf 逐字） */
    public static BigDecimal debtRatioOf(FePartnerFinance f) {
        BigDecimal assets = zeroIfNull(f.getTotalAssets());
        if (assets.signum() == 0) {
            return BigDecimal.ONE;
        }
        return zeroIfNull(f.getTotalLiabilities()).divide(assets, RATIO_SCALE, RoundingMode.HALF_UP);
    }

    /** 净利率 0–1：净利润/营收；营收 0/null → 0（demo financeHealthOf profitMargin 逐字） */
    public static BigDecimal profitMarginOf(FePartnerFinance f) {
        BigDecimal revenue = zeroIfNull(f.getRevenue());
        if (revenue.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return zeroIfNull(f.getNetProfit()).divide(revenue, RATIO_SCALE, RoundingMode.HALF_UP);
    }

    /** 负债档位分（demo debtScoreOf 逐字） */
    public static int debtScoreOf(BigDecimal debtRatio) {
        if (debtRatio.compareTo(DEBT_RATIO_RISK) > 0) {
            return 35;
        }
        if (debtRatio.compareTo(DEBT_RATIO_WARN) > 0) {
            return 60;
        }
        if (debtRatio.compareTo(DEBT_RATIO_MID) > 0) {
            return 85;
        }
        return 100;
    }

    /** 现金流档位分（demo cashScoreOf 逐字） */
    public static int cashScoreOf(BigDecimal operatingCashFlow) {
        int sign = zeroIfNull(operatingCashFlow).signum();
        if (sign < 0) {
            return 30;
        }
        if (sign == 0) {
            return 60;
        }
        return 100;
    }

    /** 审计意见档位分（demo auditScoreOf 逐字） */
    public static int auditScoreOf(String opinion) {
        if ("否定意见".equals(opinion)) {
            return 20;
        }
        if ("无法表示意见".equals(opinion)) {
            return 30;
        }
        if ("保留意见".equals(opinion)) {
            return 60;
        }
        if ("带强调事项段".equals(opinion)) {
            return 85;
        }
        return 100;
    }

    /** 财务维度自评分 0–100（demo score 逐字：round(debt×0.45 + cash×0.35 + audit×0.2)） */
    public static int scoreOf(FePartnerFinance f, BigDecimal debtRatio) {
        double score = debtScoreOf(debtRatio) * 0.45
                + cashScoreOf(f.getOperatingCashFlow()) * 0.35
                + auditScoreOf(f.getAuditOpinion()) * 0.2;
        return (int) Math.round(score);
    }

    /** 收集财务异常项（demo collectIssues 逐字，每条可读结论） */
    public static List<String> collectIssues(FePartnerFinance f, BigDecimal debtRatio) {
        List<String> issues = new ArrayList<>();
        if (debtRatio.compareTo(DEBT_RATIO_RISK) > 0) {
            issues.add("资产负债率 " + pct1(debtRatio) + "%，已超 85% 高风险线");
        } else if (debtRatio.compareTo(DEBT_RATIO_WARN) > 0) {
            issues.add("资产负债率 " + pct1(debtRatio) + "%，高于 70% 关注线");
        }
        BigDecimal cash = zeroIfNull(f.getOperatingCashFlow());
        if (cash.signum() < 0) {
            issues.add("经营现金流为负（" + plain(cash) + " 万元），存在履约资金链风险");
        } else if (cash.signum() == 0) {
            issues.add("经营现金流为零，利润未转化为现金");
        }
        String opinion = f.getAuditOpinion();
        if (opinion != null && !OPINION_UNQUALIFIED.equals(opinion)) {
            issues.add("审计意见为「" + opinion + "」");
        }
        BigDecimal netProfit = zeroIfNull(f.getNetProfit());
        if (netProfit.signum() < 0) {
            issues.add("净利润为负（" + plain(netProfit) + " 万元）");
        }
        return issues;
    }

    /** 高风险判定（demo isHighRisk 逐字）：负债率超线 || 现金流为负 || 审计意见否定/无法表示 */
    public static boolean isHighRisk(FePartnerFinance f, BigDecimal debtRatio) {
        if (debtRatio.compareTo(DEBT_RATIO_RISK) > 0) {
            return true;
        }
        if (zeroIfNull(f.getOperatingCashFlow()).signum() < 0) {
            return true;
        }
        String opinion = f.getAuditOpinion();
        return "否定意见".equals(opinion) || "无法表示意见".equals(opinion);
    }

    /** 健康等级（demo financeHealthOf level 逐字）：risk / warn / healthy */
    public static String levelOf(FePartnerFinance f, BigDecimal debtRatio, List<String> issues) {
        if (isHighRisk(f, debtRatio)) {
            return "risk";
        }
        return issues != null && !issues.isEmpty() ? "warn" : "healthy";
    }

    /** 建议动作（demo advice 逐字） */
    public static String adviceOf(String level) {
        if ("risk".equals(level)) {
            return "建议暂停常规授信，改用预付/现款结算或要求提供履约保函";
        }
        if ("warn".equals(level)) {
            return "建议缩短付款账期并按月跟踪现金流与负债率变化";
        }
        return "财务状况健康，按常规付款条件执行";
    }

    /** 风险等级排序权重（demo levelWeight 逐字）：risk 0 / warn 1 / healthy 2 */
    public static int levelWeight(String level) {
        if ("risk".equals(level)) {
            return 0;
        }
        if ("warn".equals(level)) {
            return 1;
        }
        return 2;
    }

    /** 填充派生健康度字段（服务层逐行调用；不落库） */
    public static void fillHealth(FePartnerFinance f) {
        if (f == null) {
            return;
        }
        BigDecimal debtRatio = debtRatioOf(f);
        List<String> issues = collectIssues(f, debtRatio);
        String level = levelOf(f, debtRatio, issues);
        f.setDebtRatio(debtRatio);
        f.setProfitMargin(profitMarginOf(f));
        f.setIssues(issues);
        f.setLevel(level);
        f.setScore(scoreOf(f, debtRatio));
        f.setAdvice(adviceOf(level));
    }

    // ==================== 内部工具 ====================

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 比率×100 保留 1 位小数（demo (debtRatio*100).toFixed(1)） */
    private static String pct1(BigDecimal ratio) {
        return String.format("%.1f", ratio.doubleValue() * 100);
    }

    /** 金额去尾零_plain（demo 模板字符串 number 直出，如 -620 而非 -620.00） */
    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}