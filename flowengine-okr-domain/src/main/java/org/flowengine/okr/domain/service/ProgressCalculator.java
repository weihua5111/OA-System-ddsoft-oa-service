package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * KR 进度推算（纯静态，不依赖 Spring / 数据库 / 时间）。
 *
 * <p><b>依赖</b>：KrDirectionEnum、KrMetricTypeEnum
 * <b>被依赖</b>：KeyResultApplicationService、打卡回写、统计看板
 * <b>约束</b>：
 * <ol>
 *   <li><b>永不抛异常</b>。这是进度展示路径上的代码，任何一个未捕获的
 *       ArithmeticException 都会让整个 KR 列表页白屏，而列表页里只要有一条脏数据
 *       （比如历史遗留的 start==target）就会出现这种值。所有非法输入一律折算为 0。</li>
 *   <li><b>不做任何持久化</b>。进度是推算值不是存值 —— 存下来就必须在每次打卡、
 *       每次改基线时同步更新，漏一处就出现「进度与三值对不上」的幽灵数据。</li>
 *   <li>四舍五入到整数百分比：进度条与列表都按整数展示，保留小数只会让
 *       同一个 KR 在概览页和详情页显示成 33% 与 33.33% 两个值。</li>
 * </ol>
 */
public final class ProgressCalculator {

    /** 进度上下界，与前端进度条 0-100 约定一致 */
    private static final int MIN_PERCENT = 0;
    private static final int MAX_PERCENT = 100;

    private ProgressCalculator() {
    }

    /**
     * 推算进度百分比。
     *
     * <p>公式（increase）：percent = (current - start) / (target - start) * 100<br>
     * decrease 方向：分子分母同时取反，得到同样的 0-100 语义。
     *
     * @param start     基线值，可为 null
     * @param target    目标值，可为 null
     * @param current   当前值，可为 null（未打卡）
     * @param direction 指标方向
     * @return 0-100 的整数进度；任何非法输入返回 0
     */
    public static int calcPercent(BigDecimal start, BigDecimal target, BigDecimal current, KrDirectionEnum direction) {
        // 缺任一个三值就无法推算。这里返回 0 而不是「按当前值除以目标值」——
        // 后者在缺基线时会把「62/100」算成 62%，凭空给了一条没填基线的 KR 一个进度
        if (start == null || target == null || current == null) {
            return MIN_PERCENT;
        }

        BigDecimal numerator = current.subtract(start);
        BigDecimal denominator = target.subtract(start);

        // 逆向指标取反：成本从 100 降到 50 时，(50-100)/(0-100) = 0.5，与正向同语义
        if (direction == KrDirectionEnum.DECREASE) {
            numerator = numerator.negate();
            denominator = denominator.negate();
        }

        // 分母为 0：基线等于目标，公式无定义。返回 0 而不是抛异常，
        // 因为这条 KR 只是配置不完整，不该让它所在的整个列表崩掉
        if (denominator.compareTo(BigDecimal.ZERO) == 0) {
            return MIN_PERCENT;
        }

        BigDecimal ratio = numerator.divide(denominator, 6, RoundingMode.HALF_UP);
        int percent = ratio.multiply(BigDecimal.valueOf(MAX_PERCENT)).setScale(0, RoundingMode.HALF_UP).intValue();

        return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent));
    }

    /**
     * 生成进度描述文本，供列表页与卡片展示。
     *
     * <p>：形参刻意<b>不含 start</b>。基线只影响百分比推算，
     * 不影响「当前/目标」这段展示文本；把 start 也塞进签名会让调用点出现
     * 三个连续 BigDecimal 参数，传错顺序编译器不会报错（上一版就因此把
     * 60 传成了 base，展示出「0/100」）。少一个参数就少一处可传错的位。
     *
     * @param current    当前值
     * @param target     目标值
     * @param unit       单位
     * @param metricType 指标类型
     * @return 展示文本，永不为 null
     */
    public static String describe(BigDecimal current, BigDecimal target,
                                  String unit, KrMetricTypeEnum metricType) {
        if (metricType == KrMetricTypeEnum.MILESTONE) {
            // 里程碑没有三值，硬拼数字会显示成「null/null」
            return "里程碑";
        }
        String valuePart = format(current) + "/" + format(target);
        String unitPart = unit == null || unit.isBlank() ? "" : " " + unit;
        if (metricType == KrMetricTypeEnum.PERCENT) {
            return valuePart + " %";
        }
        return valuePart + unitPart;
    }

    /** 数值格式化：null 显示为「-」，去掉无意义的小数尾零（60.0000 → 60） */
    private static String format(BigDecimal value) {
        if (value == null) {
            return "-";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    /** 判空工具，供调用方在拼接前做防御（与 Objects 口径统一，避免两处判空写法不一致） */
    public static boolean anyNull(BigDecimal... values) {
        for (BigDecimal value : values) {
            if (Objects.isNull(value)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 目标进度口径的<b>本体</b>：按 KR 权重加权求平均（纯展示，不落库）。
     *
     * <p><b>为什么放在这里</b>：「目标进度 = 其下 KR 按权重加权」这条口径同时被
     * 目标详情/列表与统计看板的「目标逐周进度曲线」使用。各写一份的话，任何一次
     * 口径调整（比如「权重缺失改为忽略该条」）只会改到一处，症状是同一个目标在详情页显示
     * 62%、在趋势图最后一周显示 58%。使用者不会认为这是两个 bug，只会认为整个系统不算数。
     *
     * <p><b>形参语义刻意是「KR 列表」而不是「objectiveId」</b>：调用方自己决定列表里每条 KR
     * 的 currentValue 表示什么——今天的读数，还是「截至第 N 周」的读数。本方法不查库、
     * 不判数据权限，因此趋势曲线可以在同一份列表上逐周推进读数，不会每周多打一次查询。
     *
     * <p>边界沿用既有口径，不做任何新增规则：权重缺失（null）按 0 计入；权重合计为 0
     * 退化为等权平均（目标是「配置不全也能看到一个数」，而不是拒绝计算）；
     * 单条 KR 缺三值由 {@link #calcPercent} 折算为 0，永不抛异常。
     *
     * @param krs 参与加权的关键结果（可见性过滤由调用方负责）
     * @return 0-100 的整数进度；列表为空返回 0
     */
    public static int weightedPercent(List<FeOkrKeyResult> krs) {
        if (krs.isEmpty()) {
            return 0;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (FeOkrKeyResult kr : krs) {
            int p = calcPercent(kr.getStartValue(), kr.getTargetValue(),
                    kr.getCurrentValue(), KrDirectionEnum.ofCode(kr.getDirection()));
            BigDecimal weight = kr.getWeight() == null ? BigDecimal.ZERO : kr.getWeight();
            weightedSum = weightedSum.add(BigDecimal.valueOf(p).multiply(weight));
            weightSum = weightSum.add(weight);
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            int sum = krs.stream().mapToInt(kr -> calcPercent(kr.getStartValue(),
                    kr.getTargetValue(), kr.getCurrentValue(),
                    KrDirectionEnum.ofCode(kr.getDirection()))).sum();
            return sum / krs.size();
        }
        return weightedSum.divide(weightSum, 0, RoundingMode.HALF_UP).intValue();
    }
}
