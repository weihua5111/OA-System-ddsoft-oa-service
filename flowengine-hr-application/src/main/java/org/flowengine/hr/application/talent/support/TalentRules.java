package org.flowengine.hr.application.talent.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 招聘绩效培训纯规则层（静态无状态，禁引仓储/store/Spring 依赖；入参仅消费字段不触库）。
 * 20261117-chenweihua：逐字移植前端语义真源——
 * D:\dev\oa-web\src\views\hr\demo\logic-talent.ts（num/round2/validateWeights/weightedScore/
 * gradeOf/distributionCheck/funnelRates/creditsSum 六函数 + 两守卫）。
 *
 * <p>口径：权重/比例/得分均为百分数 0~100（40 表示 40%）；权重合计校验容差 0.01 含等号且以 raw
 * 合计判定（先 round2 再判会放宽 >2 位小数的越界合计，前端 T2 审查 Minor-1）；等级阈值 90/80/70/60
 * 含等号归高档；强制分布为人数口径；漏斗转化率分母为零恒 null 不臆造 0%/100%；学分只计 completed。
 *
 * <p>精度口径（需求说明冻结，照 B2 PayrollRules 先例）：前端 number（IEEE754）改 BigDecimal，
 * round2 = setScale(2, HALF_UP)。前端 Math.round(n*100)/100 半值向 +∞ 取整，负数恰半分位与 HALF_UP
 * 有 1 分差；本域权重/得分/人数/学分均非负，两者恒等。非有限数守卫（NaN/±Infinity→0）在 BigDecimal
 * 域等价为 null→0（num/round2）。validateWeights 前端容差 0.01+1e-9 的 1e-9 仅为吸收 IEEE754 噪声
 * （|99.99-100|=0.010000000000005116），BigDecimal 精确算术下 |99.99-100|=0.01 恰含等号，
 * 无需也不得加 1e-9（加了会放宽真实越界值），业务容差口径不变。
 */
public final class TalentRules {

    private TalentRules() {
    }

    /** 百分比基数 100（权重合计/加权分母/比例分母/转化率分子共用） */
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** 权重合计容差 0.01 含等号（logic-talent.ts L18-23，99.99/100.01 均合格） */
    private static final BigDecimal WEIGHT_TOLERANCE = new BigDecimal("0.01");
    /** 中间除法精度（10 位 HALF_UP 吸收截断噪声，终值仍 round2，照 B2 CALC_SCALE 口径） */
    private static final int CALC_SCALE = 10;
    /** 等级分数线 90/80/70/60 含等号归高档（logic-talent.ts L43 thresholds 逐字） */
    private static final BigDecimal[] GRADE_THRESHOLDS = {
            new BigDecimal("90"), new BigDecimal("80"), new BigDecimal("70"), new BigDecimal("60")
    };
    /** 学分合计只计 completed 报名（logic-talent.ts L84 status 门逐字） */
    private static final String STATUS_COMPLETED = "completed";
    /**
     * grade→绩效系数映射（talent-effects.ts L172 PERF_COEFFICIENTS 逐字，冻结口径）：
     * S1.2/A1.1/B1.0/C0.9/D0.8；方案等级集可扩展，未知等级兜底 1.0
     * （不奖不罚，暴露配置缺口而非臆造系数）。
     */
    private static final Map<String, BigDecimal> PERF_COEFFICIENTS = Map.of(
            "S", new BigDecimal("1.2"),
            "A", new BigDecimal("1.1"),
            "B", BigDecimal.ONE,
            "C", new BigDecimal("0.9"),
            "D", new BigDecimal("0.8"));

    // ===== 结果/入参载体（前端对象字面量的 Java 投影，不可变） =====

    /** validateWeights 行项目（logic-talent.ts L24 items：{weight}） */
    public record WeightItem(BigDecimal weight) {
    }

    /** validateWeights 返回 {ok, sum}（logic-talent.ts L24；sum 仅展示口径 round2） */
    public record WeightCheck(boolean ok, BigDecimal sum) {
    }

    /** weightedScore 行项目（logic-talent.ts L32 items：{score, weight}） */
    public record ScoreItem(BigDecimal score, BigDecimal weight) {
    }

    /** 等级强制分布比例行（契约 HrPerfPlan.gradeRatios：{grade, ratio}，talent.ts L81） */
    public record GradeRatio(String grade, BigDecimal ratio) {
    }

    /** distributionCheck 任务行（logic-talent.ts L56 tasks：{grade}，未评 grade 空串） */
    public record TaskGrade(String grade) {
    }

    /** distributionCheck 返回行（logic-talent.ts L58：{grade, actual, expected, over}，人数口径） */
    public record DistributionRow(String grade, int actual, BigDecimal expected, boolean over) {
    }

    /** funnelRates 阶段行（logic-talent.ts L71 stages：{name, count}，人数恒整 int 承载） */
    public record FunnelStage(String name, Integer count) {
    }

    /** funnelRates 返回行（logic-talent.ts L72：{name, count, rate}，rate 首阶段/零分母恒 null） */
    public record FunnelRate(String name, int count, BigDecimal rate) {
    }

    /** creditsSum 报名行（logic-talent.ts L83 Pick&lt;HrTrainingEnrollment, 'status'|'credits'&gt;） */
    public record EnrollmentCredit(String status, BigDecimal credits) {
    }

    // ===== 守卫 2 函数 =====

    /**
     * 非有限入参统一按 0 参与运算（logic-talent.ts L6-10 num：Number.isFinite 同时拦 NaN/±Infinity，
     * 单人脏数据不得以 NaN 传染整批统计，也不中断演示层批量核算）；BigDecimal 域 null 等价拦截。
     */
    private static BigDecimal num(BigDecimal n) {
        return n == null ? BigDecimal.ZERO : n;
    }

    /**
     * 分数/人数/学分统一收敛两位小数（logic-talent.ts L12-16 round2：IEEE754 下 0.1+0.2 噪声
     * 须收敛到可预期精度）；非有限数守卫为 0，BigDecimal 域 null 归 0.00。
     * HALF_UP 2 位为需求说明冻结精度口径（照 B2 round2，非负域与前端 Math.round 恒等）。
     */
    public static BigDecimal round2(BigDecimal n) {
        return num(n).setScale(2, RoundingMode.HALF_UP);
    }

    // ===== 纯规则 6 函数 =====

    /**
     * 权重合计校验（logic-talent.ts L18-27 validateWeights）——百分比口径合计须为 100，
     * 容差 0.01 含等号（99.99/100.01 均合格）。容差判定必须以 raw 合计：先 round2 再判会把
     * >2 位小数的越界合计放宽（50.007+50.007=100.014 收敛成 100.01 误判合格，前端 T2 审查 Minor-1）；
     * sum 仅展示口径 round2 收敛求和噪声（33.33+33.33+33.34）。空数组 sum=0 不合格：无权重不等于合格。
     * 前端 +1e-9 仅吸收 IEEE754 噪声，BigDecimal 精确算术无需（见类注释），判定口径不变。
     */
    public static WeightCheck validateWeights(List<WeightItem> items) {
        BigDecimal raw = BigDecimal.ZERO;
        if (items != null) {
            for (WeightItem it : items) {
                raw = raw.add(num(it.weight()));
            }
        }
        boolean ok = raw.subtract(HUNDRED).abs().compareTo(WEIGHT_TOLERANCE) <= 0;
        return new WeightCheck(ok, round2(raw));
    }

    /**
     * 加权得分（logic-talent.ts L29-34 weightedScore）=Σ(score×weight)/100，weight 为百分比口径
     * （40 表示 40%）。不做归一化：权重合计≠100 时按实际权重产出（合计校验职责在 validateWeights，
     * 调用方先校验），避免掩盖漏配权重。结果 round2；逐项 num 守卫后整体 round2，避免单项舍入累积。
     */
    public static BigDecimal weightedScore(List<ScoreItem> items) {
        BigDecimal sum = BigDecimal.ZERO;
        if (items != null) {
            for (ScoreItem it : items) {
                // /100 为十进制精确除法（小数点移位），无截断噪声，与前端 double 除法数学恒等
                sum = sum.add(num(it.score()).multiply(num(it.weight())).divide(HUNDRED));
            }
        }
        return round2(sum);
    }

    /**
     * 分数→等级映射（logic-talent.ts L36-49 gradeOf）——阈值 90/80/70/60 含等号归高档，
     * 按序配对 ratios 的等级序列，末档兜底：种子 gradeRatios 序 S/A/B/C/D 即 S≥90/A≥80/B≥70/C≥60/D&lt;60，
     * 与 seed-talent gradeOfScore 完全一致。ratios 只取等级名与顺序，ratio 数值不参与分数线
     * （强制分布比例是人数口径，见 distributionCheck）。NaN 得分按 0→兜底档（null 等价）；
     * ratios 为空返回空串，不臆造等级。
     */
    public static String gradeOf(BigDecimal score, List<GradeRatio> ratios) {
        if (ratios == null || ratios.isEmpty()) {
            return "";
        }
        BigDecimal s = num(score);
        for (int i = 0; i < ratios.size() - 1 && i < GRADE_THRESHOLDS.length; i += 1) {
            if (s.compareTo(GRADE_THRESHOLDS[i]) >= 0) {
                return ratios.get(i).grade();
            }
        }
        return ratios.get(ratios.size() - 1).grade();
    }

    /**
     * 强制分布对照（logic-talent.ts L51-65 distributionCheck）——actual/expected 均为人数口径：
     * actual=该等级任务数，expected=总任务数×ratio/100（round2），over=actual&gt;expected（恰好达标不算超）。
     * 未评级（grade 空串）与未知等级不计入任何 actual，但计入总人数基数——校准期未评任务也占编制，
     * 按全量基数对照才能暴露「评完即超」的风险。输出行序与 ratios 一致。
     */
    public static List<DistributionRow> distributionCheck(List<TaskGrade> tasks, List<GradeRatio> ratios) {
        int total = tasks == null ? 0 : tasks.size();
        List<DistributionRow> rows = new ArrayList<>();
        if (ratios == null) {
            return rows;
        }
        for (GradeRatio r : ratios) {
            int actual = 0;
            if (tasks != null) {
                for (TaskGrade t : tasks) {
                    if (Objects.equals(t.grade(), r.grade())) {
                        actual += 1;
                    }
                }
            }
            BigDecimal expected = round2(BigDecimal.valueOf(total).multiply(num(r.ratio())).divide(HUNDRED));
            rows.add(new DistributionRow(r.grade(), actual, expected, BigDecimal.valueOf(actual).compareTo(expected) > 0));
        }
        return rows;
    }

    /**
     * 招聘漏斗相邻阶段转化率（logic-talent.ts L67-79 funnelRates）——rate=当前/前一阶段×100
     * （百分比，round2），首阶段无前项恒 null；前阶段 count≤0 时分母为零转化率无意义，同样 null
     * （而非臆造 0%/100%）。count 经 num 守卫且负数钳 0；人数回升 rate 可超 100，不钳位——
     * 暴露数据异常而非掩盖。中间除法 10 位 HALF_UP 吸收截断噪声（终值 round2，照 B2 口径）。
     */
    public static List<FunnelRate> funnelRates(List<FunnelStage> stages) {
        List<FunnelRate> rows = new ArrayList<>();
        if (stages == null || stages.isEmpty()) {
            return rows;
        }
        int[] counts = new int[stages.size()];
        for (int i = 0; i < stages.size(); i += 1) {
            Integer c = stages.get(i).count();
            counts[i] = c == null ? 0 : Math.max(0, c);
        }
        for (int i = 0; i < stages.size(); i += 1) {
            BigDecimal rate = null;
            if (i > 0 && counts[i - 1] > 0) {
                rate = round2(BigDecimal.valueOf(counts[i]).multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(counts[i - 1]), CALC_SCALE, RoundingMode.HALF_UP));
            }
            rows.add(new FunnelRate(stages.get(i).name(), counts[i], rate));
        }
        return rows;
    }

    /**
     * 等级→绩效系数单一出口（talent-effects.ts L175 perfCoefficientOf 逐字，P3-T9 审查 I2 口径）：
     * 校准系数列/确认联动按任务行自身 grade 经此求值，不读员工投影（投影只存最新确认周期，
     * 历史周期行读投影会串读新周期系数）。未知等级（含 null/空串）兜底 1.0。
     * B2 挂点：本系数供薪酬域调薪参考（绩效工资=绩效基数×系数），确认联动建议行
     * sourceDoc='绩效建议' 已被 HrSalaries.latestSalary 排除口径（建议非定薪真源）。
     */
    public static BigDecimal perfCoefficientOf(String grade) {
        // Map.of 不可变映射 get(null) 抛 NPE，null 等级先拦兜底 1.0（前端 undefined 键同口径）
        return grade == null ? BigDecimal.ONE : PERF_COEFFICIENTS.getOrDefault(grade, BigDecimal.ONE);
    }

    /**
     * 学分合计（logic-talent.ts L81-85 creditsSum）只计 completed 报名——enrolled/attended/cancelled
     * 即便携带 credits 也不计入（种子非完成态学分恒 0，但规则层不依赖种子自洽，按状态门自行把关）。
     * 逐项 num 守卫后整体 round2。
     */
    public static BigDecimal creditsSum(List<EnrollmentCredit> enrollments) {
        BigDecimal sum = BigDecimal.ZERO;
        if (enrollments != null) {
            for (EnrollmentCredit e : enrollments) {
                if (STATUS_COMPLETED.equals(e.status())) {
                    sum = sum.add(num(e.credits()));
                }
            }
        }
        return round2(sum);
    }
}
