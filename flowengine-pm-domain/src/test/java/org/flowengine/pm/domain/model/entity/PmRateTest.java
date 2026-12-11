package org.flowengine.pm.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 费率择优测试：人费率优先→角色费率→0；生效日最新优先、未来生效排除、空生效日视为最早。
 */
@Tag("dev")
class PmRateTest {

    private static final LocalDate WORK_DATE = LocalDate.of(2026, 12, 1);

    private PmRate rate(Long userId, String roleCode, String rate, LocalDate from) {
        PmRate r = new PmRate();
        r.setUserId(userId);
        r.setRoleCode(roleCode);
        r.setRate(new BigDecimal(rate));
        r.setEffectiveFrom(from);
        return r;
    }

    @Test
    void 人费率优先于角色费率() {
        List<PmRate> rates = List.of(
                rate(null, "dev", "50", null),
                rate(2L, null, "100", null));
        assertEquals(new BigDecimal("100"), PmRate.pickRate(rates, 2L, "dev", WORK_DATE));
    }

    @Test
    void 同级取生效日最新() {
        List<PmRate> rates = List.of(
                rate(2L, null, "100", WORK_DATE.minusDays(30)),
                rate(2L, null, "120", WORK_DATE.minusDays(1)));
        assertEquals(new BigDecimal("120"), PmRate.pickRate(rates, 2L, null, WORK_DATE));
    }

    @Test
    void 未来生效的费率排除() {
        List<PmRate> rates = List.of(
                rate(2L, null, "100", WORK_DATE.minusDays(1)),
                rate(2L, null, "999", WORK_DATE.plusDays(1)));
        assertEquals(new BigDecimal("100"), PmRate.pickRate(rates, 2L, null, WORK_DATE));
    }

    @Test
    void 空生效日视为最早() {
        List<PmRate> rates = List.of(
                rate(2L, null, "100", null),
                rate(2L, null, "120", WORK_DATE.minusDays(1)));
        assertEquals(new BigDecimal("120"), PmRate.pickRate(rates, 2L, null, WORK_DATE));
        assertEquals(new BigDecimal("100"),
                PmRate.pickRate(List.of(rate(2L, null, "100", null)), 2L, null, WORK_DATE));
    }

    @Test
    void 无人费率时按角色兜底() {
        List<PmRate> rates = List.of(rate(null, "dev", "50", null));
        assertEquals(new BigDecimal("50"), PmRate.pickRate(rates, 2L, "dev", WORK_DATE));
    }

    @Test
    void 角色费率不匹配他人费率() {
        List<PmRate> rates = List.of(rate(3L, "dev", "80", null));
        assertEquals(BigDecimal.ZERO, PmRate.pickRate(rates, 2L, "dev", WORK_DATE));
    }

    @Test
    void 无角色码不走角色兜底() {
        List<PmRate> rates = List.of(rate(null, "dev", "50", null));
        assertEquals(BigDecimal.ZERO, PmRate.pickRate(rates, 2L, null, WORK_DATE));
    }

    @Test
    void 无任何匹配默认零() {
        assertEquals(BigDecimal.ZERO, PmRate.pickRate(List.of(), 2L, "dev", WORK_DATE));
        assertEquals(BigDecimal.ZERO,
                PmRate.pickRate(List.of(rate(null, "pm", "50", null)), 2L, "dev", WORK_DATE));
    }

    @Test
    void 工作日当天生效可用() {
        assertEquals(new BigDecimal("100"),
                PmRate.pickRate(List.of(rate(2L, null, "100", WORK_DATE)), 2L, null, WORK_DATE));
    }
}