package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndAlertMeta;
import org.flowengine.indicator.domain.model.IndAnomaly;
import org.flowengine.indicator.domain.model.IndContribution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 20261115-chenweihua
 * 智能分析算法（逐行移植前端 data/analytics.ts）：异常检测 / 贡献度 / 元监控。
 * 只用可解释的统计方法，不引入 ML 依赖；纯静态不写状态。
 * 方法论：滚动均值+标准差基线；有同比序列时用「去年同期×同比因子」季节基线；
 * 异常三分类（点/上下文/集体）；元监控以人工确认告警为标签算误报率与覆盖率。
 */
public final class IndAnalytics {

    /** 滚动基线窗口长度（月） */
    public static final int WINDOW = 3;
    /** 偏离基线多少倍标准差判为异常 */
    public static final double SIGMA = 2;
    /** 连续同向偏离多少期判为集体异常 */
    public static final int COLLECTIVE = 3;
    /** 预测步长（月） */
    public static final int HORIZON = 3;
    /** Holt 平滑系数：水平 */
    public static final double ALPHA = 0.5;
    /** Holt 平滑系数：趋势 */
    public static final double BETA = 0.3;
    /** 置信带倍数（残差标准差） */
    public static final double BAND = 1.96;

    private IndAnalytics() {
    }

    /** 检测选项（前端 DetectOptions 的 Java 形状，全部可空走缺省） */
    public static class DetectOptions {
        /** rolling / seasonal；缺省按有无去年同期序列自动选择 */
        public String mode;
        public Double sigma;
        /** 同比因子（季节基线用），缺省 1 */
        public Double growth;
        /** 去年同期序列（季节基线用） */
        public List<Double> lastYear;
    }

    /** 贡献度分解输入项 */
    public static class ContributionPart {
        public String name;
        public double value;
        public double plan;

        public ContributionPart(String name, double value, double plan) {
            this.name = name;
            this.value = value;
            this.plan = plan;
        }
    }

    public static double mean(List<Double> list) {
        if (list.isEmpty()) {
            return 0;
        }
        double acc = 0;
        for (double v : list) {
            acc += v;
        }
        return acc / list.size();
    }

    /** 样本标准差（n-1）；不足 2 个返回 0 */
    private static double stdDev(List<Double> list) {
        if (list.size() < 2) {
            return 0;
        }
        double m = mean(list);
        double acc = 0;
        for (double v : list) {
            acc += (v - m) * (v - m);
        }
        return Math.sqrt(acc / (list.size() - 1));
    }

    /** 取最近 WINDOW 期的有效值（不含当前点，避免自证） */
    private static List<Double> trailing(List<Double> values, int index) {
        List<Double> out = new ArrayList<>();
        for (int i = Math.max(0, index - WINDOW); i < index; i += 1) {
            Double v = values.get(i);
            if (v != null) {
                out.add(v);
            }
        }
        return out;
    }

    /** 季节基线：去年同期值 × 同比因子；没有去年同期或为 0 时返回 null（调用方回退滚动基线） */
    private static Double seasonalBaseline(List<Double> lastYear, int index, double growth) {
        if (index >= lastYear.size()) {
            return null;
        }
        Double ly = lastYear.get(index);
        if (ly == null || ly == 0) {
            return null;
        }
        return ly * growth;
    }

    public static List<IndAnomaly> detectAnomalies(List<Double> values, List<String> labels) {
        return detectAnomalies(values, labels, new DetectOptions());
    }

    /**
     * 异常检测：返回点级异常标注。
     * mode='seasonal' 时用去年同期基线，否则用滚动均值。
     */
    public static List<IndAnomaly> detectAnomalies(List<Double> values, List<String> labels, DetectOptions options) {
        List<Double> lastYear = options.lastYear != null ? options.lastYear : List.of();
        String mode = options.mode != null ? options.mode : (lastYear.isEmpty() ? "rolling" : "seasonal");
        double k = options.sigma != null ? options.sigma : SIGMA;
        double growth = options.growth != null ? options.growth : 1;
        List<IndAnomaly> result = new ArrayList<>();
        for (int index = 0; index < values.size(); index += 1) {
            Double value = values.get(index);
            if (value == null) {
                continue;
            }
            Double base = "seasonal".equals(mode) ? seasonalBaseline(lastYear, index, growth) : null;
            List<Double> hist = trailing(values, index);
            double baseline = base != null ? base : (hist.isEmpty() ? value : mean(hist));
            double sigma = hist.size() >= 2 ? stdDev(hist) : 0;
            if (sigma == 0) {
                continue;
            }
            double score = Math.abs(value - baseline) / sigma;
            if (score < k) {
                continue;
            }
            IndAnomaly a = new IndAnomaly();
            a.setIndex(index);
            a.setLabel(index < labels.size() ? labels.get(index) : String.valueOf(index + 1));
            a.setValue(value);
            a.setBaseline(round2(baseline));
            a.setScore(round2(score));
            a.setKind(classify(values, index, baseline));
            a.setDir(value >= baseline ? 1 : -1);
            result.add(a);
        }
        return result;
    }

    /**
     * 异常三分类：连续 >= COLLECTIVE 期同向偏离 → 集体异常；
     * 单点偏离且下一期回归基线附近 → 点异常；其余 → 上下文异常。
     */
    private static String classify(List<Double> values, int index, double baseline) {
        Double current = values.get(index);
        int dir = current != null && current >= baseline ? 1 : -1;
        int streak = 1;
        for (int i = index + 1; i < values.size(); i += 1) {
            Double v = values.get(i);
            if (v == null) {
                break;
            }
            int sameDir = v >= baseline ? 1 : -1;
            if (sameDir != dir) {
                break;
            }
            streak += 1;
        }
        if (streak >= COLLECTIVE) {
            return "集体异常";
        }
        Double next = index + 1 < values.size() ? values.get(index + 1) : null;
        double currentGap = current == null ? 0 : Math.abs(current - baseline);
        if (next != null && Math.abs(next - baseline) < currentGap * 0.5) {
            return "点异常";
        }
        return "上下文异常";
    }

    public static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    /**
     * 贡献度分解：把各部分对「实际 vs 计划」总偏离的贡献拆开并按绝对值倒序。
     * 比率类指标跨维度不可加，界面须标注「按偏离量分解」，因此算法不区分类型。
     */
    public static List<IndContribution> contributions(List<ContributionPart> parts) {
        List<IndContribution> rows = new ArrayList<>(parts.size());
        double totalAbs = 0;
        for (ContributionPart p : parts) {
            IndContribution r = new IndContribution();
            r.setName(p.name);
            r.setValue(p.value);
            r.setContribution(round2(p.value - p.plan));
            r.setShare(0);
            r.setLevel("none");
            rows.add(r);
            totalAbs += Math.abs(r.getContribution());
        }
        for (IndContribution r : rows) {
            r.setShare(totalAbs != 0 ? round2(Math.abs(r.getContribution()) / totalAbs * 100) : 0);
            r.setLevel(r.getContribution() > 0 ? "normal" : "watch");
        }
        // List.sort 是稳定排序，与 JS Array.sort 的稳定性一致（同值保持原序）
        rows.sort(Comparator.comparingDouble((IndContribution r) -> Math.abs(r.getContribution())).reversed());
        return rows;
    }

    /**
     * 元监控：以「已确认告警」为标签，与算法检出对比，算误报率与覆盖率。
     * 这是监控系统的监控 —— 没有它，无法知道检测器本身是否还有效。
     */
    public static IndAlertMeta detectMeta(int detected, int labeled, int hit, int periods) {
        double precision = detected != 0 ? round2(hit * 100.0 / detected) : 0;
        double recall = labeled != 0 ? round2(hit * 100.0 / labeled) : 0;
        IndAlertMeta meta = new IndAlertMeta();
        meta.setPrecision(precision);
        meta.setRecall(recall);
        meta.setFalseRate(round2(100 - precision));
        meta.setCoverage(round2(labeled * 100.0 / Math.max(1, periods)));
        meta.setMissed(labeled - hit);
        meta.setDetected(detected);
        return meta;
    }
}