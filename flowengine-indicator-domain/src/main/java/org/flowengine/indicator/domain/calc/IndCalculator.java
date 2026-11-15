package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndDerive;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndMonthSeries;
import org.flowengine.indicator.domain.model.IndTrendSeries;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261115-chenweihua
 * 派生值与趋势序列计算（逐行移植前端 data/derive.ts + demo.ts 的 derive/yoyOf/devToLevel）。
 * 数值一律 double + Math.round：与 JS IEEE754 逐位一致，任务书 §9.2 对拍的前提。
 * BigDecimal 只用于 DB 存储，进算法前转 double。
 *
 * 与演示态的唯一差异：演示态硬编码「本年 1~10 月有数」（thisYear[9]、循环 i<10、cumLY/10），
 * 后端泛化为「最后一个有数月」窗口——种子数据 10 个月时两者结果完全一致，
 * 后续月份出数后后端自动跟随，不需要改代码。
 */
public final class IndCalculator {

    private IndCalculator() {
    }

    /** JS round(v, d)：Math.round(v * 10^d) / 10^d */
    public static double round(double v, int d) {
        double p = Math.pow(10, d);
        return Math.round(v * p) / p;
    }

    /** 率指标同比取百分点差，量指标取百分比；去年同期为 0 时不做除法 */
    public static double yoyOf(double cum, double cumLast, String kind) {
        if ("rate".equals(kind)) {
            return round(cum - cumLast, 2);
        }
        if (cumLast == 0) {
            return 0;
        }
        return round((cum - cumLast) / cumLast * 100, 2);
    }

    /** 安全除法：分母为 0 / 非法时返回兜底值，杜绝 Infinity 流入界面 */
    public static double safeDiv(double numerator, double denominator, double fallback) {
        if (!Double.isFinite(numerator) || !Double.isFinite(denominator) || denominator == 0) {
            return fallback;
        }
        return numerator / denominator;
    }

    /** 偏差 → 灯色：正向指标偏差越大越好，负向反之 */
    public static String devToLevel(double dev, int dir) {
        double d = dev * (dir > 0 ? 1 : -1);
        if (d >= 1.5) {
            return "good";
        }
        if (d >= -0.5) {
            return "normal";
        }
        if (d >= -1.5) {
            return "watch";
        }
        return "warn";
    }

    /**
     * 派生值（移植 demo.ts derive）。窗口 = 最后一个有数月 + 1；
     * 率指标累计取均值、量指标取求和；目标为 0 时 yearRate 兜底 0。
     */
    public static IndDerive derive(IndIndicator ind, IndMonthSeries s) {
        List<Double> ty = s.getThisYear();
        int lastIdx = -1;
        for (int i = 0; i < ty.size(); i += 1) {
            if (ty.get(i) != null) {
                lastIdx = i;
            }
        }
        int window = lastIdx + 1;
        double cur = lastIdx >= 0 ? ty.get(lastIdx) : 0;
        double prev = lastIdx >= 1 && ty.get(lastIdx - 1) != null ? ty.get(lastIdx - 1) : 0;
        double cumLy = 0;
        double cumTy = 0;
        int n = 0;
        for (int i = 0; i < window; i += 1) {
            cumLy += s.getLastYear().get(i);
            Double v = ty.get(i);
            if (v != null) {
                cumTy += v;
                n += 1;
            }
        }
        boolean rate = "rate".equals(ind.getKind());
        double cum = rate ? (n > 0 ? round(cumTy / n, ind.getPrecision()) : 0) : round(cumTy, ind.getPrecision());
        double cumLast = rate ? (window > 0 ? round(cumLy / window, ind.getPrecision()) : 0) : round(cumLy, ind.getPrecision());
        double yoyDelta = rate ? round(cum - cumLast, 2) : round(cum - cumLast, ind.getPrecision());
        IndDerive d = new IndDerive();
        d.setCur(cur);
        d.setPrev(prev);
        d.setCum(cum);
        d.setCumLast(cumLast);
        d.setYoy(yoyOf(cum, cumLast, ind.getKind()));
        d.setYoyDelta(yoyDelta);
        d.setMom(prev != 0 ? round((cur - prev) / prev * 100, 2) : 0);
        d.setMomDelta(round(cur - prev, ind.getPrecision()));
        d.setYearRate(ind.getTarget() != 0 ? round(cum / ind.getTarget() * 100, 1) : 0);
        return d;
    }

    /**
     * 趋势序列（移植 derive.ts seriesData）：12 期，未出数月份 cum/yoy 为 null；
     * lastCum 恒算（季节基线用）；率指标计划恒为目标值，量指标为计划累加。
     */
    public static IndTrendSeries seriesData(IndIndicator ind, IndMonthSeries s) {
        boolean rate = "rate".equals(ind.getKind());
        List<String> labels = new ArrayList<>(12);
        List<Double> lastYear = new ArrayList<>(12);
        List<Double> cum = new ArrayList<>(12);
        List<Double> plan = new ArrayList<>(12);
        List<Double> yoy = new ArrayList<>(12);
        List<Double> lastCum = new ArrayList<>(12);
        double accTy = 0;
        double accLy = 0;
        double planAcc = 0;
        for (int i = 0; i < 12; i += 1) {
            labels.add((i + 1) + "月");
            lastYear.add(s.getLastYear().get(i));
            accLy += s.getLastYear().get(i);
            Double value = s.getThisYear().get(i);
            if (value != null) {
                accTy += value;
                double cumV = rate ? round(accTy / (i + 1), ind.getPrecision()) : round(accTy, ind.getPrecision());
                double cumL = rate ? round(accLy / (i + 1), ind.getPrecision()) : round(accLy, ind.getPrecision());
                cum.add(cumV);
                yoy.add(yoyOf(cumV, cumL, ind.getKind()));
            } else {
                cum.add(null);
                yoy.add(null);
            }
            lastCum.add(rate ? round(accLy / (i + 1), ind.getPrecision()) : round(accLy, ind.getPrecision()));
            planAcc += s.getPlan().get(i);
            plan.add(rate ? ind.getTarget() : round(planAcc, ind.getPrecision()));
        }
        IndTrendSeries t = new IndTrendSeries();
        t.setLabels(labels);
        t.setLastYear(lastYear);
        t.setCum(cum);
        t.setPlan(plan);
        t.setYoy(yoy);
        t.setLastCum(lastCum);
        t.setUnit(ind.getUnit());
        t.setKind(ind.getKind());
        t.setPeriod(ind.getCycle());
        return t;
    }

    /** 本年相对去年同期的增长因子（季节基线用）；末期缺失或去年为 0 时兜底 1 */
    public static double growthOf(List<Double> cum, List<Double> lastCum) {
        int n = cum.size();
        Double cur = n > 0 ? cum.get(n - 1) : null;
        Double last = lastCum != null && lastCum.size() >= n && n > 0 ? lastCum.get(n - 1) : null;
        if (cur == null || last == null || last == 0) {
            return 1;
        }
        return cur / last;
    }
}