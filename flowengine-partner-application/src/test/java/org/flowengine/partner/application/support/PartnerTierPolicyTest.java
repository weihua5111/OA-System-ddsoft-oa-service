package org.flowengine.partner.application.support;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 20261116-chenweihua：Kraljic 分层政策种子与象限判定的纯计算测试（真源 demo governance.ts）。
 * 钉住 quadrantOf 阈值边界（spend≥800 高采购 / risk≥40 高风险，null 按 0）、
 * 四象限政策种子 7 字段逐字、policyOf 非法/空象限回退 T3。
 */
@Tag("dev")
@Tag("local")
class PartnerTierPolicyTest {

    @Test
    void 象限判定_四象限与阈值边界() {
        assertEquals("strategic", PartnerTierPolicy.quadrantOf(new BigDecimal("800"), 40),
                "双阈值边界取等号：高采购+高风险");
        assertEquals("leverage", PartnerTierPolicy.quadrantOf(new BigDecimal("800"), 39),
                "高采购+低风险");
        assertEquals("bottleneck", PartnerTierPolicy.quadrantOf(new BigDecimal("799.99"), 40),
                "低采购+高风险");
        assertEquals("routine", PartnerTierPolicy.quadrantOf(new BigDecimal("799.99"), 39),
                "低采购+低风险");
        assertEquals("strategic", PartnerTierPolicy.quadrantOf(new BigDecimal("1200"), 80));
        assertEquals("routine", PartnerTierPolicy.quadrantOf(BigDecimal.ZERO, 0));
    }

    @Test
    void 象限判定_null按零() {
        assertEquals("routine", PartnerTierPolicy.quadrantOf(null, null));
        assertEquals("bottleneck", PartnerTierPolicy.quadrantOf(null, 40), "采购额 null 按 0");
        assertEquals("leverage", PartnerTierPolicy.quadrantOf(new BigDecimal("800"), null), "风险 null 按 0");
    }

    @Test
    void 政策种子_四象限七字段逐字() {
        PartnerTierPolicy.Policy t1 = PartnerTierPolicy.policyOf("strategic");
        assertEquals("T1", t1.getTierCode());
        assertEquals("战略伙伴", t1.getTierName());
        assertEquals("strategic", t1.getQuadrant());
        assertEquals("L4", t1.getGovernanceLevel());
        assertEquals(3, t1.getReviewCycle());
        assertEquals("总监 + 总经理", t1.getApprovalLevel());
        assertEquals(60, t1.getPaymentTerm());
        assertEquals(Boolean.TRUE, t1.getQbrEnabled());

        PartnerTierPolicy.Policy t2 = PartnerTierPolicy.policyOf("leverage");
        assertEquals("T2", t2.getTierCode());
        assertEquals("优选伙伴", t2.getTierName());
        assertEquals("L3", t2.getGovernanceLevel());
        assertEquals(6, t2.getReviewCycle());
        assertEquals("总监", t2.getApprovalLevel());
        assertEquals(45, t2.getPaymentTerm());
        assertEquals(Boolean.TRUE, t2.getQbrEnabled());

        PartnerTierPolicy.Policy t3 = PartnerTierPolicy.policyOf("routine");
        assertEquals("T3", t3.getTierCode());
        assertEquals("常规伙伴", t3.getTierName());
        assertEquals("L2", t3.getGovernanceLevel());
        assertEquals(12, t3.getReviewCycle());
        assertEquals("经理", t3.getApprovalLevel());
        assertEquals(30, t3.getPaymentTerm());
        assertEquals(Boolean.FALSE, t3.getQbrEnabled());

        PartnerTierPolicy.Policy t4 = PartnerTierPolicy.policyOf("bottleneck");
        assertEquals("T4", t4.getTierCode());
        assertEquals("保障观察", t4.getTierName());
        assertEquals("L2", t4.getGovernanceLevel());
        assertEquals(6, t4.getReviewCycle());
        assertEquals("总监", t4.getApprovalLevel());
        assertEquals(30, t4.getPaymentTerm());
        assertEquals(Boolean.FALSE, t4.getQbrEnabled());
    }

    @Test
    void 政策回退_非法与空象限落T3() {
        assertEquals("T3", PartnerTierPolicy.policyOf("xxx").getTierCode(), "非法象限回退种子第 3 项");
        assertEquals("T3", PartnerTierPolicy.policyOf(null).getTierCode());
        assertEquals("T3", PartnerTierPolicy.policyOf("").getTierCode());
        assertEquals("常规伙伴", PartnerTierPolicy.policyOf("xxx").getTierName());
    }
}