package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 折旧计提引擎。为什么用策略模式：三种方法的输入口径不同（工作量法依赖当期工作量），
 * 把公式各自封装，既不互相污染，也便于单独验证与扩展第四种方法。
 *
 * <p>公式按通用财会定义自行实现：金额全部 BigDecimal，统一保留 2 位 HALF_UP；
 * 累计折旧不得超过可折旧总额（原值减净残值），末期差额由尾差调整吸收，保证净值不为负。
 */
public final class DepreciationEngine {

    private static final int SCALE = 2;
    private static final RoundingMode MODE = RoundingMode.HALF_UP;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final Map<String, Strategy> STRATEGIES = Map.of(
            DepreciationMethod.STRAIGHT_LINE.code(), new StraightLineStrategy(),
            DepreciationMethod.DOUBLE_DECLINING.code(), new DoubleDecliningStrategy(),
            DepreciationMethod.UNITS_OF_PRODUCTION.code(), new UnitsOfProductionStrategy());

    private DepreciationEngine() {
    }

    /** 计提入参。why record：一次计算的所有口径一次性传入，避免方法参数过长导致漏传。 */
    public record Input(String method, BigDecimal originalValue, BigDecimal salvageRate,
                        Integer usefulLife, BigDecimal accumulated, Integer usedMonths,
                        BigDecimal periodUnits, BigDecimal totalUnits) {
    }

    /** 计提结果：本期额、期末累计、尾差调整、期末净值。 */
    public record Result(BigDecimal periodAmount, BigDecimal accumulatedAfter,
                         BigDecimal tailAdjust, BigDecimal netValue, String note) {
    }

    /**
     * 计算单期折旧。先算出理论本期额，再用可折旧上限截断做尾差调整，
     * 保证「期初累计 + 本期 = 期末累计 <= 可折旧总额」。
     */
    public static Result calculate(Input in) {
        BigDecimal original = requirePositive(in.originalValue(), "原值");
        BigDecimal salvageRate = in.salvageRate() == null ? BigDecimal.ZERO : in.salvageRate();
        if (salvageRate.signum() < 0 || salvageRate.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("[ASSET_004] 净残值率必须在 0~1 之间");
        }
        int life = in.usefulLife() == null ? 0 : in.usefulLife();
        if (life <= 0) {
            throw new ServiceException("[ASSET_004] 预计使用月数必须为正数");
        }
        BigDecimal accumulated = in.accumulated() == null ? BigDecimal.ZERO : in.accumulated();
        BigDecimal salvage = scale(original.multiply(salvageRate));
        BigDecimal depreciable = scale(original.subtract(salvage));
        if (depreciable.signum() <= 0) {
            throw new ServiceException("[ASSET_004] 可折旧总额必须大于零");
        }
        int used = in.usedMonths() == null ? 0 : in.usedMonths();
        if (used < 0) {
            throw new ServiceException("[ASSET_004] 已计提月数不能为负");
        }

        Strategy strategy = STRATEGIES.get(DepreciationMethod.of(in.method()).code());
        if (strategy == null) {
            throw new ServiceException("[ASSET_001] 不支持的折旧方法：" + in.method());
        }
        BigDecimal theoretical = strategy.periodAmount(in, original, salvage, depreciable, life, accumulated, used);

        // 尾差调整：剩余可折旧额度 = 可折旧总额 - 期初累计
        BigDecimal remaining = depreciable.subtract(accumulated);
        BigDecimal period;
        BigDecimal tail;
        if (remaining.signum() <= 0) {
            period = BigDecimal.ZERO.setScale(SCALE);
            tail = BigDecimal.ZERO.setScale(SCALE);
        } else if (theoretical.compareTo(remaining) >= 0) {
            period = remaining;
            tail = remaining.subtract(theoretical);
        } else {
            period = scale(theoretical);
            tail = BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal after = scale(accumulated.add(period));
        BigDecimal net = scale(original.subtract(after));
        String note = tail.signum() != 0 ? "末期尾差调整 " + tail : "按期计提";
        return new Result(period, after, tail, net, note);
    }

    private static BigDecimal requirePositive(BigDecimal value, String name) {
        if (value == null || value.signum() <= 0) {
            throw new ServiceException("[ASSET_004] " + name + "必须为正数");
        }
        return value;
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(SCALE, MODE);
    }

    private interface Strategy {
        BigDecimal periodAmount(Input in, BigDecimal original, BigDecimal salvage,
                                BigDecimal depreciable, int life, BigDecimal accumulated, int used);
    }

    /** 直线法：可折旧总额 / 使用月数。 */
    private static final class StraightLineStrategy implements Strategy {
        @Override
        public BigDecimal periodAmount(Input in, BigDecimal original, BigDecimal salvage,
                                       BigDecimal depreciable, int life, BigDecimal accumulated, int used) {
            return scale(depreciable.divide(BigDecimal.valueOf(life), 10, MODE));
        }
    }

    /**
     * 双倍余额递减法：期初净值 × 2/使用月数；当直线法金额更大时切换直线法摊余，
     * 以保证末期能折到净残值（这是该方法的通用收敛规则）。
     */
    private static final class DoubleDecliningStrategy implements Strategy {
        @Override
        public BigDecimal periodAmount(Input in, BigDecimal original, BigDecimal salvage,
                                       BigDecimal depreciable, int life, BigDecimal accumulated, int used) {
            BigDecimal net = original.subtract(accumulated);
            BigDecimal declining = scale(net.multiply(TWO).divide(BigDecimal.valueOf(life), 10, MODE));
            int remainingMonths = life - used;
            if (remainingMonths <= 1) {
                return net.subtract(salvage);
            }
            BigDecimal straight = scale(net.subtract(salvage).divide(BigDecimal.valueOf(remainingMonths), 10, MODE));
            return declining.max(straight);
        }
    }

    /** 工作量法：单位工作量折旧额 × 本期工作量；缺少工作量口径时拒绝计提。 */
    private static final class UnitsOfProductionStrategy implements Strategy {
        @Override
        public BigDecimal periodAmount(Input in, BigDecimal original, BigDecimal salvage,
                                       BigDecimal depreciable, int life, BigDecimal accumulated, int used) {
            BigDecimal totalUnits = in.totalUnits();
            BigDecimal periodUnits = in.periodUnits();
            if (totalUnits == null || totalUnits.signum() <= 0 || periodUnits == null || periodUnits.signum() < 0) {
                throw new ServiceException("[ASSET_004] 工作量法必须提供总工作量与本期工作量");
            }
            BigDecimal perUnit = depreciable.divide(totalUnits, 10, MODE);
            return scale(perUnit.multiply(periodUnits));
        }
    }
}
