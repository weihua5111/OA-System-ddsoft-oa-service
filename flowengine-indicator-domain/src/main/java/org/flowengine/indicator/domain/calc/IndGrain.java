package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndAnomaly;
import org.flowengine.indicator.domain.model.IndForecast;
import org.flowengine.indicator.domain.model.IndGrainResult;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261115-chenweihua
 * 多粒度折叠与预测（逐行移植前端 data/grain.ts）。口径最易算错的一层：
 * ① 累计序列只能取期末值（季末累计/年末累计），求和会重复计数；
 * ② 当期值序列才求和（量）/取平均（率）；
 * ③ 折叠后季节基线用去年同期同粒度累计（growth=1）；
 * ④ 预测只在月粒度外推，季/年用空带表示「不预测」而不是「预测为 0」；
 * ⑤ 末尾连续未出数月份先裁剪，否则预测标签与轴上月份重名。
 */
public final class IndGrain {

    private static final Pattern MONTH_LABEL = Pattern.compile("(\\d+)\\s*月");

    private IndGrain() {
    }

    /** 折叠输入（前端 GrainInput 的 Java 形状） */
    public static class GrainInput {
        /** 本年累计 */
        public List<Double> cum;
        /** 本年累计计划 */
        public List<Double> plan;
        /** 去年当期值（图表「去年同期」柱） */
        public List<Double> lastYear;
        /** 去年同期累计（同比与季节基线用） */
        public List<Double> lastCum;
        /** 月度标签 */
        public List<String> labels;
        /** amount / rate */
        public String kind;
        /** 月 / 季 / 年 */
        public String grain;
    }

    /** 折叠输出 */
    public static class Folded {
        public List<String> labels = new ArrayList<>();
        public List<Double> values = new ArrayList<>();
    }

    /** 空预测带：数据不足或非月粒度时用，表示「不预测」 */
    public static IndForecast emptyForecast() {
        IndForecast f = new IndForecast();
        f.setLabels(new ArrayList<>());
        f.setValue(new ArrayList<>());
        f.setLower(new ArrayList<>());
        f.setUpper(new ArrayList<>());
        return f;
    }

    /**
     * Holt 线性趋势预测：对已有的期末序列做水平/趋势二阶平滑，外推 horizon 期。
     * 置信带随步长展宽（sigma × √step × 1.96），sigma 是绝对残差均值（不是标准差）。
     */
    public static IndForecast forecastBand(List<Double> values, List<String> labels, int horizon) {
        List<Double> points = new ArrayList<>();
        for (Double v : values) {
            if (v != null) {
                points.add(v);
            }
        }
        if (points.size() < 3) {
            return emptyForecast();
        }
        double level = points.get(0);
        double trend = points.get(1) - points.get(0);
        List<Double> residuals = new ArrayList<>();
        for (int i = 1; i < points.size(); i += 1) {
            double prevLevel = level;
            level = IndAnalytics.ALPHA * points.get(i) + (1 - IndAnalytics.ALPHA) * (level + trend);
            trend = IndAnalytics.BETA * (level - prevLevel) + (1 - IndAnalytics.BETA) * trend;
            residuals.add(Math.abs(points.get(i) - (prevLevel + trend)));
        }
        double sigma = residuals.isEmpty() ? 0 : IndAnalytics.mean(residuals);

        // 基线月份取「最后一个有数据的期」，不能取标签轴最后一项：
        // 数据只到 10 月而轴有 12 项时，按 12 月推会得到 1月/2月/3月，与真实月份重名。
        int baseIdx = -1;
        for (int i = 0; i < values.size(); i += 1) {
            if (values.get(i) != null) {
                baseIdx = i;
            }
        }
        if (baseIdx < 0) {
            return emptyForecast();
        }
        int baseMonth = parseMonth(baseIdx < labels.size() ? labels.get(baseIdx) : "");
        IndForecast out = emptyForecast();
        for (int step = 1; step <= horizon; step += 1) {
            double value = level + trend * step;
            double spread = sigma * Math.sqrt(step) * IndAnalytics.BAND;
            out.getLabels().add(nextLabel(baseMonth, step));
            out.getValue().add(IndAnalytics.round2(value));
            out.getLower().add(IndAnalytics.round2(value - spread));
            out.getUpper().add(IndAnalytics.round2(value + spread));
        }
        return out;
    }

    /** 「10月」→ 10；解析不出来时按 1 月兜底 */
    private static int parseMonth(String label) {
        Matcher m = MONTH_LABEL.matcher(label);
        return m.find() ? Integer.parseInt(m.group(1)) : 1;
    }

    /** 「10月」→「11月」式的下一期标签；跨年标「次年」避免与轴上月份重名 */
    private static String nextLabel(int month, int step) {
        int total = month - 1 + step;
        int m = total % 12 + 1;
        return total >= 12 ? "次年" + m + "月" : m + "月";
    }

    /**
     * 多粒度折叠：把月度序列折成季/年。
     * cumulative=true（累计序列）取期末值；否则量求和、率取平均。
     */
    public static Folded foldGrain(List<Double> values, List<String> labels, String grain, String kind, boolean cumulative) {
        Folded out = new Folded();
        if ("月".equals(grain)) {
            out.labels = new ArrayList<>(labels);
            out.values = new ArrayList<>(values);
            return out;
        }
        int size = "季".equals(grain) ? 3 : 12;
        for (int i = 0; i < values.size(); i += size) {
            List<Double> valid = new ArrayList<>();
            for (int j = i; j < Math.min(i + size, values.size()); j += 1) {
                Double v = values.get(j);
                if (v != null) {
                    valid.add(v);
                }
            }
            out.labels.add("季".equals(grain) ? (i / size + 1) + "季度" : "全年");
            if (valid.isEmpty()) {
                out.values.add(null);
            } else if (cumulative) {
                // 累计序列：取该粒度内的最后一个有效值（期末累计）
                out.values.add(IndAnalytics.round2(valid.get(valid.size() - 1)));
            } else {
                double total;
                if ("rate".equals(kind)) {
                    total = IndAnalytics.mean(valid);
                } else {
                    total = 0;
                    for (double v : valid) {
                        total += v;
                    }
                }
                out.values.add(IndAnalytics.round2(total));
            }
        }
        return out;
    }

    /** 末尾连续的未出数月份要裁掉：返回最后一个有效值索引 + 1 */
    private static int trailingCount(List<Double> values) {
        int last = -1;
        for (int i = 0; i < values.size(); i += 1) {
            if (values.get(i) != null) {
                last = i;
            }
        }
        return last + 1;
    }

    private static <T> List<T> slice(List<T> list, int n) {
        if (list == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(list.subList(0, Math.min(n, list.size())));
    }

    private static List<Double> zeroFilled(List<Double> values) {
        List<Double> out = new ArrayList<>(values.size());
        for (Double v : values) {
            out.add(v != null ? v : 0);
        }
        return out;
    }

    /**
     * 把「累计 + 计划 + 去年同期当期值 + 去年同期累计」整套序列折到目标粒度，
     * 并重算同比、预测与异常（移植 grain.ts grainSeries）。
     */
    public static IndGrainResult grainSeries(GrainInput input) {
        int keep = trailingCount(input.cum);
        List<String> labels = slice(input.labels, keep);
        Folded cum = foldGrain(slice(input.cum, keep), labels, input.grain, input.kind, true);
        Folded plan = foldGrain(slice(input.plan, keep), labels, input.grain, input.kind, true);
        Folded lastYear = input.lastYear != null && !input.lastYear.isEmpty()
            ? foldGrain(slice(input.lastYear, keep), labels, input.grain, input.kind, false) : null;
        Folded lastCum = input.lastCum != null && !input.lastCum.isEmpty()
            ? foldGrain(slice(input.lastCum, keep), labels, input.grain, input.kind, true) : null;
        List<Double> lastYearValues = zeroFilled(lastYear != null ? lastYear.values : List.of());
        List<Double> lastCumValues = zeroFilled(lastCum != null ? lastCum.values : List.of());

        List<Double> yoy = new ArrayList<>(cum.values.size());
        for (int i = 0; i < cum.values.size(); i += 1) {
            Double v = cum.values.get(i);
            double base = i < lastCumValues.size() ? lastCumValues.get(i) : 0;
            if (v == null || base == 0) {
                yoy.add(null);
            } else {
                yoy.add("rate".equals(input.kind)
                    ? IndAnalytics.round2(v - base)
                    : IndAnalytics.round2((v - base) / base * 100));
            }
        }

        IndForecast forecast = "月".equals(input.grain)
            ? forecastBand(cum.values, cum.labels, IndAnalytics.HORIZON) : emptyForecast();
        IndAnalytics.DetectOptions opts = new IndAnalytics.DetectOptions();
        opts.mode = "seasonal";
        opts.growth = 1.0;
        opts.lastYear = lastCumValues;
        List<IndAnomaly> anomalies = IndAnalytics.detectAnomalies(cum.values, cum.labels, opts);

        IndGrainResult result = new IndGrainResult();
        result.setGrain(input.grain);
        result.setLabels(cum.labels);
        result.setCum(cum.values);
        result.setPlan(zeroFilled(plan.values));
        result.setLastYear(lastYearValues);
        result.setLastCum(lastCumValues);
        result.setYoy(yoy);
        result.setForecast(forecast);
        result.setAnomalies(anomalies);
        return result;
    }
}