package org.flowengine.indicator.domain.calc;

import org.flowengine.indicator.domain.model.IndAlertMeta;
import org.flowengine.indicator.domain.model.IndAnomaly;
import org.flowengine.indicator.domain.model.IndContribution;
import org.flowengine.indicator.domain.model.IndDerive;
import org.flowengine.indicator.domain.model.IndGrainResult;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.model.IndMonthSeries;
import org.flowengine.indicator.domain.model.IndTrendSeries;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261115-chenweihua
 * 数值对拍单测（任务书 §9.2 全表＋边界守卫）。
 *
 * <p>为什么放 domain 且纯 JUnit：被测三个类是无状态静态算法，不碰库不起 Spring，
 * 期望值直接取任务书 §9.2 的已知序列手推结果（与前端 derive.ts/grain.ts/analytics.ts
 * 同一 IEEE754 口径），任何一处移植偏差都会在这里先红，而不是等联调时图表画错。</p>
 *
 * <p>为什么 double 断言带 1e-9 容差：算法输出是 Math.round 后的离散值，理论上逐位相等，
 * 容差只防字面量解析与运算次序的最后一位抖动，不掩盖真实算错（真实偏差远大于 1e-9）。</p>
 */
@Tag("local")
@Tag("dev")
@DisplayName("指标算法数值对拍（任务书 §9.2）")
class IndCalcTruthTest {

    private static final double EPS = 1e-9;

    /** §9.2 已知序列：本年累计（10 个月有数，尾部未出数必须保持 null 不得填 0） */
    private static List<Double> cum12() {
        return ds(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0, null, null);
    }

    /** §9.2 已知序列：去年同期累计 */
    private static List<Double> lastCum12() {
        return ds(8.0, 15.0, 25.0, 30.0, 45.0, 55.0, 62.0, 70.0, 80.0, 88.0, null, null);
    }

    /** §9.2 已知序列：去年当期值（折叠时求和，与累计序列口径不同） */
    private static List<Double> lastYear12() {
        return ds(5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0, 12.0, 13.0, 14.0, null, null);
    }

    /** §9.2「plan 同构」：与 cum 同形状（10 期有数＋2 期 null） */
    private static List<Double> plan12() {
        return ds(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0, null, null);
    }

    private static List<String> monthLabels() {
        List<String> labels = new ArrayList<>(12);
        for (int i = 1; i <= 12; i += 1) {
            labels.add(i + "月");
        }
        return labels;
    }

    private static List<Double> ds(Double... values) {
        return Arrays.asList(values);
    }

    private static IndGrain.GrainInput grainInput(String grain, String kind) {
        IndGrain.GrainInput in = new IndGrain.GrainInput();
        in.cum = cum12();
        in.plan = plan12();
        in.lastYear = lastYear12();
        in.lastCum = lastCum12();
        in.labels = monthLabels();
        in.kind = kind;
        in.grain = grain;
        return in;
    }

    /** 量指标：月度当期值恒 10（累计即 10,20,...,100），去年 12 期齐全（seriesData 要求非空） */
    private static IndMonthSeries amountSeries() {
        IndMonthSeries s = new IndMonthSeries();
        s.setThisYear(ds(10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, null, null));
        s.setLastYear(ds(5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0, 12.0, 13.0, 14.0, 15.0, 16.0));
        s.setPlan(ds(10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0, 10.0));
        return s;
    }

    /** 率指标：首期 90 vs 去年 88 → 同比百分点差恰为 §9.2 期望的 2 */
    private static IndMonthSeries rateSeries() {
        IndMonthSeries s = new IndMonthSeries();
        s.setThisYear(ds(90.0, 92.0, 94.0, 96.0, 98.0, 100.0, 102.0, 104.0, 106.0, 108.0, null, null));
        s.setLastYear(ds(88.0, 89.0, 90.0, 91.0, 92.0, 93.0, 94.0, 95.0, 96.0, 97.0, 98.0, 99.0));
        s.setPlan(ds(95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0, 95.0));
        return s;
    }

    private static IndIndicator indicator(String kind, double target) {
        IndIndicator ind = new IndIndicator();
        ind.setKind(kind);
        ind.setTarget(target);
        ind.setPrecision(2);
        ind.setUnit("rate".equals(kind) ? "%" : "万元");
        ind.setCycle("月");
        return ind;
    }

    private static void assertSeries(List<Double> expected, List<Double> actual) {
        assertEquals(expected.size(), actual.size(), "序列长度");
        for (int i = 0; i < expected.size(); i += 1) {
            Double e = expected.get(i);
            Double a = actual.get(i);
            if (e == null) {
                assertNull(a, "第 " + i + " 期应为 null（未出数不得填 0）");
            } else {
                assertNotNull(a, "第 " + i + " 期不应为 null");
                assertEquals(e, a, EPS, "第 " + i + " 期数值");
            }
        }
    }

    private static void assertAllFinite(List<Double> values) {
        for (Double v : values) {
            if (v != null) {
                assertTrue(Double.isFinite(v), "接口数值不得出现 Infinity/NaN：" + v);
            }
        }
    }

    @Nested
    @DisplayName("月粒度：裁尾部 null＋预测标签跨年")
    class MonthGrain {

        @Test
        @DisplayName("cum 长度 10，labels 1月~10月")
        void trimTrailingNulls() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("月", "amount"));
            assertEquals(10, r.getCum().size());
            assertEquals(monthLabels().subList(0, 10), r.getLabels());
            assertSeries(cum12().subList(0, 10), r.getCum());
        }

        @Test
        @DisplayName("forecast.labels = ['11月','12月','次年1月']（基线取最后有数月，不是轴尾 12月）")
        void forecastLabelsCrossYear() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("月", "amount"));
            assertEquals(List.of("11月", "12月", "次年1月"), r.getForecast().getLabels());
            assertEquals(3, r.getForecast().getValue().size());
            assertAllFinite(r.getForecast().getValue());
            assertAllFinite(r.getForecast().getLower());
            assertAllFinite(r.getForecast().getUpper());
        }

        @Test
        @DisplayName("量同比首期 = (10-8)/8*100 = 25")
        void yoyFirstPeriod() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("月", "amount"));
            assertEquals(25.0, r.getYoy().get(0), EPS);
        }
    }

    @Nested
    @DisplayName("季粒度：累计取期末值，当期值才求和")
    class QuarterGrain {

        @Test
        @DisplayName("cum=[30,60,90,100]（期末值，不是 60/150/240/300）")
        void cumulativeTakesPeriodEnd() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("季", "amount"));
            assertSeries(ds(30.0, 60.0, 90.0, 100.0), r.getCum());
        }

        @Test
        @DisplayName("lastCum=[25,55,80,88]；lastYear=[18,27,36,14]（当期值求和）")
        void lastCumAndLastYear() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("季", "amount"));
            assertSeries(ds(25.0, 55.0, 80.0, 88.0), r.getLastCum());
            assertSeries(ds(18.0, 27.0, 36.0, 14.0), r.getLastYear());
        }

        @Test
        @DisplayName("labels=['1季度'..'4季度']；forecast 为空（季粒度不预测）")
        void labelsAndEmptyForecast() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("季", "amount"));
            assertEquals(List.of("1季度", "2季度", "3季度", "4季度"), r.getLabels());
            assertTrue(r.getForecast().getLabels().isEmpty());
            assertTrue(r.getForecast().getValue().isEmpty());
        }

        @Test
        @DisplayName("季同比按折叠后累计算：[20, 9.09, 12.5, 13.64]")
        void yoyAfterFold() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("季", "amount"));
            assertSeries(ds(20.0, 9.09, 12.5, 13.64), r.getYoy());
        }
    }

    @Nested
    @DisplayName("年粒度：12 月累计 = 最后有数月累计")
    class YearGrain {

        @Test
        @DisplayName("cum=[100]，labels=['全年']，forecast 为空")
        void yearFold() {
            IndGrainResult r = IndGrain.grainSeries(grainInput("年", "amount"));
            assertSeries(ds(100.0), r.getCum());
            assertEquals(List.of("全年"), r.getLabels());
            assertTrue(r.getForecast().getLabels().isEmpty());
            assertSeries(ds(95.0), r.getLastYear());
            assertSeries(ds(88.0), r.getLastCum());
        }
    }

    @Nested
    @DisplayName("同比口径：量百分比 / 率百分点 / 除零兜底")
    class Yoy {

        @Test
        @DisplayName("量指标同比 (cum-lastCum)/lastCum*100，首期 25")
        void amountPercent() {
            assertEquals(25.0, IndCalculator.yoyOf(10, 8, "amount"), EPS);
        }

        @Test
        @DisplayName("率指标同比取百分点差 cum-lastCum，首期 2")
        void ratePercentagePoints() {
            assertEquals(2.0, IndCalculator.yoyOf(10, 8, "rate"), EPS);
            IndTrendSeries t = IndCalculator.seriesData(indicator("rate", 95), rateSeries());
            assertEquals(2.0, t.getYoy().get(0), EPS);
        }

        @Test
        @DisplayName("去年同期为 0 → 兜底 0，不得 Infinity；-100% 是有限值")
        void zeroBaseAndMinusHundred() {
            assertEquals(0.0, IndCalculator.yoyOf(10, 0, "amount"), EPS);
            assertEquals(-100.0, IndCalculator.yoyOf(0, 10, "amount"), EPS);
            assertTrue(Double.isFinite(IndCalculator.yoyOf(0, 10, "amount")));
        }
    }

    @Nested
    @DisplayName("趋势序列 seriesData：12 期、null 断点、率计划恒目标")
    class SeriesData {

        @Test
        @DisplayName("量指标：cum 累加、未出数 null、plan 累加、lastCum 恒算")
        void amountTrend() {
            IndTrendSeries t = IndCalculator.seriesData(indicator("amount", 120), amountSeries());
            assertEquals(monthLabels(), t.getLabels());
            assertSeries(cum12(), t.getCum());
            assertSeries(ds(10.0, 20.0, 30.0, 40.0, 50.0, 60.0, 70.0, 80.0, 90.0, 100.0, 110.0, 120.0), t.getPlan());
            assertSeries(ds(5.0, 11.0, 18.0, 26.0, 35.0, 45.0, 56.0, 68.0, 81.0, 95.0, 110.0, 126.0), t.getLastCum());
            assertEquals(100.0, t.getYoy().get(0), EPS);
            assertNull(t.getCum().get(10));
            assertNull(t.getYoy().get(11));
            assertAllFinite(t.getCum());
            assertAllFinite(t.getYoy());
        }

        @Test
        @DisplayName("率指标：cum 取均值、plan 恒为目标值（12 项）、同比百分点")
        void rateTrend() {
            IndTrendSeries t = IndCalculator.seriesData(indicator("rate", 95), rateSeries());
            assertEquals(90.0, t.getCum().get(0), EPS);
            assertEquals(91.0, t.getCum().get(1), EPS);
            // 率累计是均值不是期末值：mean(90,92,94)=92（曾误把第 3 期原始值 94 当累计）
            assertEquals(92.0, t.getCum().get(2), EPS);
            assertEquals(12, t.getPlan().size());
            for (Double p : t.getPlan()) {
                assertEquals(95.0, p, EPS);
            }
            assertNull(t.getCum().get(10));
        }
    }

    @Nested
    @DisplayName("派生值 derive：窗口=最后有数月+1，yearRate 除零兜底")
    class Derive {

        @Test
        @DisplayName("量指标：cum=100 cumLast=95 yoy=5.26 yearRate=83.3")
        void amountDerive() {
            IndDerive d = IndCalculator.derive(indicator("amount", 120), amountSeries());
            assertEquals(10.0, d.getCur(), EPS);
            assertEquals(10.0, d.getPrev(), EPS);
            assertEquals(100.0, d.getCum(), EPS);
            assertEquals(95.0, d.getCumLast(), EPS);
            assertEquals(5.26, d.getYoy(), EPS);
            assertEquals(0.0, d.getMom(), EPS);
            assertEquals(83.3, d.getYearRate(), EPS);
        }

        @Test
        @DisplayName("率指标：cum 取均值 99，cumLast 92.5，同比百分点 6.5")
        void rateDerive() {
            IndDerive d = IndCalculator.derive(indicator("rate", 95), rateSeries());
            assertEquals(99.0, d.getCum(), EPS);
            assertEquals(92.5, d.getCumLast(), EPS);
            assertEquals(6.5, d.getYoy(), EPS);
            assertEquals(104.2, d.getYearRate(), EPS);
        }

        @Test
        @DisplayName("target=0 → yearRate=0，不得 Infinity（任务书坑 #12）")
        void zeroTargetFallback() {
            IndDerive d = IndCalculator.derive(indicator("amount", 0), amountSeries());
            assertEquals(0.0, d.getYearRate(), EPS);
            assertTrue(Double.isFinite(d.getYearRate()));
        }
    }

    @Nested
    @DisplayName("贡献度 root-cause：value-plan、绝对值归一、稳定倒序")
    class Contributions {

        @Test
        @DisplayName("contribution=value-plan；share 按绝对值归一；倒序")
        void decompose() {
            List<IndAnalytics.ContributionPart> parts = List.of(
                new IndAnalytics.ContributionPart("A", 100, 90),
                new IndAnalytics.ContributionPart("B", 50, 70),
                new IndAnalytics.ContributionPart("C", 30, 30));
            List<IndContribution> rows = IndAnalytics.contributions(parts);
            assertEquals(List.of("B", "A", "C"), rows.stream().map(IndContribution::getName).toList());
            assertEquals(-20.0, rows.get(0).getContribution(), EPS);
            assertEquals(66.67, rows.get(0).getShare(), EPS);
            assertEquals(10.0, rows.get(1).getContribution(), EPS);
            assertEquals(33.33, rows.get(1).getShare(), EPS);
            assertEquals(0.0, rows.get(2).getContribution(), EPS);
            assertEquals(0.0, rows.get(2).getShare(), EPS);
            assertEquals("watch", rows.get(0).getLevel());
            assertEquals("normal", rows.get(1).getLevel());
        }

        @Test
        @DisplayName("同绝对值保持原序（稳定排序，与 JS Array.sort 一致）")
        void stableSort() {
            List<IndAnalytics.ContributionPart> parts = List.of(
                new IndAnalytics.ContributionPart("D", 40, 30),
                new IndAnalytics.ContributionPart("E", 20, 30));
            List<IndContribution> rows = IndAnalytics.contributions(parts);
            assertEquals(List.of("D", "E"), rows.stream().map(IndContribution::getName).toList());
        }

        @Test
        @DisplayName("全零偏离 → share 全 0，不得 NaN")
        void allZero() {
            List<IndAnalytics.ContributionPart> parts = List.of(
                new IndAnalytics.ContributionPart("A", 30, 30),
                new IndAnalytics.ContributionPart("B", 50, 50));
            List<IndContribution> rows = IndAnalytics.contributions(parts);
            for (IndContribution r : rows) {
                assertEquals(0.0, r.getShare(), EPS);
                assertTrue(Double.isFinite(r.getShare()));
            }
        }
    }

    @Nested
    @DisplayName("元监控 alert-meta：precision/coverage/falseRate/missed")
    class AlertMeta {

        @Test
        @DisplayName("precision=hit/detected；coverage=labeled/总期数；falseRate=100-precision")
        void metaMath() {
            IndAlertMeta m = IndAnalytics.detectMeta(10, 8, 6, 12);
            assertEquals(60.0, m.getPrecision(), EPS);
            assertEquals(75.0, m.getRecall(), EPS);
            assertEquals(40.0, m.getFalseRate(), EPS);
            assertEquals(66.67, m.getCoverage(), EPS);
            assertEquals(2, m.getMissed());
            assertEquals(10, m.getDetected());
        }

        @Test
        @DisplayName("detected=0 → precision=0、falseRate=100，不得除零")
        void zeroDetected() {
            IndAlertMeta m = IndAnalytics.detectMeta(0, 5, 0, 10);
            assertEquals(0.0, m.getPrecision(), EPS);
            assertEquals(100.0, m.getFalseRate(), EPS);
            assertEquals(50.0, m.getCoverage(), EPS);
            assertEquals(5, m.getMissed());
        }

        @Test
        @DisplayName("periods=0 → coverage 分母兜底 1")
        void zeroPeriods() {
            IndAlertMeta m = IndAnalytics.detectMeta(4, 4, 4, 0);
            assertEquals(400.0, m.getCoverage(), EPS);
            assertTrue(Double.isFinite(m.getCoverage()));
        }
    }

    @Nested
    @DisplayName("异常检测：滚动基线与季节基线")
    class Anomalies {

        @Test
        @DisplayName("滚动基线：尖峰 100 偏离 88σ；index3 恰 2σ 也计入（score<k 严格小于，与前端一致）")
        void rollingSpike() {
            List<Double> values = ds(10.0, 12.0, 11.0, 13.0, 100.0, 12.0, 11.0, 13.0);
            List<IndAnomaly> found = IndAnalytics.detectAnomalies(values, monthLabels());
            // 前端 analytics.ts:116 `if (score < k) return` ⇒ score==k 计入。
            // index3：值 13、滚动基线 mean(10,12,11)=11、σ=1 ⇒ score=2.0==k 命中（集体异常）；
            // index4：值 100、基线 mean(12,11,13)=12、σ=1 ⇒ score=88（点异常）。共 2 条。
            assertEquals(2, found.size());
            IndAnomaly a3 = found.get(0);
            assertEquals(3, a3.getIndex());
            assertEquals(11.0, a3.getBaseline(), EPS);
            assertEquals(2.0, a3.getScore(), EPS);
            assertEquals("集体异常", a3.getKind());
            assertEquals(1, a3.getDir());
            IndAnomaly a4 = found.get(1);
            assertEquals(4, a4.getIndex());
            assertEquals(12.0, a4.getBaseline(), EPS);
            assertEquals(88.0, a4.getScore(), EPS);
            assertEquals("点异常", a4.getKind());
            assertEquals(1, a4.getDir());
        }

        @Test
        @DisplayName("季节基线：去年同期×growth 作基线；index3 偏离 3σ、index4 偏离 50σ 共 2 条")
        void seasonalBaseline() {
            List<Double> values = ds(10.0, 12.0, 11.0, 13.0, 100.0, 12.0, 11.0, 13.0);
            IndAnalytics.DetectOptions opts = new IndAnalytics.DetectOptions();
            opts.mode = "seasonal";
            opts.growth = 1.0;
            opts.lastYear = ds(10.0, 10.0, 10.0, 10.0, 50.0, 10.0, 10.0, 10.0);
            List<IndAnomaly> found = IndAnalytics.detectAnomalies(values, monthLabels(), opts);
            // index3：季节基线 lastYear[3]=10、σ=1 ⇒ score=|13-10|/1=3（集体异常）；
            // index4：季节基线 lastYear[4]=50、σ=1 ⇒ score=|100-50|/1=50（上下文异常）。
            assertEquals(2, found.size());
            assertEquals(3, found.get(0).getIndex());
            assertEquals(10.0, found.get(0).getBaseline(), EPS);
            assertEquals(3.0, found.get(0).getScore(), EPS);
            assertEquals(4, found.get(1).getIndex());
            assertEquals(50.0, found.get(1).getBaseline(), EPS);
            assertEquals(50.0, found.get(1).getScore(), EPS);
            assertEquals("上下文异常", found.get(1).getKind());
        }

        @Test
        @DisplayName("恒定序列 σ=0 → 不误报（无波动就没有异常）")
        void flatNoFalsePositive() {
            List<Double> values = ds(10.0, 10.0, 10.0, 10.0, 10.0, 10.0);
            assertTrue(IndAnalytics.detectAnomalies(values, monthLabels()).isEmpty());
        }
    }

    @Nested
    @DisplayName("边界守卫：safeDiv/round/growthOf/预测样本不足/灯色阈值")
    class Guards {

        @Test
        @DisplayName("safeDiv：分母 0 / NaN / Infinity 一律兜底，正常除照常")
        void safeDiv() {
            assertEquals(99.0, IndCalculator.safeDiv(1, 0, 99), EPS);
            assertEquals(99.0, IndCalculator.safeDiv(1, Double.NaN, 99), EPS);
            assertEquals(99.0, IndCalculator.safeDiv(Double.POSITIVE_INFINITY, 2, 99), EPS);
            assertEquals(5.0, IndCalculator.safeDiv(10, 2, 99), EPS);
        }

        @Test
        @DisplayName("round 与 JS Math.round(v*10^d)/10^d 逐位一致")
        void jsRound() {
            assertEquals(2.68, IndCalculator.round(2.675, 2), EPS);
            assertEquals(1.0, IndCalculator.round(1.005, 2), EPS);
            assertEquals(83.3, IndCalculator.round(83.33333, 1), EPS);
        }

        @Test
        @DisplayName("growthOf：末期缺失或去年为 0 → 兜底 1")
        void growthFallback() {
            assertEquals(20.0 / 15.0, IndCalculator.growthOf(ds(10.0, 20.0), ds(8.0, 15.0)), EPS);
            assertEquals(1.0, IndCalculator.growthOf(ds(10.0, 20.0), ds(8.0, 0.0)), EPS);
            assertEquals(1.0, IndCalculator.growthOf(ds(10.0, null), ds(8.0, 15.0)), EPS);
        }

        @Test
        @DisplayName("预测样本不足 3 点 → 空带（不预测，不是预测为 0）")
        void forecastTooFewPoints() {
            assertTrue(IndGrain.forecastBand(ds(10.0, 20.0), List.of("1月", "2月"), 3).getLabels().isEmpty());
            assertTrue(IndGrain.forecastBand(ds(null, null, null), monthLabels(), 3).getLabels().isEmpty());
        }

        @Test
        @DisplayName("devToLevel：正向阈值 1.5/-0.5/-1.5，负向镜像")
        void devLevelThresholds() {
            assertEquals("good", IndCalculator.devToLevel(1.5, 1));
            assertEquals("normal", IndCalculator.devToLevel(1.49, 1));
            assertEquals("normal", IndCalculator.devToLevel(-0.5, 1));
            assertEquals("watch", IndCalculator.devToLevel(-0.51, 1));
            assertEquals("watch", IndCalculator.devToLevel(-1.5, 1));
            assertEquals("warn", IndCalculator.devToLevel(-1.51, 1));
            assertEquals("good", IndCalculator.devToLevel(-1.5, -1));
            assertEquals("warn", IndCalculator.devToLevel(2, -1));
        }

        @Test
        @DisplayName("已知序列全链路输出有限：derive/seriesData/grainSeries 无 Infinity/NaN")
        void noInfinityAnywhere() {
            IndIndicator amount = indicator("amount", 120);
            IndDerive d = IndCalculator.derive(amount, amountSeries());
            assertTrue(Double.isFinite(d.getCum()));
            assertTrue(Double.isFinite(d.getYoy()));
            assertTrue(Double.isFinite(d.getYearRate()));
            IndTrendSeries t = IndCalculator.seriesData(amount, amountSeries());
            assertAllFinite(t.getCum());
            assertAllFinite(t.getYoy());
            assertAllFinite(t.getLastCum());
            assertAllFinite(t.getPlan());
            for (String grain : List.of("月", "季", "年")) {
                IndGrainResult r = IndGrain.grainSeries(grainInput(grain, "amount"));
                assertAllFinite(r.getCum());
                assertAllFinite(r.getYoy());
                assertAllFinite(r.getLastYear());
                assertAllFinite(r.getLastCum());
                assertAllFinite(r.getPlan());
            }
            // 目标为 0 的率指标同样不得产出非有限值
            IndDerive zeroTarget = IndCalculator.derive(indicator("rate", 0), rateSeries());
            assertEquals(0.0, zeroTarget.getYearRate(), EPS);
            assertFalse(Double.isInfinite(zeroTarget.getYoy()));
        }
    }
}