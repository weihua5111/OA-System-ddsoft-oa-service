package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 20261115-chenweihua：寻源派生口径测试（真源 demo/sourcing.ts）。
 * 钉住账期解析、报价总价（万元）、节约额、相对评分（价格 60/交期 25/账期 15）。
 */
@Tag("dev")
@Tag("local")
class SourcingCalcTest {

    private static final String ITEMS = "[{\"id\":\"i1\",\"qty\":100,\"targetPrice\":5}]";

    @Test
    void 账期解析_月结预付货到() {
        assertEquals(60, SourcingCalc.termDays("月结60"));
        assertEquals(45, SourcingCalc.termDays("月结45"));
        assertEquals(30, SourcingCalc.termDays("预付30"));
        assertEquals(100, SourcingCalc.termDays("预付100"));
        assertEquals(0, SourcingCalc.termDays("货到付款"));
        assertEquals(0, SourcingCalc.termDays(null));
        assertEquals(0, SourcingCalc.termDays(""));
    }

    @Test
    void 报价总价_万元两位() {
        // 4 元/件 × 100 件 = 400 元 = 0.04 万元
        String lines = "[{\"itemId\":\"i1\",\"price\":4}]";
        assertEquals(new BigDecimal("0.04"), SourcingCalc.quoteTotalAmount(ITEMS, lines));
    }

    @Test
    void 报价总价_多明细累加_失配行计零() {
        String items = "[{\"id\":\"i1\",\"qty\":100,\"targetPrice\":5},{\"id\":\"i2\",\"qty\":200,\"targetPrice\":3}]";
        // i1: 4×100=400；i2 无报价行计 0 → 0.04 万元
        String lines = "[{\"itemId\":\"i1\",\"price\":4}]";
        assertEquals(new BigDecimal("0.04"), SourcingCalc.quoteTotalAmount(items, lines));
        // 补 i2: 2×200=400 → 800 元 = 0.08 万元
        String full = "[{\"itemId\":\"i1\",\"price\":4},{\"itemId\":\"i2\",\"price\":2}]";
        assertEquals(new BigDecimal("0.08"), SourcingCalc.quoteTotalAmount(items, full));
    }

    @Test
    void 节约额_目标减报价() {
        // 目标 5×100/10000=0.05，报价 0.04 → 节约 0.01
        String lines = "[{\"itemId\":\"i1\",\"price\":4}]";
        assertEquals(new BigDecimal("0.01"), SourcingCalc.quoteSavingAmount(ITEMS, lines));
        // 报价高于目标 → 负节约
        String dear = "[{\"itemId\":\"i1\",\"price\":6}]";
        assertEquals(new BigDecimal("-0.01"), SourcingCalc.quoteSavingAmount(ITEMS, dear));
    }

    @Test
    void 评分_相对最优者价格满分_淘汰过期不参与() {
        FePartnerRfqQuote best = quote("q1", "[{\"itemId\":\"i1\",\"price\":4}]", 10, "月结60", "quoted");
        FePartnerRfqQuote worse = quote("q2", "[{\"itemId\":\"i1\",\"price\":5}]", 20, "月结30", "quoted");
        FePartnerRfqQuote rejected = quote("q3", "[{\"itemId\":\"i1\",\"price\":1}]", 1, "预付100", "rejected");
        List<FePartnerRfqQuote> quotes = new ArrayList<>(List.of(best, worse, rejected));
        SourcingCalc.scoreQuotes(ITEMS, quotes);
        // best：价格 100×0.6 + 交期 100×0.25 + 账期 100×0.15 = 100
        assertEquals(new BigDecimal("100.0"), best.getScore());
        // worse：价格 (4/5×100)=80×0.6=48 + 交期 (10/20×100)=50×0.25=12.5 + 账期 (30/60×100)=50×0.15=7.5 = 68
        assertEquals(new BigDecimal("68.0"), worse.getScore());
        // rejected 不参与评分，score 保持 null
        assertEquals(null, rejected.getScore());
    }

    @Test
    void 非法JSON_按空数组兜底不抛异常() {
        assertEquals(new BigDecimal("0.00"), SourcingCalc.quoteTotalAmount("not-json", "[]"));
        assertEquals(new BigDecimal("0.00"), SourcingCalc.quoteTotalAmount(ITEMS, null));
    }

    private static FePartnerRfqQuote quote(String id, String lines, int lead, String term, String status) {
        FePartnerRfqQuote q = new FePartnerRfqQuote();
        q.setId(Long.valueOf(id.substring(1)));
        q.setLines(lines);
        q.setLeadDays(lead);
        q.setPaymentTerm(term);
        q.setStatus(status);
        return q;
    }
}