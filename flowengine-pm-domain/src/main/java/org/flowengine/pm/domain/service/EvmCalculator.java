package org.flowengine.pm.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 挣值计算（20261127-chenweihua）
 * <p>
 * PV=Σ(预算权重×截至今日基线排期应完成比例)；EV=Σ(预算权重×progress/100)；AC 由调用方归集
 * （已通过工时×费率+费用记录，含红冲负数）。分母为 0 返回 null（前端显示「—」），不报错。
 * EAC 双口径：BAC/CPI（绩效延续，默认）或 AC+(BAC−EV)（一次性偏差）。
 */
public class EvmCalculator {

    /** weight=任务预算权重（金额），progress 0-100，baseline 起止用于 PV 摊布 */
    public record EvmTask(BigDecimal weight, int progress, LocalDate baselineStart, LocalDate baselineEnd) {
    }

    public record Evm(BigDecimal bac, BigDecimal pv, BigDecimal ev, BigDecimal ac, BigDecimal spi, BigDecimal cpi,
                      BigDecimal sv, BigDecimal cv, BigDecimal eac) {
    }

    public Evm compute(BigDecimal bac, List<EvmTask> tasks, BigDecimal ac, LocalDate asOf, boolean atypical) {
        BigDecimal pv = BigDecimal.ZERO;
        BigDecimal ev = BigDecimal.ZERO;
        for (EvmTask t : tasks) {
            if (t.weight() == null) {
                continue;
            }
            ev = ev.add(t.weight().multiply(BigDecimal.valueOf(t.progress()))
                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
            if (t.baselineStart() != null && t.baselineEnd() != null && !asOf.isBefore(t.baselineStart())) {
                long total = ChronoUnit.DAYS.between(t.baselineStart(), t.baselineEnd()) + 1;
                long elapsed = ChronoUnit.DAYS.between(t.baselineStart(), asOf) + 1;
                BigDecimal frac = total <= 0 ? BigDecimal.ONE
                        : BigDecimal.valueOf(Math.min(elapsed, total)).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP);
                pv = pv.add(t.weight().multiply(frac));
            }
        }
        BigDecimal safeAc = ac == null ? BigDecimal.ZERO : ac;
        BigDecimal spi = pv.compareTo(BigDecimal.ZERO) == 0 ? null : ev.divide(pv, 4, RoundingMode.HALF_UP);
        BigDecimal cpi = safeAc.compareTo(BigDecimal.ZERO) == 0 ? null : ev.divide(safeAc, 4, RoundingMode.HALF_UP);
        BigDecimal eac = null;
        if (bac != null && bac.compareTo(BigDecimal.ZERO) > 0) {
            if (atypical || cpi == null || cpi.compareTo(BigDecimal.ZERO) == 0) {
                eac = safeAc.add(bac.subtract(ev));
            } else {
                eac = bac.divide(cpi, 2, RoundingMode.HALF_UP);
            }
        }
        return new Evm(bac, pv.setScale(2, RoundingMode.HALF_UP), ev.setScale(2, RoundingMode.HALF_UP),
                safeAc.setScale(2, RoundingMode.HALF_UP), spi, cpi, ev.subtract(pv).setScale(2, RoundingMode.HALF_UP),
                ev.subtract(safeAc).setScale(2, RoundingMode.HALF_UP), eac);
    }
}