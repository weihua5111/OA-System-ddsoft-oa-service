package org.flowengine.pm.domain.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 挣值计算单测（20261127-chenweihua）：SPI/CPI 精度 / 分母 0 / EAC 双口径
 */
@Tag("dev")
class EvmCalculatorTest {

    private final EvmCalculator calc = new EvmCalculator();
    private static final LocalDate ASOF = LocalDate.of(2026, 11, 10);

    @Test
    void spiCpiPrecision() {
        // 单任务权重 1000，基线 11-01..11-10（10 天），asOf 11-10 → PV=1000；progress 80 → EV=800；AC=1000
        var tasks = List.of(new EvmCalculator.EvmTask(new BigDecimal("1000"), 80,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10)));
        var r = calc.compute(new BigDecimal("1000"), tasks, new BigDecimal("1000"), ASOF, false);
        assertEquals(0, new BigDecimal("1000.00").compareTo(r.pv()));
        assertEquals(0, new BigDecimal("800.00").compareTo(r.ev()));
        assertEquals(0, new BigDecimal("0.8000").compareTo(r.spi()));
        assertEquals(0, new BigDecimal("0.8000").compareTo(r.cpi()));
        // EAC = BAC/CPI = 1250
        assertEquals(0, new BigDecimal("1250.00").compareTo(r.eac()));
    }

    @Test
    void pvPartialElapsed() {
        // 基线 11-01..11-10，asOf 11-05 → 5/10 = 0.5 → PV=500
        var tasks = List.of(new EvmCalculator.EvmTask(new BigDecimal("1000"), 0,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10)));
        var r = calc.compute(new BigDecimal("1000"), tasks, BigDecimal.ZERO, LocalDate.of(2026, 11, 5), false);
        assertEquals(0, new BigDecimal("500.00").compareTo(r.pv()));
    }

    @Test
    void zeroDenominatorsNull() {
        var r = calc.compute(BigDecimal.ZERO, List.of(), BigDecimal.ZERO, ASOF, false);
        assertNull(r.spi());
        assertNull(r.cpi());
        assertNull(r.eac());
    }

    @Test
    void atypicalEac() {
        var tasks = List.of(new EvmCalculator.EvmTask(new BigDecimal("1000"), 50,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10)));
        // EV=500 AC=800 BAC=1000 → EAC=AC+(BAC−EV)=1300
        var r = calc.compute(new BigDecimal("1000"), tasks, new BigDecimal("800"), ASOF, true);
        assertEquals(0, new BigDecimal("1300.00").compareTo(r.eac()));
    }

    @Test
    void negativeAcRedFlush() {
        var tasks = List.of(new EvmCalculator.EvmTask(new BigDecimal("1000"), 100,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10)));
        var r = calc.compute(new BigDecimal("1000"), tasks, new BigDecimal("-200"), ASOF, false);
        assertEquals(0, new BigDecimal("-200.00").compareTo(r.ac()));
        // CPI = 1000/-200 = -5
        assertEquals(0, new BigDecimal("-5.0000").compareTo(r.cpi()));
    }
}