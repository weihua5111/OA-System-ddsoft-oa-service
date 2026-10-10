package org.flowengine.okr.domain.service;

import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 20261010-chenweihua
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
     * <p>20261010-chenweihua：形参刻意<b>不含 start</b>。基线只影响百分比推算，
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
}
