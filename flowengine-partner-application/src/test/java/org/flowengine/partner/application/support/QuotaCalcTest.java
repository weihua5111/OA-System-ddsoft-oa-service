package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 提货配额 X2 口径引擎测试（契约 04 卷 §4.6.2/§4.6.8，demo quota.ts 同源）。
 * 钉住占用率（limit<=0 时有占用按 1 / 无占用按 0）、预警线 0.8、
 * 异常结论 else-if 互斥与零配额并列、Math.round 百分比口径与展示舍入。
 */
@Tag("dev")
@Tag("local")
class QuotaCalcTest {

    @Test
    void 占用率_正常除法与零上限口径() {
        assertEquals(0, new BigDecimal("0.500000000000").compareTo(
                QuotaCalc.usedRatioOf(quota("100", "50", "active"))), "scale12 原始比值");
        assertEquals(0, BigDecimal.ONE.compareTo(QuotaCalc.usedRatioOf(quota("0", "10", "active"))),
                "limit=0 有占用按 1（超限）");
        assertEquals(0, BigDecimal.ZERO.compareTo(QuotaCalc.usedRatioOf(quota("0", "0", "active"))),
                "limit=0 无占用按 0");
        assertEquals(0, BigDecimal.ONE.compareTo(QuotaCalc.usedRatioOf(quota("-5", "10", "active"))),
                "limit<0 同零上限口径");
        assertEquals(0, BigDecimal.ZERO.compareTo(QuotaCalc.usedRatioOf(quota(null, null, "active"))),
                "null 按 0");
    }

    @Test
    void 异常结论_active超额与接近上限互斥() {
        assertEquals(List.of("已超额 20%"), QuotaCalc.issuesOf(quota("100", "120", "active")));
        assertEquals(List.of("占用率已达 80%，接近上限"), QuotaCalc.issuesOf(quota("100", "80", "active")),
                "恰好 0.8 判接近上限");
        assertEquals(List.of("占用率已达 100%，接近上限"), QuotaCalc.issuesOf(quota("100", "100", "active")),
                "ratio=1 走 else-if 接近上限而非超额");
        assertTrue(QuotaCalc.issuesOf(quota("100", "79.9", "active")).isEmpty(), "低于预警线无结论");
        // 超额时不得同时输出接近上限（else-if）
        assertEquals(1, QuotaCalc.issuesOf(quota("100", "150", "active")).size());
    }

    @Test
    void 异常结论_零配额并列与非active状态() {
        assertEquals(List.of("占用率已达 100%，接近上限", "零配额，不可提货"),
                QuotaCalc.issuesOf(quota("0", "10", "active")), "零上限有占用：ratio=1 + 零配额并列");
        assertEquals(List.of("零配额，不可提货"), QuotaCalc.issuesOf(quota("0", "0", "active")));
        assertEquals(List.of("配额已冻结"), QuotaCalc.issuesOf(quota("100", "120", "frozen")),
                "frozen 不判超额");
        assertEquals(List.of("期间已过期"), QuotaCalc.issuesOf(quota("100", "120", "expired")));
        assertEquals(List.of("期间已结束"), QuotaCalc.issuesOf(quota("100", "120", "closed")));
    }

    @Test
    void 百分比舍入_MathRound口径() {
        assertEquals(86L, QuotaCalc.roundPct(new BigDecimal("0.855")));
        assertEquals(85L, QuotaCalc.roundPct(new BigDecimal("0.8549")));
        assertEquals(1L, QuotaCalc.roundPct(new BigDecimal("0.005")), "超额 0.5% 进位为 1%");
        assertEquals(0L, QuotaCalc.roundPct(null));
        // 超额文案用的 round((ratio-1)*100)
        FePartnerQuota q = quota("3", "4", "active");
        assertEquals(List.of("已超额 33%"), QuotaCalc.issuesOf(q), "4/3-1=0.3333 → 33%");
    }

    @Test
    void 展示与回写口径_fmt1_plain_scale2_scale1() {
        assertEquals("120.5", QuotaCalc.fmt1(new BigDecimal("120.45")));
        assertEquals("0.0", QuotaCalc.fmt1(null));
        assertEquals("100", QuotaCalc.plain(new BigDecimal("100.00")));
        assertEquals("0", QuotaCalc.plain(null));
        assertEquals(0, new BigDecimal("12.35").compareTo(QuotaCalc.scale2(new BigDecimal("12.345"))));
        assertEquals(0, new BigDecimal("12.3").compareTo(QuotaCalc.scale1(new BigDecimal("12.34"))));
        assertEquals(0, BigDecimal.ZERO.compareTo(QuotaCalc.scale2(null)));
    }

    // ==================== 测试辅助 ====================

    private static FePartnerQuota quota(String limit, String used, String status) {
        FePartnerQuota q = new FePartnerQuota();
        q.setLimitAmount(limit == null ? null : new BigDecimal(limit));
        q.setUsedAmount(used == null ? null : new BigDecimal(used));
        q.setStatus(status);
        return q;
    }
}