package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 制造域计算规则。为什么集中：OEE、可靠性、预算占用都是纯函数，
 * 与持久化无关，集中后应用编排层直接调用落库，便于单测覆盖除零与边界。
 */
public final class MfgPolicy {

    private MfgPolicy() {
    }

    private static final int SCALE = 4;

    /** 除法归一：分母为 0 时返回 0，结果钳制到 [0,1]。 */
    private static BigDecimal ratio(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        BigDecimal value = numerator.divide(denominator, SCALE, RoundingMode.HALF_UP);
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO.setScale(SCALE);
        }
        if (value.compareTo(BigDecimal.ONE) > 0) {
            return BigDecimal.ONE.setScale(SCALE);
        }
        return value;
    }

    /** OEE 结果：时间利用率、性能效率、质量合格率、综合效率。 */
    public record OeeResult(BigDecimal availability, BigDecimal performance, BigDecimal quality, BigDecimal oee) {
    }

    /**
     * OEE 计算：时间利用率=运行/计划；性能=(理想节拍×产出)/运行分钟；
     * 质量=合格产出/总产出；综合=三者乘积；数值统一 4 位并钳制 [0,1]。
     */
    public static OeeResult calcOee(int planMinutes, int runMinutes, BigDecimal idealCycleSec,
                                    int outputQty, int defectQty) {
        if (planMinutes < 0 || runMinutes < 0 || outputQty < 0 || defectQty < 0 || defectQty > outputQty) {
            throw new ServiceException("[ASSET_001] OEE 基础数据非法：分钟数非负且不良数不超过产出");
        }
        BigDecimal availability = ratio(BigDecimal.valueOf(runMinutes), BigDecimal.valueOf(planMinutes));
        BigDecimal ideal = idealCycleSec == null ? BigDecimal.ZERO : idealCycleSec;
        BigDecimal performance = ratio(ideal.multiply(BigDecimal.valueOf(outputQty)),
                BigDecimal.valueOf(runMinutes));
        BigDecimal good = BigDecimal.valueOf(outputQty - defectQty);
        BigDecimal quality = ratio(good, BigDecimal.valueOf(outputQty));
        BigDecimal oee = availability.multiply(performance).multiply(quality)
                .setScale(SCALE, RoundingMode.HALF_UP);
        return new OeeResult(availability, performance, quality, oee);
    }

    /** 可靠性结果：MTBF 小时、MTTR 小时、完好率。 */
    public record ReliabilityResult(BigDecimal mtbfHours, BigDecimal mttrHours, BigDecimal availability) {
    }

    /**
     * 可靠性聚合：MTBF=累计运行小时/故障次数；MTTR=累计维修分钟/故障次数/60；
     * 完好率=1-停机分钟/计划分钟。入参为区间内所有工单指标，故障次数=记录数。
     */
    public static ReliabilityResult reliability(int[][] metrics, int planMinutes) {
        if (metrics == null || metrics.length == 0) {
            return new ReliabilityResult(BigDecimal.ZERO.setScale(SCALE),
                    BigDecimal.ZERO.setScale(SCALE), BigDecimal.ONE.setScale(SCALE));
        }
        int faultCount = metrics.length;
        long runMinutes = 0;
        long repairMinutes = 0;
        long downtimeMinutes = 0;
        for (int[] m : metrics) {
            runMinutes += Math.max(0, m[0]);
            repairMinutes += Math.max(0, m[1]);
            downtimeMinutes += Math.max(0, m[2]);
        }
        BigDecimal mtbf = BigDecimal.valueOf(runMinutes)
                .divide(BigDecimal.valueOf(faultCount).multiply(BigDecimal.valueOf(60)), SCALE, RoundingMode.HALF_UP);
        BigDecimal mttr = BigDecimal.valueOf(repairMinutes)
                .divide(BigDecimal.valueOf(faultCount).multiply(BigDecimal.valueOf(60)), SCALE, RoundingMode.HALF_UP);
        BigDecimal availability = BigDecimal.ONE.subtract(
                ratio(BigDecimal.valueOf(downtimeMinutes), BigDecimal.valueOf(planMinutes)))
                .setScale(SCALE, RoundingMode.HALF_UP);
        if (availability.compareTo(BigDecimal.ZERO) < 0) {
            availability = BigDecimal.ZERO.setScale(SCALE);
        }
        return new ReliabilityResult(mtbf, mttr, availability);
    }

    /** 预算占用校验：used+amount 不得超过 total，否则拒绝。 */
    public static void assertBudget(BigDecimal total, BigDecimal used, BigDecimal amount) {
        BigDecimal t = total == null ? BigDecimal.ZERO : total;
        BigDecimal u = used == null ? BigDecimal.ZERO : used;
        BigDecimal a = amount == null ? BigDecimal.ZERO : amount;
        if (a.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("[ASSET_001] 占用金额必须为正数");
        }
        if (u.add(a).compareTo(t) > 0) {
            throw new ServiceException("[ASSET_006] 预算占用超出总额");
        }
    }

    /** 释放占用时回退金额，不允许回退成负数。 */
    public static BigDecimal release(BigDecimal used, BigDecimal amount) {
        BigDecimal u = used == null ? BigDecimal.ZERO : used;
        BigDecimal a = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal result = u.subtract(a);
        return result.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : result;
    }
}
