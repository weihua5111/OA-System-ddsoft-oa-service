package org.flowengine.asset.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 工作台派生指标口径。20261220-chenweihua：比率一律由领域层算，
 * 应用层只搬运数值；分母为 0 时返回 0 而不是抛错，空库不该让工作台报错。
 */
public final class AssetDashboardPolicy {

    /** 长期闲置阈值：07 册 §7.1.2「idle_days > 90 的资产数 / 闲置资产数」。 */
    public static final int LONG_IDLE_DAYS = 90;

    private AssetDashboardPolicy() {
    }

    /** 闲置率（数量口径）= 闲置资产数 / 非终态资产数。 */
    public static BigDecimal idleRate(long idleCount, long activeCount) {
        return rate(BigDecimal.valueOf(idleCount), BigDecimal.valueOf(activeCount));
    }

    /** 闲置率（价值口径）= 闲置资产原值 / 非终态资产原值。 */
    public static BigDecimal idleValueRate(BigDecimal idleValue, BigDecimal activeValue) {
        return rate(idleValue, activeValue);
    }

    /** 净值率 = 净值 / 原值。 */
    public static BigDecimal netValueRate(BigDecimal netValue, BigDecimal originalValue) {
        return rate(netValue, originalValue);
    }

    private static BigDecimal rate(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return numerator.multiply(BigDecimal.valueOf(100)).divide(denominator, 2, RoundingMode.HALF_UP);
    }
}
