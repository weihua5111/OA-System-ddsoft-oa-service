package org.flowengine.partner.application.support;

import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 伙伴 360 分析纯计算边界测试（契约 05 卷 §5.10 analytics，真源 demo/analytics.ts）。
 * 20261116-chenweihua：钉住 RFM 五分层判定序与 0.7/0.3 边界、强度分档 80/60、集中度 0.3/0.4 严格大于、
 * 对标评价 1.3/1.1/0.7/0.9 阈值序、中位数奇偶（偶数四舍五入）、归一化 max 至少 1、风险分各 max 分支与 cap100、
 * roles JSON 解析兜底。纯函数无 Spring，直接构造入参。
 */
@Tag("dev")
@Tag("local")
class PartnerAnalyticsCalcTest {

    @Test
    void RFM_五分层判定序() {
        assertEquals("champion", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.8"), bd("0.8"), bd("0.8")));
        assertEquals("at_risk", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.8"), bd("0.5"), bd("0.2")));
        assertEquals("dormant", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.2"), bd("0.2"), bd("0.5")));
        assertEquals("loyal", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.5"), bd("0.8"), bd("0.8")));
        assertEquals("potential", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.5"), bd("0.5"), bd("0.5")));
    }

    @Test
    void RFM_阈值边界_高含等于低含等于() {
        assertEquals("champion", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.7"), bd("0.7"), bd("0.7")), "0.7 算高");
        assertEquals("at_risk", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.7"), bd("0.5"), bd("0.3")), "0.3 算低");
        assertEquals("dormant", PartnerAnalyticsCalc.rfmSegmentOf(bd("0.3"), bd("0.3"), bd("0.5")));
    }

    @Test
    void 强度分档_80与60边界() {
        assertEquals("strong", PartnerAnalyticsCalc.strengthLevelOf(80));
        assertEquals("medium", PartnerAnalyticsCalc.strengthLevelOf(79));
        assertEquals("medium", PartnerAnalyticsCalc.strengthLevelOf(60));
        assertEquals("weak", PartnerAnalyticsCalc.strengthLevelOf(59));
    }

    @Test
    void 强度分_默认占位与显式绩效互动() {
        assertEquals(83, PartnerAnalyticsCalc.strengthScoreOf(bd("4860"), 42, null, null),
                "无记分卡绩效 70、无互动 60 → round(97.2×0.34+92.4×0.26+70×0.22+60×0.18)=83");
        assertEquals(91, PartnerAnalyticsCalc.strengthScoreOf(bd("4860"), 42, bd("90"), bd("80")),
                "round(33.048+24.024+19.8+14.4)=91");
        assertEquals(100, PartnerAnalyticsCalc.strengthScoreOf(bd("99999"), 999, bd("100"), bd("100")),
                "amountPart/orderPart 各 cap100 → round(34+26+22+18)=100");
    }

    @Test
    void 集中度等级_严格大于边界() {
        assertEquals("normal", PartnerAnalyticsCalc.concentrationLevelOf(bd("0.3")), "0.3 不 >0.3");
        assertEquals("alert", PartnerAnalyticsCalc.concentrationLevelOf(bd("0.31")));
        assertEquals("alert", PartnerAnalyticsCalc.concentrationLevelOf(bd("0.4")), "0.4 不 >0.4");
        assertEquals("critical", PartnerAnalyticsCalc.concentrationLevelOf(bd("0.41")));
    }

    @Test
    void 对标评价_阈值判定序() {
        assertEquals("显著优于同类", PartnerAnalyticsCalc.peerVerdict(bd("1.3")));
        assertEquals("略优于同类", PartnerAnalyticsCalc.peerVerdict(bd("1.29")));
        assertEquals("略优于同类", PartnerAnalyticsCalc.peerVerdict(bd("1.1")));
        assertEquals("与同类持平", PartnerAnalyticsCalc.peerVerdict(bd("1.09")));
        assertEquals("与同类持平", PartnerAnalyticsCalc.peerVerdict(bd("0.91")));
        assertEquals("略低于同类", PartnerAnalyticsCalc.peerVerdict(bd("0.9")));
        assertEquals("略低于同类", PartnerAnalyticsCalc.peerVerdict(bd("0.71")));
        assertEquals("明显低于同类", PartnerAnalyticsCalc.peerVerdict(bd("0.7")));
    }

    @Test
    void 中位数_奇偶与四舍五入() {
        assertEquals(20, PartnerAnalyticsCalc.medianInt(List.of(30, 10, 20)));
        assertEquals(25, PartnerAnalyticsCalc.medianInt(List.of(10, 20, 30, 40)));
        assertEquals(26, PartnerAnalyticsCalc.medianInt(List.of(10, 20, 31, 40)), "(20+31)/2=25.5 → 26");
        assertEquals(0, PartnerAnalyticsCalc.medianContribution(List.of()).signum());
        assertEquals(0, PartnerAnalyticsCalc.medianContribution(List.of(bd("1000"), bd("3980"), bd("4860")))
                .compareTo(bd("3980")));
        assertEquals(0, PartnerAnalyticsCalc.medianContribution(List.of(bd("1000"), bd("2000"), bd("3000"), bd("4000")))
                .compareTo(bd("2500")));
        assertEquals(0, PartnerAnalyticsCalc.medianContribution(List.of(bd("1000"), bd("2000"), bd("3001"), bd("4000")))
                .compareTo(bd("2501")), "(2000+3001)/2=2500.5 → 2501");
    }

    @Test
    void 归一化_最大值为一且至少为一() {
        List<BigDecimal> n = PartnerAnalyticsCalc.normalize(List.of(bd("4860"), bd("3980"), bd("1000")));
        assertEquals(0, n.get(0).compareTo(BigDecimal.ONE));
        assertEquals(0, n.get(1).compareTo(bd("0.818930")));
        assertEquals(0, n.get(2).compareTo(bd("0.205761")));
        List<BigDecimal> small = PartnerAnalyticsCalc.normalize(List.of(bd("0.5"), bd("0.2")));
        assertEquals(0, small.get(0).compareTo(bd("0.5")), "max 至少 1，小值不被放大");
        assertEquals(0, small.get(1).compareTo(bd("0.2")));
    }

    @Test
    void 风险分_各分支与无异常项() {
        assertEquals(0, PartnerAnalyticsCalc.riskScoreOf(null, null, 0).score());
        assertEquals(List.of("无异常项"), PartnerAnalyticsCalc.riskScoreOf(null, null, 0).items());
        assertEquals(10, PartnerAnalyticsCalc.riskScoreOf(master(10, "qualified"), null, 0).score());

        PartnerAnalyticsCalc.RiskResult frozen = PartnerAnalyticsCalc.riskScoreOf(master(10, "frozen"), null, 0);
        assertEquals(80, frozen.score());
        assertEquals(List.of("主档状态为 已冻结"), frozen.items());
        assertEquals(List.of("主档状态为 黑名单"), PartnerAnalyticsCalc.riskScoreOf(master(10, "blacklisted"), null, 0).items());

        FePartnerFinance riskFin = new FePartnerFinance().setLevel("risk").setIssues(List.of("资产负债率 90.0%，已超 85% 高风险线"));
        PartnerAnalyticsCalc.RiskResult finRisk = PartnerAnalyticsCalc.riskScoreOf(master(10, "qualified"), riskFin, 0);
        assertEquals(75, finRisk.score());
        assertTrue(finRisk.items().contains("资产负债率 90.0%，已超 85% 高风险线"));
        assertEquals(55, PartnerAnalyticsCalc.riskScoreOf(master(10, "qualified"),
                new FePartnerFinance().setLevel("warn").setIssues(List.of("审计意见为「保留意见」")), 0).score());

        PartnerAnalyticsCalc.RiskResult overdue = PartnerAnalyticsCalc.riskScoreOf(master(10, "qualified"), null, 2);
        assertEquals(60, overdue.score());
        assertEquals(List.of("存在 2 项逾期复审"), overdue.items());
        assertEquals(100, PartnerAnalyticsCalc.riskScoreOf(master(100, "frozen"), null, 0).score(), "cap100");
    }

    @Test
    void 角色解析_合法与兜底() {
        assertEquals(List.of("supplier", "dealer"),
                PartnerAnalyticsCalc.readRoles("[{\"type\":\"supplier\",\"grade\":\"A\"},{\"type\":\"dealer\"}]"));
        assertTrue(PartnerAnalyticsCalc.readRoles(null).isEmpty());
        assertTrue(PartnerAnalyticsCalc.readRoles("  ").isEmpty());
        assertTrue(PartnerAnalyticsCalc.readRoles("not-json").isEmpty());
        assertEquals("供应商", PartnerAnalyticsCalc.roleLabelOf("supplier"));
        assertEquals("ISV", PartnerAnalyticsCalc.roleLabelOf("isv"));
        assertEquals("unknown", PartnerAnalyticsCalc.roleLabelOf("unknown"));
    }

    // ==================== 测试辅助 ====================

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    private static FePartner master(int riskScore, String status) {
        return new FePartner().setId(9001L).setRiskScore(riskScore).setStatus(status);
    }
}