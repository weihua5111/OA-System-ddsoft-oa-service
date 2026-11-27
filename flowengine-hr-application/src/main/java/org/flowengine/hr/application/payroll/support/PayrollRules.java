package org.flowengine.hr.application.payroll.support;

import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 薪酬纯规则层（静态无状态，禁引仓储/store/Spring 依赖；实体入参仅消费字段不触库）。
 * 20261117-chenweihua：逐字移植前端语义真源——
 * D:\dev\oa-web\src\views\hr\demo\logic-payroll.ts（round2/cumulativeTax/monthTax/socialBaseClamp/
 * socialPersonal/calcGross/overtimePayFromMonthly + TAX_BRACKETS 七级距与月计薪常量）。
 *
 * <p>口径：个税按累计预扣法（国家税务总局公告 2018 年第 61 号），月度减除费用 5000×累计任职月数；
 * 社保比例为 0-1 小数（DTO 冻结口径）；金额一律 round2 到分。
 *
 * <p>精度口径（需求说明冻结）：前端 number（IEEE754）改 BigDecimal，round2 = setScale(2, HALF_UP)。
 * 前端 Math.round(n*100)/100 半值向 +∞ 取整，负数恰半分位（如 -1.005）与 HALF_UP（-1.01）有 1 分差，
 * 前端注释（L8-11）已声明二进制表示容差；薪酬金额非负场景两者恒等，负值仅 calcGross 扣项中间量可能出现，
 * 以需求说明 HALF_UP 为准。非有限数守卫（NaN/±Infinity→0）在 BigDecimal 域等价为 null→0（num/round2）。
 */
public final class PayrollRules {

    private PayrollRules() {
    }

    /** 月度减除费用 5000 元/月（logic-payroll.ts L41-44 monthTax 注释口径） */
    private static final BigDecimal MONTHLY_DEDUCTION = new BigDecimal("5000");
    /** 月计薪天数 21.75=(365−104)/12（劳社部发〔2008〕3 号，logic-payroll.ts L96-97） */
    private static final BigDecimal PAY_DAYS_PER_MONTH = new BigDecimal("21.75");
    /** 日工时 8（logic-payroll.ts L98） */
    private static final BigDecimal HOURS_PER_DAY = new BigDecimal("8");
    /** 加班费中间除法精度（10 位 HALF_UP 吸收截断噪声，终值仍 round2 到分，与前端 double 量级容差等价） */
    private static final int CALC_SCALE = 10;
    /** 两位小数零（钳 0 出参保持 scale 2，防 max(ZERO) 落 scale 0 的「0」与「0.00」分叉） */
    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    /** 增项（契约 HrSalaryItem.kind union，logic-payroll.ts L92） */
    public static final String KIND_EARNING = "earning";
    /** 扣项（契约 HrSalaryItem.kind union，logic-payroll.ts L92） */
    public static final String KIND_DEDUCTION = "deduction";
    /** 加班费时薪基数行名（logic-payroll.ts L109：取「基本工资」行，缺行返回 0 不臆造基数） */
    public static final String BASE_SALARY_ITEM_NAME = "基本工资";

    // ===== 结果载体（前端返回对象字面量的 Java 投影，不可变） =====

    /**
     * 年度累计预扣七级距行（logic-payroll.ts L23-31 TAX_BRACKETS）。
     * upTo 为累计应纳税所得额上限（含等号归本档）；null 哨兵 = 前端 Number.POSITIVE_INFINITY（第七级无上限）。
     */
    public record TaxBracket(BigDecimal upTo, BigDecimal rate, BigDecimal quick) {
    }

    /**
     * 年度累计预扣七级距（logic-payroll.ts L23-31 逐字：阈值 36000/144000/300000/420000/660000/960000/∞，
     * 税率 0.03/0.1/0.2/0.25/0.3/0.35/0.45，速算扣除 0/2520/16920/31920/52920/85920/181920，年表口径）。
     */
    public static final List<TaxBracket> TAX_BRACKETS = List.of(
            new TaxBracket(new BigDecimal("36000"), new BigDecimal("0.03"), new BigDecimal("0")),
            new TaxBracket(new BigDecimal("144000"), new BigDecimal("0.1"), new BigDecimal("2520")),
            new TaxBracket(new BigDecimal("300000"), new BigDecimal("0.2"), new BigDecimal("16920")),
            new TaxBracket(new BigDecimal("420000"), new BigDecimal("0.25"), new BigDecimal("31920")),
            new TaxBracket(new BigDecimal("660000"), new BigDecimal("0.3"), new BigDecimal("52920")),
            new TaxBracket(new BigDecimal("960000"), new BigDecimal("0.35"), new BigDecimal("85920")),
            new TaxBracket(null, new BigDecimal("0.45"), new BigDecimal("181920"))
    );

    /** cumulativeTax 返回 {rate, quick, tax}（logic-payroll.ts L35） */
    public record CumulativeTax(BigDecimal rate, BigDecimal quick, BigDecimal tax) {
    }

    /**
     * 计税过程七字段（logic-payroll.ts L61-68 process，与 HrPayrollDetail.taxProcess 逐字对齐：
     * cumulativeIncome/cumulativeDeduction/cumulativeTaxable/rate/quickDeduction/cumulativeTax/prepaid）。
     */
    public record TaxProcess(BigDecimal cumulativeIncome, BigDecimal cumulativeDeduction,
                             BigDecimal cumulativeTaxable, BigDecimal rate, BigDecimal quickDeduction,
                             BigDecimal cumulativeTax, BigDecimal prepaid) {
    }

    /** monthTax 入参对象（logic-payroll.ts L45-51 args 冻结签名；cumulativeMonths 任职月数恒整，int 承载） */
    public record MonthTaxArgs(BigDecimal cumulativeIncome, int cumulativeMonths,
                               BigDecimal cumulativeSocial, BigDecimal cumulativeSpecial, BigDecimal prepaid) {
    }

    /** monthTax 返回 {tax, process}（logic-payroll.ts L51） */
    public record MonthTax(BigDecimal tax, TaxProcess process) {
    }

    /** socialPersonal 返回 {social, housingFund}（logic-payroll.ts L83，三险与公积金分列） */
    public record SocialPersonal(BigDecimal social, BigDecimal housingFund) {
    }

    /** calcGross 行项目（logic-payroll.ts L92 items：{name, amount, kind}） */
    public record GrossItem(String name, BigDecimal amount, String kind) {
    }

    /** overtimePayFromMonthly 行项目（logic-payroll.ts L107 items：{name, amount}，定薪版本解析出的结构行） */
    public record SalaryLine(String name, BigDecimal amount) {
    }

    // ===== 纯规则 7 函数 =====

    /**
     * 两位小数四舍五入到分（logic-payroll.ts L12-14 round2）。
     * 前端非有限数守卫为 0（脏数据不得以 NaN 传染下游明细）；BigDecimal 域 null 等价为脏数据缺数，归 0.00。
     * HALF_UP 2 位为需求说明冻结精度口径（前端 Math.round 半值向 +∞，负数恰半分位差异见类注释）。
     */
    public static BigDecimal round2(BigDecimal n) {
        return num(n).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 非有限入参统一按 0 参与运算（logic-payroll.ts L18-20 num：Number.isFinite 同时拦 NaN/±Infinity，
     * 缺数不产生税额/扣款，单人脏数据不应中断整批 run）；BigDecimal 域 null 等价拦截。
     */
    private static BigDecimal num(BigDecimal n) {
        return n == null ? BigDecimal.ZERO : n;
    }

    /**
     * 累计预扣税额（logic-payroll.ts L35-39 cumulativeTax）：≤0 钳 0 后仍归 3% 档留痕
     * （rate/quick 供 taxProcess 展示），与种子明细同口径；阈值含等号（36000 落 3% 档、36000.01 落 10%），
     * 速算法在阈值处数学连续。tax = round2(累计应纳税所得额×税率−速算扣除)。
     */
    public static CumulativeTax cumulativeTax(BigDecimal cumulativeTaxable) {
        BigDecimal taxable = num(cumulativeTaxable).max(BigDecimal.ZERO);
        TaxBracket bracket = TAX_BRACKETS.stream()
                .filter(b -> b.upTo() == null || taxable.compareTo(b.upTo()) <= 0)
                .findFirst()
                .orElseThrow();
        BigDecimal tax = round2(taxable.multiply(bracket.rate()).subtract(bracket.quick()));
        return new CumulativeTax(bracket.rate(), bracket.quick(), tax);
    }

    /**
     * 累计预扣月度口径（logic-payroll.ts L45-71 monthTax）——累计应纳税所得额=累计收入−5000×累计任职月数
     * −累计三险一金个人（含公积金，socialPersonal 两返回之和）−累计专项附加；本期=累计税−已预缴，
     * 钳 0 不退税（TC-PAY-05：预缴多于累计税只结转不退回，年度汇算再清）。
     * cumulativeMonths 是任职月数而非日历月数（TC-PAY-06 中途入职），由调用方（T5 核算）按入职月投影计算，
     * 本层只消费。process 七字段与 HrPayrollDetail.taxProcess 逐字对齐。
     */
    public static MonthTax monthTax(MonthTaxArgs args) {
        BigDecimal cumulativeIncome = round2(args.cumulativeIncome());
        BigDecimal cumulativeDeduction = round2(
                MONTHLY_DEDUCTION.multiply(BigDecimal.valueOf(args.cumulativeMonths()))
                        .add(num(args.cumulativeSocial()))
                        .add(num(args.cumulativeSpecial())));
        BigDecimal cumulativeTaxable = round2(cumulativeIncome.subtract(cumulativeDeduction)).max(ZERO_2);
        CumulativeTax cumulative = cumulativeTax(cumulativeTaxable);
        BigDecimal prepaid = round2(args.prepaid());
        BigDecimal tax = round2(cumulative.tax().subtract(prepaid)).max(ZERO_2);
        TaxProcess process = new TaxProcess(cumulativeIncome, cumulativeDeduction, cumulativeTaxable,
                cumulative.rate(), cumulative.quick(), cumulative.tax(), prepaid);
        return new MonthTax(tax, process);
    }

    /**
     * 参保基数钳位（logic-payroll.ts L75-78 socialBaseClamp，TC-PAY-03）：按方案年度上下限钳位；
     * 前端 NaN 基数按下限兜底（缺基数按最低标准参保比按 0 漏缴更接近真实经办口径），BigDecimal 域 null 等价。
     */
    public static BigDecimal socialBaseClamp(BigDecimal base, HrSocialScheme scheme) {
        if (base == null) {
            return scheme.getBaseMin();
        }
        return base.max(scheme.getBaseMin()).min(scheme.getBaseMax());
    }

    /**
     * 个人社保+公积金（logic-payroll.ts L83-89 socialPersonal）：只取 personal 比例
     * （unit 是单位缴纳不进个人扣款）；三险与公积金分开返回，因明细 DTO socialPersonal/housingFundPersonal 分列。
     * 入参 base 应已过 socialBaseClamp（钳位职责分离），本函数不再重复钳位以免掩盖调用方漏钳。
     * DB 比率列 NOT NULL DEFAULT 0，null 守卫按 0 参与（防部分构造实体 NPE，不改判定口径）。
     */
    public static SocialPersonal socialPersonal(BigDecimal base, HrSocialScheme scheme) {
        BigDecimal b = num(base);
        BigDecimal social = round2(b.multiply(
                num(scheme.getPensionPersonal()).add(num(scheme.getMedicalPersonal())).add(num(scheme.getUnemploymentPersonal()))));
        BigDecimal housingFund = round2(b.multiply(num(scheme.getHousingFundPersonal())));
        return new SocialPersonal(social, housingFund);
    }

    /**
     * 应发合计（logic-payroll.ts L92-94 calcGross）：earning 加、deduction 减；
     * 逐项 num 守卫后整体 round2，避免单项舍入误差累积。kind 非 earning 一律按扣项减（前端三元同口径）。
     */
    public static BigDecimal calcGross(List<GrossItem> items) {
        BigDecimal sum = BigDecimal.ZERO;
        if (items != null) {
            for (GrossItem it : items) {
                sum = KIND_EARNING.equals(it.kind()) ? sum.add(num(it.amount())) : sum.subtract(num(it.amount()));
            }
        }
        return round2(sum);
    }

    /**
     * 月报加班费（logic-payroll.ts L105-112 overtimePayFromMonthly）：加班费=月报 overtimeHours×基本工资/21.75/8。
     * 月报 overtimeHours 已是含倍率的计薪工时（P1 overtimeConvert 折算：工作日 1.5/休息日 2/法定 3，
     * attendance-effects 按 payHours 回填），此处不得再乘倍率否则重复计薪——种子公式串「×加班倍率」描述的是
     * 含 P1 折算的全链口径。items 须为按定薪版本解析出金额的结构行项目（结构默认 amount=0 不可作时薪基数），
     * 取「基本工资」行；缺该行返回 0 不臆造基数（无定薪阻断是 T5 流水线职责）。
     * 前端入参 monthly 仅消费 overtimeHours 一字段，抬升为 BigDecimal 入参（避免跨子域实体依赖，判定逻辑逐字不变）。
     */
    public static BigDecimal overtimePayFromMonthly(BigDecimal overtimeHours, List<SalaryLine> items) {
        BigDecimal base = BigDecimal.ZERO;
        if (items != null) {
            for (SalaryLine it : items) {
                if (BASE_SALARY_ITEM_NAME.equals(it.name())) {
                    base = num(it.amount());
                    break;
                }
            }
        }
        BigDecimal hours = num(overtimeHours).max(BigDecimal.ZERO);
        return round2(hours.multiply(base)
                .divide(PAY_DAYS_PER_MONTH, CALC_SCALE, RoundingMode.HALF_UP)
                .divide(HOURS_PER_DAY, CALC_SCALE, RoundingMode.HALF_UP));
    }
}
