package org.flowengine.hr.application.talent.support;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua：B3-T6 TalentRules 纯函数边界钉死（逐字对照前端真源
 * D:\dev\oa-web\src\views\hr\demo\logic-talent.ts + __tests__\logic-talent.spec.ts）。
 * 既有 TalentRulesPerfCoefficientTest 只覆盖 perfCoefficientOf，本类补齐其余六函数边界：
 * 权重容差含等号/raw 判定防 round2 先行放宽、加权不归一化、等级阈值含等号归高档/末档兜底/空 ratios、
 * 分布 over 严格大于/未评未知计基数不计 actual、漏斗零分母 null/首阶段 null/超 100 不钳/负钳 0、
 * 学分仅 completed。BigDecimal 域 null 等价前端 NaN/Infinity 守卫（num→0）。
 * 改任一规则口径（容差/阈值/钳位/状态门/精度）本类对应用例必红。
 */
@Tag("dev")
class TalentRulesTest {

    /** 与种子 PP1 同构强制分布（百分比口径合计 100，logic-talent.spec RATIOS 逐字） */
    private static final List<TalentRules.GradeRatio> RATIOS = List.of(
            new TalentRules.GradeRatio("S", new BigDecimal("10")),
            new TalentRules.GradeRatio("A", new BigDecimal("20")),
            new TalentRules.GradeRatio("B", new BigDecimal("40")),
            new TalentRules.GradeRatio("C", new BigDecimal("20")),
            new TalentRules.GradeRatio("D", new BigDecimal("10")));

    private static TalentRules.WeightItem w(String weight) {
        return new TalentRules.WeightItem(weight == null ? null : new BigDecimal(weight));
    }

    private static TalentRules.ScoreItem s(String score, String weight) {
        return new TalentRules.ScoreItem(score == null ? null : new BigDecimal(score),
                weight == null ? null : new BigDecimal(weight));
    }

    private static TalentRules.TaskGrade g(String grade) {
        return new TalentRules.TaskGrade(grade);
    }

    private static TalentRules.FunnelStage stage(String name, Integer count) {
        return new TalentRules.FunnelStage(name, count);
    }

    private static TalentRules.EnrollmentCredit credit(String status, String credits) {
        return new TalentRules.EnrollmentCredit(status, credits == null ? null : new BigDecimal(credits));
    }

    // ===== validateWeights：容差 0.01 含等号 + raw 合计判定 =====

    @Test
    void validateWeights_恰好100_合格sum收敛两位() {
        TalentRules.WeightCheck r = TalentRules.validateWeights(List.of(w("40"), w("30"), w("20"), w("10")));
        assertTrue(r.ok());
        assertEquals(new BigDecimal("100.00"), r.sum());
    }

    @Test
    void validateWeights_上下边界99_99与100_01_容差含等号合格() {
        assertTrue(TalentRules.validateWeights(List.of(w("99.99"))).ok(), "下边界 99.99 含等号合格");
        assertEquals(new BigDecimal("99.99"), TalentRules.validateWeights(List.of(w("99.99"))).sum());
        assertTrue(TalentRules.validateWeights(List.of(w("100.01"))).ok(), "上边界 100.01 含等号合格");
        assertEquals(new BigDecimal("100.01"), TalentRules.validateWeights(List.of(w("100.01"))).sum());
    }

    @Test
    void validateWeights_越界99_98与100_02_拒绝() {
        assertFalse(TalentRules.validateWeights(List.of(w("99.98"))).ok());
        assertFalse(TalentRules.validateWeights(List.of(w("100.02"))).ok());
    }

    @Test
    void validateWeights_大于两位小数越界100_014_raw判定拒绝_sum仍收敛展示() {
        // T2 审查 Minor-1：先 round2 再判会把 100.014 收敛成 100.01 误判合格，须以 raw 合计判容差
        TalentRules.WeightCheck r = TalentRules.validateWeights(List.of(w("50.007"), w("50.007")));
        assertFalse(r.ok(), "raw 合计 100.014 超容差 0.01 须拒绝");
        assertEquals(new BigDecimal("100.01"), r.sum(), "sum 仅展示口径 round2 收敛");
    }

    @Test
    void validateWeights_小数权重求和噪声收敛_33_33三件合格() {
        TalentRules.WeightCheck r = TalentRules.validateWeights(List.of(w("33.33"), w("33.33"), w("33.34")));
        assertTrue(r.ok());
        assertEquals(new BigDecimal("100.00"), r.sum());
    }

    @Test
    void validateWeights_空数组与null_不合格sum为0() {
        TalentRules.WeightCheck empty = TalentRules.validateWeights(List.of());
        assertFalse(empty.ok(), "无权重不等于合格");
        assertEquals(new BigDecimal("0.00"), empty.sum());
        TalentRules.WeightCheck nullItems = TalentRules.validateWeights(null);
        assertFalse(nullItems.ok());
        assertEquals(new BigDecimal("0.00"), nullItems.sum());
    }

    @Test
    void validateWeights_null权重按0参与_不传染合计() {
        // BigDecimal 域 null 等价前端 NaN/Infinity 守卫（num→0）
        TalentRules.WeightCheck r = TalentRules.validateWeights(List.of(w(null), w("100")));
        assertTrue(r.ok());
        assertEquals(new BigDecimal("100.00"), r.sum());
        assertFalse(TalentRules.validateWeights(List.of(w(null), w("90"))).ok());
    }

    // ===== weightedScore：Σ(score×weight)/100 不归一化 + round2 =====

    @Test
    void weightedScore_常规四项_80() {
        assertEquals(new BigDecimal("80.00"),
                TalentRules.weightedScore(List.of(s("90", "40"), s("80", "30"), s("70", "20"), s("60", "10"))));
    }

    @Test
    void weightedScore_权重合计非100_不归一化按实际权重产出() {
        // 100×50%=50，校验职责在 validateWeights，weightedScore 不掩盖漏配权重
        assertEquals(new BigDecimal("50.00"), TalentRules.weightedScore(List.of(s("100", "50"))));
    }

    @Test
    void weightedScore_空数组与null_0() {
        assertEquals(new BigDecimal("0.00"), TalentRules.weightedScore(List.of()));
        assertEquals(new BigDecimal("0.00"), TalentRules.weightedScore(null));
    }

    @Test
    void weightedScore_null得分或权重按0参与() {
        assertEquals(new BigDecimal("48.00"), TalentRules.weightedScore(List.of(s(null, "40"), s("80", "60"))));
        assertEquals(new BigDecimal("80.00"), TalentRules.weightedScore(List.of(s("90", null), s("80", "100"))));
    }

    @Test
    void weightedScore_小数结果收敛两位_61_30() {
        assertEquals(new BigDecimal("61.30"),
                TalentRules.weightedScore(List.of(s("57", "40"), s("61", "30"), s("66", "20"), s("70", "10"))));
    }

    // ===== gradeOf：阈值 90/80/70/60 含等号归高档 + 末档兜底 + 空 ratios =====

    @Test
    void gradeOf_阈值含等号归高档_下侧落下一档() {
        assertEquals("S", TalentRules.gradeOf(new BigDecimal("100"), RATIOS));
        assertEquals("S", TalentRules.gradeOf(new BigDecimal("90"), RATIOS));
        assertEquals("A", TalentRules.gradeOf(new BigDecimal("89.99"), RATIOS));
        assertEquals("A", TalentRules.gradeOf(new BigDecimal("80"), RATIOS));
        assertEquals("B", TalentRules.gradeOf(new BigDecimal("79.99"), RATIOS));
        assertEquals("B", TalentRules.gradeOf(new BigDecimal("70"), RATIOS));
        assertEquals("C", TalentRules.gradeOf(new BigDecimal("69.99"), RATIOS));
        assertEquals("C", TalentRules.gradeOf(new BigDecimal("60"), RATIOS));
        assertEquals("D", TalentRules.gradeOf(new BigDecimal("59.99"), RATIOS));
        assertEquals("D", TalentRules.gradeOf(new BigDecimal("0"), RATIOS));
    }

    @Test
    void gradeOf_null得分与负分_兜底末档() {
        assertEquals("D", TalentRules.gradeOf(null, RATIOS), "null 得分按 0→兜底档");
        assertEquals("D", TalentRules.gradeOf(new BigDecimal("-5"), RATIOS));
    }

    @Test
    void gradeOf_空ratios与null_返回空串不臆造等级() {
        assertEquals("", TalentRules.gradeOf(new BigDecimal("95"), List.of()));
        assertEquals("", TalentRules.gradeOf(new BigDecimal("95"), null));
    }

    @Test
    void gradeOf_等级序列随ratios_三档按序配对阈值末档兜底() {
        List<TalentRules.GradeRatio> three = List.of(
                new TalentRules.GradeRatio("A", new BigDecimal("30")),
                new TalentRules.GradeRatio("B", new BigDecimal("40")),
                new TalentRules.GradeRatio("C", new BigDecimal("30")));
        assertEquals("A", TalentRules.gradeOf(new BigDecimal("90"), three));
        assertEquals("B", TalentRules.gradeOf(new BigDecimal("80"), three));
        assertEquals("C", TalentRules.gradeOf(new BigDecimal("79.99"), three));
    }

    // ===== distributionCheck：over 严格 > + 未评/未知计基数不计 actual + expected round2 =====

    @Test
    void distributionCheck_恰好达标_全部over为false() {
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(
                List.of(g("S"), g("A"), g("A"), g("B"), g("B"), g("B"), g("B"), g("C"), g("C"), g("D")), RATIOS);
        assertEquals(5, rows.size());
        assertEquals(new TalentRules.DistributionRow("S", 1, new BigDecimal("1.00"), false), rows.get(0));
        assertEquals(new TalentRules.DistributionRow("A", 2, new BigDecimal("2.00"), false), rows.get(1));
        assertEquals(new TalentRules.DistributionRow("B", 4, new BigDecimal("4.00"), false), rows.get(2));
        assertEquals(new TalentRules.DistributionRow("C", 2, new BigDecimal("2.00"), false), rows.get(3));
        assertEquals(new TalentRules.DistributionRow("D", 1, new BigDecimal("1.00"), false), rows.get(4));
    }

    @Test
    void distributionCheck_超限一人即over_恰好达标不算超() {
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(
                List.of(g("S"), g("S"), g("A"), g("B"), g("B"), g("B"), g("B"), g("C"), g("C"), g("D")), RATIOS);
        assertEquals(new TalentRules.DistributionRow("S", 2, new BigDecimal("1.00"), true), rows.get(0));
        assertTrue(rows.subList(1, rows.size()).stream().noneMatch(TalentRules.DistributionRow::over));
    }

    @Test
    void distributionCheck_四十人S6_期望4实际6超限() {
        List<TalentRules.TaskGrade> tasks = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i += 1) {
            tasks.add(g(i < 6 ? "S" : "B"));
        }
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(tasks, RATIOS);
        assertEquals(new TalentRules.DistributionRow("S", 6, new BigDecimal("4.00"), true), rows.get(0));
    }

    @Test
    void distributionCheck_空任务集_actual与expected全0_over全false() {
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(List.of(), RATIOS);
        for (TalentRules.DistributionRow row : rows) {
            assertEquals(0, row.actual());
            assertEquals(new BigDecimal("0.00"), row.expected());
            assertFalse(row.over());
        }
    }

    @Test
    void distributionCheck_未评空串与未知等级_不计actual但计总人数基数() {
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(
                List.of(g(""), g(""), g("X"), g("S")), RATIOS);
        // 总基数 4，S expected=4×10%=0.40，actual=1 → over
        assertEquals(new TalentRules.DistributionRow("S", 1, new BigDecimal("0.40"), true), rows.get(0));
        assertEquals(1, rows.stream().mapToInt(TalentRules.DistributionRow::actual).sum(), "未评/未知不计任何 actual");
    }

    @Test
    void distributionCheck_null比例按0_expected为0_行序随ratios() {
        List<TalentRules.DistributionRow> rows = TalentRules.distributionCheck(
                List.of(g("S")), List.of(new TalentRules.GradeRatio("S", null)));
        assertEquals(new TalentRules.DistributionRow("S", 1, new BigDecimal("0.00"), true), rows.get(0));
    }

    // ===== funnelRates：零分母 null + 首阶段 null + 超 100 不钳 + 负钳 0 =====

    @Test
    void funnelRates_常规漏斗_首阶段null其余百分比() {
        List<TalentRules.FunnelRate> rows = TalentRules.funnelRates(
                List.of(stage("投递", 100), stage("面试", 50), stage("Offer", 10)));
        assertEquals(new TalentRules.FunnelRate("投递", 100, null), rows.get(0));
        assertEquals(new TalentRules.FunnelRate("面试", 50, new BigDecimal("50.00")), rows.get(1));
        assertEquals(new TalentRules.FunnelRate("Offer", 10, new BigDecimal("20.00")), rows.get(2));
    }

    @Test
    void funnelRates_单阶段仅首行null_空数组与null返回空() {
        assertEquals(List.of(new TalentRules.FunnelRate("投递", 7, null)),
                TalentRules.funnelRates(List.of(stage("投递", 7))));
        assertEquals(List.of(), TalentRules.funnelRates(List.of()));
        assertEquals(List.of(), TalentRules.funnelRates(null));
    }

    @Test
    void funnelRates_前阶段count为0_分母为零rate为null不臆造() {
        List<TalentRules.FunnelRate> rows = TalentRules.funnelRates(List.of(stage("投递", 0), stage("面试", 5)));
        assertNull(rows.get(0).rate());
        assertNull(rows.get(1).rate(), "前阶段 0 分母为零转化率无意义恒 null");
    }

    @Test
    void funnelRates_人数回升不钳位_可超100() {
        assertEquals(new BigDecimal("150.00"),
                TalentRules.funnelRates(List.of(stage("a", 10), stage("b", 15))).get(1).rate());
    }

    @Test
    void funnelRates_小数收敛两位_3到1为33_33() {
        assertEquals(new BigDecimal("33.33"),
                TalentRules.funnelRates(List.of(stage("a", 3), stage("b", 1))).get(1).rate());
    }

    @Test
    void funnelRates_nullcount按0_负数钳0_不传染rate() {
        List<TalentRules.FunnelRate> nullCount = TalentRules.funnelRates(List.of(stage("a", null), stage("b", 5)));
        assertEquals(0, nullCount.get(0).count());
        assertNull(nullCount.get(0).rate());
        assertNull(nullCount.get(1).rate(), "前阶段钳 0 后分母为零 rate null");
        assertEquals(0, TalentRules.funnelRates(List.of(stage("a", -3), stage("b", 5))).get(0).count());
    }

    // ===== creditsSum：仅 completed 计 credits =====

    @Test
    void creditsSum_四态混合_只累加completed() {
        assertEquals(new BigDecimal("2.00"), TalentRules.creditsSum(List.of(
                credit("completed", "2"), credit("enrolled", "5"),
                credit("attended", "3"), credit("cancelled", "4"))));
    }

    @Test
    void creditsSum_多条completed累加_空数组与null为0() {
        assertEquals(new BigDecimal("3.50"),
                TalentRules.creditsSum(List.of(credit("completed", "1"), credit("completed", "2.5"))));
        assertEquals(new BigDecimal("0.00"), TalentRules.creditsSum(List.of()));
        assertEquals(new BigDecimal("0.00"), TalentRules.creditsSum(null));
    }

    @Test
    void creditsSum_null学分按0_不传染合计() {
        assertEquals(new BigDecimal("3.00"),
                TalentRules.creditsSum(List.of(credit("completed", null), credit("completed", "3"))));
    }
}