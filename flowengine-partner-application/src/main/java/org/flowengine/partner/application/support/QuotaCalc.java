package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerQuota;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 提货配额 X2 口径引擎（契约 04 卷 §4.6.2/§4.6.8，逐行复刻 demo quota.ts）。
 * 20261116-chenweihua：占用率 / 异常结论 / 预警线统一在此，页面只读结论不自算。
 *
 * <p>占用率 = usedAmount / limitAmount；limitAmount <= 0 时有占用按 1（超限）、无占用按 0。
 * 预警线 QUOTA_WARN_RATIO = 0.8。异常结论：active 超额 / 接近上限（else-if 互斥）+ 零配额并列；
 * frozen/expired/closed 各自一条。</p>
 */
public final class QuotaCalc {

    /** 预警线：占用率 ≥ 0.8 判「接近上限」 */
    public static final BigDecimal WARN_RATIO = new BigDecimal("0.8");

    private QuotaCalc() {
    }

    /** 占用率（原始比值，不做展示舍入；比较与徽标计数用） */
    public static BigDecimal usedRatioOf(FePartnerQuota q) {
        BigDecimal limit = nz(q.getLimitAmount());
        BigDecimal used = nz(q.getUsedAmount());
        if (limit.signum() <= 0) {
            return used.signum() > 0 ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        return used.divide(limit, 12, RoundingMode.HALF_UP);
    }

    /** 配额异常结论（与前端 quotaIssuesOf 逐条一致） */
    public static List<String> issuesOf(FePartnerQuota q) {
        List<String> issues = new ArrayList<>();
        BigDecimal ratio = usedRatioOf(q);
        String status = q.getStatus();
        if ("active".equals(status)) {
            if (ratio.compareTo(BigDecimal.ONE) > 0) {
                issues.add("已超额 " + roundPct(ratio.subtract(BigDecimal.ONE)) + "%");
            } else if (ratio.compareTo(WARN_RATIO) >= 0) {
                issues.add("占用率已达 " + roundPct(ratio) + "%，接近上限");
            }
            if (nz(q.getLimitAmount()).signum() <= 0) {
                issues.add("零配额，不可提货");
            }
        }
        if ("frozen".equals(status)) {
            issues.add("配额已冻结");
        }
        if ("expired".equals(status)) {
            issues.add("期间已过期");
        }
        if ("closed".equals(status)) {
            issues.add("期间已结束");
        }
        return issues;
    }

    /** Math.round(ratio*100) 口径（百分比整数） */
    public static long roundPct(BigDecimal ratio) {
        return nz(ratio).multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /** toFixed(1) 展示口径（占用/释放拦截文案与 KPI 合计用） */
    public static String fmt1(BigDecimal value) {
        return nz(value).setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    /** JS 原始 number 展示口径（去尾零） */
    public static String plain(BigDecimal value) {
        BigDecimal v = nz(value);
        return v.signum() == 0 ? "0" : v.stripTrailingZeros().toPlainString();
    }

    /** 金额回写口径：保留 2 位小数（占用/释放副作用） */
    public static BigDecimal scale2(BigDecimal value) {
        return nz(value).setScale(2, RoundingMode.HALF_UP);
    }

    /** KPI 合计口径：保留 1 位小数 */
    public static BigDecimal scale1(BigDecimal value) {
        return nz(value).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}