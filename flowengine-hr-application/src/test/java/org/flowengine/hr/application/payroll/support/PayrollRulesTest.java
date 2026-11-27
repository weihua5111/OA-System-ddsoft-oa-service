package org.flowengine.hr.application.payroll.support;

import org.flowengine.hr.application.payroll.support.PayrollRules.CumulativeTax;
import org.flowengine.hr.application.payroll.support.PayrollRules.GrossItem;
import org.flowengine.hr.application.payroll.support.PayrollRules.MonthTax;
import org.flowengine.hr.application.payroll.support.PayrollRules.MonthTaxArgs;
import org.flowengine.hr.application.payroll.support.PayrollRules.SalaryLine;
import org.flowengine.hr.application.payroll.support.PayrollRules.SocialPersonal;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 20261117-chenweihua：B2-T3 薪酬纯规则单测（静态直调不 mock）。
 * 对拍真源：D:\dev\oa-web\src\views\hr\demo\logic-payroll.ts（round2 L12/cumulativeTax L35/monthTax L45/
 * socialBaseClamp L75/socialPersonal L83/calcGross L92/overtimePayFromMonthly L105，TAX_BRACKETS L23-31）。
 * 边界钉死：七级距阈值含等号（36000 落 3%、36000.01 落 10%，阈值两侧税额连续交叉验证）；
 * TC-PAY-05 预缴多于累计税钳 0 不退税；TC-PAY-06 中途入职按任职月数减除；
 * TC-PAY-03 U8/U9 基数上下限钳位与 null 按下限兜底；加班费不得再乘倍率（月报工时已含 P1 折算）。
 * 精度口径：BigDecimal HALF_UP 2 位（需求说明冻结）——1.005→1.01 与前端二进制容差（可能 1.00）的已知差异钉死。
 */
@Tag("dev")
class PayrollRulesTest {

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    /** 北京方案替身（seed-payroll.ts SS1 演示值：基数 6821~35283，个人养老 8%/医疗 2%/失业 0.5%/公积金 12%） */
    private HrSocialScheme beijingScheme() {
        HrSocialScheme scheme = new HrSocialScheme();
        scheme.setId(91L);
        scheme.setCity("北京");
        scheme.setYear(2026);
        scheme.setPensionUnit(bd("0.16"));
        scheme.setPensionPersonal(bd("0.08"));
        scheme.setMedicalUnit(bd("0.098"));
        scheme.setMedicalPersonal(bd("0.02"));
        scheme.setUnemploymentUnit(bd("0.005"));
        scheme.setUnemploymentPersonal(bd("0.005"));
        scheme.setInjuryUnit(bd("0.004"));
        scheme.setMaternityUnit(bd("0"));
        scheme.setHousingFundUnit(bd("0.12"));
        scheme.setHousingFundPersonal(bd("0.12"));
        scheme.setBaseMin(bd("6821"));
        scheme.setBaseMax(bd("35283"));
        return scheme;
    }

    // ===== round2（L12-14） =====

    @Test
    void round2_恰半分位_HALF_UP进位_简报冻结口径() {
        // 前端 Math.round(1.005*100)/100 受二进制表示可能落 1.00（L8-11 已知容差）；后端 HALF_UP 钉死 1.01
        assertEquals(bd("1.01"), PayrollRules.round2(bd("1.005")));
        assertEquals(bd("2.68"), PayrollRules.round2(bd("2.675")));
        assertEquals(bd("1.00"), PayrollRules.round2(bd("1.004")));
    }

    @Test
    void round2_null脏数据_归0不传染() {
        assertEquals(bd("0.00"), PayrollRules.round2(null));
    }

    @Test
    void round2_负数恰半分位_HALF_UP远离零_与前端MathRound差异钉死() {
        // JS Math.round(-100.5)=-100（向 +∞）→ -1.00；HALF_UP → -1.01（需求说明冻结口径，类注释已声明）
        assertEquals(bd("-1.01"), PayrollRules.round2(bd("-1.005")));
    }

    // ===== cumulativeTax（L35-39，七级距 L23-31 逐字） =====

    @Test
    void cumulativeTax_七级距阈值含等号_逐档税额() {
        assertEquals(bd("1080.00"), PayrollRules.cumulativeTax(bd("36000")).tax());
        assertEquals(bd("11880.00"), PayrollRules.cumulativeTax(bd("144000")).tax());
        assertEquals(bd("43080.00"), PayrollRules.cumulativeTax(bd("300000")).tax());
        assertEquals(bd("73080.00"), PayrollRules.cumulativeTax(bd("420000")).tax());
        assertEquals(bd("145080.00"), PayrollRules.cumulativeTax(bd("660000")).tax());
        assertEquals(bd("250080.00"), PayrollRules.cumulativeTax(bd("960000")).tax());
        assertEquals(bd("268080.00"), PayrollRules.cumulativeTax(bd("1000000")).tax());
    }

    @Test
    void cumulativeTax_阈值两侧_速算法数学连续交叉验证() {
        // 36000 落 3% 档、36000.01 落 10% 档，阈值处税额连续（前端 L33-34 注释口径）
        CumulativeTax at = PayrollRules.cumulativeTax(bd("36000"));
        CumulativeTax above = PayrollRules.cumulativeTax(bd("36000.01"));
        assertEquals(bd("0.03"), at.rate());
        assertEquals(bd("0.1"), above.rate());
        assertEquals(bd("2520"), above.quick());
        assertEquals(at.tax(), above.tax(), "阈值两侧税额相等（1080.00）");
        assertEquals(bd("250080.00"), PayrollRules.cumulativeTax(bd("960000.01")).tax());
        assertEquals(bd("0.45"), PayrollRules.cumulativeTax(bd("960000.01")).rate());
    }

    @Test
    void cumulativeTax_负数与null_钳0仍归3percent档留痕() {
        CumulativeTax negative = PayrollRules.cumulativeTax(bd("-5"));
        assertEquals(bd("0.03"), negative.rate());
        assertEquals(bd("0"), negative.quick());
        assertEquals(bd("0.00"), negative.tax());
        assertEquals(bd("0.00"), PayrollRules.cumulativeTax(null).tax());
    }

    // ===== monthTax（L45-71，累计预扣法） =====

    @Test
    void monthTax_中途入职_TC_PAY_06_按任职月数减除() {
        // 当年 3 月入职核算 3 月：累计收入 30000，任职月数 3 → 减除 15000，应税 15000 → 450
        MonthTax r = PayrollRules.monthTax(new MonthTaxArgs(bd("30000"), 3, bd("0"), bd("0"), bd("0")));
        assertEquals(bd("450.00"), r.tax());
        assertEquals(bd("30000.00"), r.process().cumulativeIncome());
        assertEquals(bd("15000.00"), r.process().cumulativeDeduction());
        assertEquals(bd("15000.00"), r.process().cumulativeTaxable());
        assertEquals(bd("0.03"), r.process().rate());
        assertEquals(bd("0"), r.process().quickDeduction());
        assertEquals(bd("450.00"), r.process().cumulativeTax());
        assertEquals(bd("0.00"), r.process().prepaid());
    }

    @Test
    void monthTax_预缴多于累计税_TC_PAY_05_钳0不退税只结转() {
        // 累计税 150，已预缴 1000 → 本期 0（不退税），process 留痕累计税与预缴原值
        MonthTax r = PayrollRules.monthTax(new MonthTaxArgs(bd("10000"), 1, bd("0"), bd("0"), bd("1000")));
        assertEquals(bd("0.00"), r.tax());
        assertEquals(bd("150.00"), r.process().cumulativeTax());
        assertEquals(bd("1000.00"), r.process().prepaid());
    }

    @Test
    void monthTax_三险一金与专项附加_进累计减除() {
        // 收入 100000，任职 10 月，社保公积金 22500，专项附加 20000 → 减除 92500，应税 7500 → 225
        MonthTax r = PayrollRules.monthTax(new MonthTaxArgs(bd("100000"), 10, bd("22500"), bd("20000"), bd("0")));
        assertEquals(bd("92500.00"), r.process().cumulativeDeduction());
        assertEquals(bd("7500.00"), r.process().cumulativeTaxable());
        assertEquals(bd("225.00"), r.tax());
    }

    @Test
    void monthTax_本期等于累计税减已预缴() {
        // 累计应税 36000 → 累计税 1080，已预缴 600 → 本期 480
        MonthTax r = PayrollRules.monthTax(new MonthTaxArgs(bd("41000"), 1, bd("0"), bd("0"), bd("600")));
        assertEquals(bd("36000.00"), r.process().cumulativeTaxable());
        assertEquals(bd("480.00"), r.tax());
    }

    @Test
    void monthTax_null入参_按0参与不产生税额() {
        MonthTax r = PayrollRules.monthTax(new MonthTaxArgs(null, 0, null, null, null));
        assertEquals(bd("0.00"), r.tax());
        assertEquals(bd("0.00"), r.process().cumulativeIncome());
        assertEquals(bd("0.00"), r.process().cumulativeDeduction());
    }

    // ===== socialBaseClamp（L75-78，TC-PAY-03） =====

    @Test
    void socialBaseClamp_U8低于下限_按下限钳位() {
        assertEquals(bd("6821"), PayrollRules.socialBaseClamp(bd("5000"), beijingScheme()));
    }

    @Test
    void socialBaseClamp_U9高于上限_按上限钳位() {
        assertEquals(bd("35283"), PayrollRules.socialBaseClamp(bd("40000"), beijingScheme()));
    }

    @Test
    void socialBaseClamp_区间内与恰边界_原值() {
        assertEquals(bd("10000"), PayrollRules.socialBaseClamp(bd("10000"), beijingScheme()));
        assertEquals(bd("6821"), PayrollRules.socialBaseClamp(bd("6821"), beijingScheme()));
        assertEquals(bd("35283"), PayrollRules.socialBaseClamp(bd("35283"), beijingScheme()));
    }

    @Test
    void socialBaseClamp_null基数_按下限兜底_缺基数按最低标准参保() {
        assertEquals(bd("6821"), PayrollRules.socialBaseClamp(null, beijingScheme()));
    }

    // ===== socialPersonal（L83-89，只取 personal） =====

    @Test
    void socialPersonal_三险与公积金分列_unit不进个人扣款() {
        SocialPersonal p = PayrollRules.socialPersonal(bd("10000"), beijingScheme());
        // 10000×(0.08+0.02+0.005)=1050；公积金 10000×0.12=1200
        assertEquals(bd("1050.00"), p.social());
        assertEquals(bd("1200.00"), p.housingFund());
    }

    @Test
    void socialPersonal_null基数_按0计缴() {
        SocialPersonal p = PayrollRules.socialPersonal(null, beijingScheme());
        assertEquals(bd("0.00"), p.social());
        assertEquals(bd("0.00"), p.housingFund());
    }

    // ===== calcGross（L92-94） =====

    @Test
    void calcGross_增项加减项减_整体round2防单项舍入累积() {
        // 0.005+0.005 整体舍入 0.01；若逐项先舍入会得 0.02（前端「逐项 num 守卫后整体 round2」口径）
        BigDecimal gross = PayrollRules.calcGross(List.of(
                new GrossItem("基本工资", bd("0.005"), "earning"),
                new GrossItem("津贴", bd("0.005"), "earning")));
        assertEquals(bd("0.01"), gross);
    }

    @Test
    void calcGross_混合增减与null金额守卫() {
        BigDecimal gross = PayrollRules.calcGross(List.of(
                new GrossItem("基本工资", bd("8000"), "earning"),
                new GrossItem("绩效工资", bd("1000"), "earning"),
                new GrossItem("社保扣款", null, "deduction"),
                new GrossItem("个税扣款", bd("500"), "deduction")));
        assertEquals(bd("8500.00"), gross);
    }

    @Test
    void calcGross_空表与null表_归0() {
        assertEquals(bd("0.00"), PayrollRules.calcGross(List.of()));
        assertEquals(bd("0.00"), PayrollRules.calcGross(null));
    }

    // ===== overtimePayFromMonthly（L105-112，21.75/8） =====

    @Test
    void overtimePay_月报工时已含倍率_不得再乘倍率() {
        // 10h×8000/21.75/8=459.77（若误乘 1.5 会得 689.66——重复计薪回归门）
        BigDecimal pay = PayrollRules.overtimePayFromMonthly(bd("10"), List.of(
                new SalaryLine("基本工资", bd("8000")),
                new SalaryLine("岗位工资", bd("2000"))));
        assertEquals(bd("459.77"), pay);
    }

    @Test
    void overtimePay_缺基本工资行_返回0不臆造基数() {
        assertEquals(bd("0.00"), PayrollRules.overtimePayFromMonthly(bd("10"), List.of(
                new SalaryLine("岗位工资", bd("2000")))));
        assertEquals(bd("0.00"), PayrollRules.overtimePayFromMonthly(bd("10"), null));
    }

    @Test
    void overtimePay_负工时与null_钳0() {
        assertEquals(bd("0.00"), PayrollRules.overtimePayFromMonthly(bd("-3"), List.of(
                new SalaryLine("基本工资", bd("8000")))));
        assertEquals(bd("0.00"), PayrollRules.overtimePayFromMonthly(null, List.of(
                new SalaryLine("基本工资", bd("8000")))));
    }

    // ===== 20261117-chenweihua B2-T6 缺口补齐（对照 logic-payroll.ts 全函数核查） =====
    // 已覆盖不重复：socialBaseClamp null→baseMin/上下限恰等边界、overtimePay 缺「基本工资」行归0/21.75/8 口径。
    // 实际缺口：calcGross null/未知 kind（前端三元「非 earning 一律减」）、socialPersonal 比率 null 守卫
    // （Java 新增防部分构造实体 NPE）、overtimePay「基本工资」行金额 null（num(base) 守卫）。

    @Test
    void calcGross_null与未知kind_一律按扣项减_前端三元口径() {
        // logic-payroll.ts L93：it.kind === 'earning' ? +num : -num——kind null/脏值不得漏算或炸批
        BigDecimal gross = PayrollRules.calcGross(List.of(
                new GrossItem("基本工资", bd("1000"), "earning"),
                new GrossItem("脏数据扣项", bd("300"), null),
                new GrossItem("未知类型扣项", bd("200"), "bonus")));
        assertEquals(bd("500.00"), gross);
    }

    @Test
    void socialPersonal_比率null_按0参与防NPE() {
        // DB 比率列 NOT NULL DEFAULT 0；部分构造实体（历史脏数据/测试替身）null 比率按 0 计缴不炸整批 run
        HrSocialScheme partial = beijingScheme();
        partial.setPensionPersonal(null);
        partial.setHousingFundPersonal(null);
        SocialPersonal p = PayrollRules.socialPersonal(bd("10000"), partial);
        // 10000×(0.02+0.005)=250（养老 null 按 0）；公积金 null 按 0
        assertEquals(bd("250.00"), p.social());
        assertEquals(bd("0.00"), p.housingFund());
    }

    @Test
    void overtimePay_基本工资行金额null_归0不臆造基数() {
        // logic-payroll.ts L109 num(...?? 0)：命中行但金额脏数据缺数，时薪基数归 0 不 NPE
        assertEquals(bd("0.00"), PayrollRules.overtimePayFromMonthly(bd("10"), List.of(
                new SalaryLine("基本工资", null),
                new SalaryLine("岗位工资", bd("2000")))));
    }
}
