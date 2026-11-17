package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 统一激励计提引擎口径测试（契约 04 卷 §4.2，demo incentive.ts simulateAccrual 同源）。
 * 钉住四分支（achievement/tier/qty/amount）门槛与跳过规则、分层加成全基数、
 * 范围解析（空/all → 全量）、交易过滤（txnType+period）、分组首次出现序与展示文案口径。
 */
@Tag("dev")
@Tag("local")
class IncentiveCalcTest {

    @Test
    void 范围解析_空与all全量_分层码命中() {
        List<FePartnerTier> tiers = Arrays.asList(tier(101L, "T1"), tier(102L, "T2"), tier(103L, "T1"));
        assertNull(IncentiveCalc.scopePartnerIds(null, tiers));
        assertNull(IncentiveCalc.scopePartnerIds("  ", tiers));
        assertNull(IncentiveCalc.scopePartnerIds(" all ", tiers));
        assertNull(IncentiveCalc.scopePartnerIds(" , ", tiers), "全空白码段视为全量");
        Set<Long> hit = IncentiveCalc.scopePartnerIds(" T1 , T2 ", tiers);
        assertEquals(Set.of(101L, 102L, 103L), hit);
        assertTrue(IncentiveCalc.scopePartnerIds("T9", tiers).isEmpty(), "无命中为空集而非全量");
    }

    @Test
    void 按金额口径_达门槛全基数计提() {
        FePartnerIncentivePolicy policy = policy("amount", "sell_out", "2026-11");
        policy.setThreshold(new BigDecimal("100"));
        policy.setRate(new BigDecimal("0.03"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(101L, "sell_out", "2026-11", "60", 2, "SO-1"),
                txn(101L, "sell_out", "2026-11", "50", 3, "SO-2"),
                txn(101L, "sell_out", "2026-11", "10", 1, "SO-3"),
                txn(102L, "sell_out", "2026-11", "99", 1, "SO-9"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, List.of());
        assertEquals(1, lines.size(), "102 未达门槛跳过");
        IncentiveCalc.Line line = lines.get(0);
        assertEquals(101L, line.partnerId());
        assertEquals(0, new BigDecimal("120").compareTo(line.baseAmount()));
        assertEquals(0, new BigDecimal("3.6000").compareTo(line.accrualAmount()), "120 × 0.03 scale4");
        assertEquals("返利政策：基数 120.00 万 × 3.00%（3 笔交易 SO-1、SO-2）", line.hitNote(),
                "单据只展示前 2 张");
    }

    @Test
    void 按金额口径_过滤交易类型与期间_保持首次出现序() {
        FePartnerIncentivePolicy policy = policy("amount", "sell_out", "2026-11");
        policy.setThreshold(BigDecimal.ZERO);
        policy.setRate(new BigDecimal("0.02"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(102L, "sell_out", "2026-11", "10", 1, "A"),
                txn(101L, "sell_in", "2026-11", "999", 1, "X"),
                txn(101L, "sell_out", "2026-10", "999", 1, "Y"),
                txn(101L, "sell_out", "2026-11", "20", 1, "B"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, List.of());
        assertEquals(2, lines.size());
        assertEquals(102L, lines.get(0).partnerId(), "首次出现序：102 先于 101");
        assertEquals(101L, lines.get(1).partnerId());
        assertEquals(0, new BigDecimal("0.4000").compareTo(lines.get(1).accrualAmount()), "只计 sell_out+本期");
    }

    @Test
    void 达成率口径_未达门槛不计提_零基数也输出() {
        FePartnerIncentivePolicy policy = policy("achievement", "sell_out", "2026-11");
        policy.setThreshold(new BigDecimal("100"));
        policy.setRate(new BigDecimal("0.05"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(101L, "sell_out", "2026-11", "100", 1, "A"),
                txn(102L, "sell_out", "2026-11", "99.99", 1, "B"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, List.of());
        assertEquals(1, lines.size(), "未达门槛 effectiveRate=0 跳过");
        assertEquals(0, new BigDecimal("5.0000").compareTo(lines.get(0).accrualAmount()));
        assertEquals("达成率口径：基数 100.00 万，门槛 100 万，计提比例 5.00%", lines.get(0).hitNote());

        // 门槛 0 + 基数 0：effectiveRate>0 → accrual=0 也输出（仅 rate<=0 跳过）
        FePartnerIncentivePolicy zero = policy("achievement", "sell_out", "2026-11");
        zero.setThreshold(BigDecimal.ZERO);
        zero.setRate(new BigDecimal("0.05"));
        List<IncentiveCalc.Line> zeroLines = IncentiveCalc.simulate(zero,
                List.of(txn(103L, "sell_out", "2026-11", "0", 0, "C")), List.of());
        assertEquals(1, zeroLines.size());
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroLines.get(0).accrualAmount()));
    }

    @Test
    void 阶梯口径_门槛以上主比例_分层加成全基数() {
        FePartnerIncentivePolicy policy = policy("tier", "sell_out", "2026-11");
        policy.setThreshold(new BigDecimal("100"));
        policy.setRate(new BigDecimal("0.04"));
        policy.setTierBonusRate(new BigDecimal("0.01"));
        policy.setBonusTierScope("T1");
        List<FePartnerTier> tiers = List.of(tier(101L, "T1"), tier(102L, "T2"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(101L, "sell_out", "2026-11", "150", 1, "A"),
                txn(102L, "sell_out", "2026-11", "150", 1, "B"),
                txn(103L, "sell_out", "2026-11", "90", 1, "C"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, tiers);
        assertEquals(2, lines.size(), "103 未达门槛跳过");
        // 101 命中 T1：(150-100)×0.04 + 150×0.01 = 2 + 1.5 = 3.5
        assertEquals(0, new BigDecimal("3.5000").compareTo(lines.get(0).accrualAmount()));
        assertEquals("返利政策：门槛以上 50.00 万 × 4.00% + 全基数 150.00 万 × 1.00% 分层加成（1 笔交易 A）",
                lines.get(0).hitNote());
        // 102 未命中加成：(150-100)×0.04 = 2
        assertEquals(0, new BigDecimal("2.0000").compareTo(lines.get(1).accrualAmount()));
        assertEquals("返利政策：门槛以上 50.00 万 × 4.00%（1 笔交易 B）", lines.get(1).hitNote());
    }

    @Test
    void 按数量口径_基数记件数_门槛以上件数乘单件额() {
        FePartnerIncentivePolicy policy = policy("qty", "sell_out", "2026-11");
        policy.setThreshold(new BigDecimal("10"));
        policy.setRate(new BigDecimal("0.5"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(101L, "sell_out", "2026-11", "999", 8, "A"),
                txn(101L, "sell_out", "2026-11", "1", 7, "B"),
                txn(102L, "sell_out", "2026-11", "999", 9, "C"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, List.of());
        assertEquals(1, lines.size(), "102 件数 9 < 门槛 10 跳过");
        IncentiveCalc.Line line = lines.get(0);
        assertEquals(0, new BigDecimal("15").compareTo(line.baseAmount()), "基数记件数而非金额");
        assertEquals(0, new BigDecimal("2.5000").compareTo(line.accrualAmount()), "(15-10)×0.5");
        assertEquals("返利政策：门槛以上 5 件 × 0.5 万/件（2 笔交易 A、B）", line.hitNote());
    }

    @Test
    void 范围限定_只计命中伙伴() {
        FePartnerIncentivePolicy policy = policy("amount", "sell_out", "2026-11");
        policy.setPartnerScope("T1");
        policy.setThreshold(BigDecimal.ZERO);
        policy.setRate(new BigDecimal("0.1"));
        List<FePartnerTier> tiers = List.of(tier(101L, "T1"));
        List<FePartnerIncentiveTxn> txns = Arrays.asList(
                txn(101L, "sell_out", "2026-11", "10", 1, "A"),
                txn(102L, "sell_out", "2026-11", "10", 1, "B"));
        List<IncentiveCalc.Line> lines = IncentiveCalc.simulate(policy, txns, tiers);
        assertEquals(1, lines.size());
        assertEquals(101L, lines.get(0).partnerId());
    }

    @Test
    void 展示口径_fmt2与pct与plain() {
        assertEquals("120.00", IncentiveCalc.fmt2(new BigDecimal("120")));
        assertEquals("120.46", IncentiveCalc.fmt2(new BigDecimal("120.455")));
        assertEquals("0.00", IncentiveCalc.fmt2(null));
        assertEquals("3.00", IncentiveCalc.pct(new BigDecimal("0.03")));
        assertEquals("12.50", IncentiveCalc.pct(new BigDecimal("0.125")));
        assertEquals("100", IncentiveCalc.plain(new BigDecimal("100.0000")));
        assertEquals("0.5", IncentiveCalc.plain(new BigDecimal("0.5000")));
        assertEquals("0", IncentiveCalc.plain(BigDecimal.ZERO));
        assertEquals("0", IncentiveCalc.plain(null));
    }

    // ==================== 测试辅助 ====================

    private static FePartnerIncentivePolicy policy(String calcType, String baseType, String period) {
        FePartnerIncentivePolicy p = new FePartnerIncentivePolicy();
        p.setName("返利政策");
        p.setType("rebate");
        p.setCalcType(calcType);
        p.setBaseType(baseType);
        p.setPeriod(period);
        return p;
    }

    private static FePartnerIncentiveTxn txn(Long partnerId, String txnType, String period,
                                             String amount, int qty, String sourceDoc) {
        FePartnerIncentiveTxn t = new FePartnerIncentiveTxn();
        t.setPartnerId(partnerId);
        t.setTxnType(txnType);
        t.setPeriod(period);
        t.setAmount(new BigDecimal(amount));
        t.setQty(qty);
        t.setSourceDoc(sourceDoc);
        return t;
    }

    private static FePartnerTier tier(Long partnerId, String tierCode) {
        FePartnerTier t = new FePartnerTier();
        t.setPartnerId(partnerId);
        t.setTierCode(tierCode);
        return t;
    }
}