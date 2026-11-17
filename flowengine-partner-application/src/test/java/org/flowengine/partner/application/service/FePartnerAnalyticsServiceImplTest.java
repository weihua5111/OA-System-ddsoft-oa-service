package org.flowengine.partner.application.service;

import org.flowengine.partner.application.dto.PartnerAnalyticsDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationGroupDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationItemDTO;
import org.flowengine.partner.application.dto.PartnerPeerBenchmarkDTO;
import org.flowengine.partner.application.service.impl.FePartnerAnalyticsServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContribution;
import org.flowengine.partner.domain.repository.FePartnerContributionRepository;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerFinanceRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerScorecardRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 伙伴 360 分析应用服务契约口径测试（契约 05 卷 §5.10 analytics / 附录 A.100.24，真源 demo/analytics.ts）。
 * 20261116-chenweihua：钉住跨域装配（贡献为行键 + 主档/记分卡/互动/财务/复审批量 Map）、contribution 降序、
 * RFM 分层、强度/风险派生、concentrationRisk 实算（§5.13 裁决，非 demo stub false）、集中度分组、同角色对标中位数与评价。
 * 三家同角色 supplier 伙伴：甲 4860/乙 3980/丙 1000，无记分卡（绩效占位 70）无互动（占位 60）无财务（unknown）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerAnalyticsServiceImplTest {

    private static final String SUPPLIER = "[{\"type\":\"supplier\",\"grade\":\"A\"}]";

    private final FePartnerContributionRepository contributionRepo = mock(FePartnerContributionRepository.class);
    private final FePartnerRepository partnerRepo = mock(FePartnerRepository.class);
    private final FePartnerScorecardRepository scorecardRepo = mock(FePartnerScorecardRepository.class);
    private final FePartnerEngagementMetricRepository engagementRepo = mock(FePartnerEngagementMetricRepository.class);
    private final FePartnerReviewPlanRepository reviewRepo = mock(FePartnerReviewPlanRepository.class);
    private final FePartnerFinanceRepository financeRepo = mock(FePartnerFinanceRepository.class);
    private final FePartnerAnalyticsServiceImpl service = new FePartnerAnalyticsServiceImpl(
            contributionRepo, partnerRepo, scorecardRepo, engagementRepo, reviewRepo, financeRepo);

    @Test
    void 列表_贡献降序_RFM_集中度风险实算() {
        stubBase();
        PageResult<PartnerAnalyticsDTO> r = service.pageAnalytics(1, 10);
        assertEquals(3L, r.getTotal());
        assertEquals(List.of(9001L, 9002L, 9003L),
                r.getRows().stream().map(PartnerAnalyticsDTO::getPartnerId).toList());
        PartnerAnalyticsDTO p1 = r.getRows().get(0);
        assertEquals("甲", p1.getPartnerName());
        assertEquals("champion", p1.getSegment());
        assertEquals("dormant", r.getRows().get(2).getSegment());
        assertEquals(83, p1.getStrength().intValue(), "round(97.2×0.34 + 92.4×0.26 + 70×0.22 + 60×0.18) = 83");
        assertEquals("strong", p1.getStrengthLevel());
        assertEquals(10, p1.getRisk().intValue());
        assertEquals(List.of("无异常项"), p1.getRiskItems());
        assertNull(p1.getPerformanceScore(), "无记分卡 → null");
        assertEquals("unknown", p1.getFinanceLevel(), "无财务快照 → unknown");
        assertTrue(p1.getConcentrationRisk(), "supplier 占比 0.494 >0.3 → 集中度风险来源");
        assertFalse(r.getRows().get(2).getConcentrationRisk(), "丙占比 0.102 <0.3 → 非风险来源");
        assertEquals(0, p1.getContributionShare().compareTo(new BigDecimal("0.493902")));
    }

    @Test
    void 集中度_按角色分组_占比降序() {
        stubBase();
        List<PartnerConcentrationGroupDTO> groups = service.concentration();
        assertEquals(1, groups.size());
        PartnerConcentrationGroupDTO g = groups.get(0);
        assertEquals("supplier", g.getRole());
        assertEquals("供应商", g.getRoleLabel());
        assertEquals(3, g.getPartnerCount().intValue());
        assertEquals(0, g.getTotalAmount().compareTo(new BigDecimal("9840")));
        assertEquals(9001L, g.getTopPartnerId().longValue());
        assertEquals("critical", g.getLevel(), "最高占比 0.494 >0.4 → critical");
        assertEquals(List.of(9001L, 9002L, 9003L),
                g.getItems().stream().map(PartnerConcentrationItemDTO::getPartnerId).toList());
        assertEquals("critical", g.getItems().get(0).getLevel());
        assertEquals("critical", g.getItems().get(1).getLevel(), "乙占比 0.404 >0.4 → critical");
        assertEquals("normal", g.getItems().get(2).getLevel());
    }

    @Test
    void 对标_同角色中位数与评价() {
        stubBase();
        PartnerPeerBenchmarkDTO peer = service.peer(9001L);
        assertNotNull(peer);
        assertEquals(3, peer.getPeerCount().intValue());
        assertEquals(0, peer.getMedianContribution().compareTo(new BigDecimal("3980")));
        assertEquals(75, peer.getMedianStrength().intValue(), "强度 [83,75,36] 中位 75");
        assertEquals(20, peer.getMedianRisk().intValue(), "风险 [10,20,30] 中位 20");
        assertEquals(0, peer.getContributionRatio().compareTo(new BigDecimal("1.22")), "4860/3980≈1.2211 → 1.22");
        assertEquals("略优于同类", peer.getVerdict());
    }

    @Test
    void 对标_无角色返回null() {
        stubBase();
        assertNull(service.peer(9999L), "不在贡献列表/无角色 → null");
    }

    @Test
    void 列表_空贡献态() {
        when(contributionRepo.selectByPartnerIds(any())).thenReturn(List.of());
        PageResult<PartnerAnalyticsDTO> r = service.pageAnalytics(1, 10);
        assertEquals(0L, r.getTotal());
        assertTrue(r.getRows().isEmpty());
        assertTrue(service.concentration().isEmpty());
    }

    // ==================== 测试辅助 ====================

    /** 三家同角色 supplier 伙伴 + 四个辅助域空加载（无记分卡/互动/财务/复审） */
    private void stubBase() {
        when(contributionRepo.selectByPartnerIds(any())).thenReturn(List.of(
                contrib(9001L, "4860", "1264", 3, 42),
                contrib(9002L, "3980", "875", 5, 38),
                contrib(9003L, "1000", "100", 90, 5)));
        when(partnerRepo.selectByIds(any())).thenReturn(List.of(
                master(9001L, "甲", 10, "qualified"),
                master(9002L, "乙", 20, "qualified"),
                master(9003L, "丙", 30, "qualified")));
        when(scorecardRepo.selectPage(anyInt(), anyInt())).thenReturn(PageResult.of(List.of(), 0L, 1, 500));
        when(engagementRepo.selectByPartnerIds(any())).thenReturn(List.of());
        when(reviewRepo.selectByPartnerIds(any())).thenReturn(List.of());
        when(financeRepo.selectByPartnerIds(any())).thenReturn(List.of());
    }

    private static FePartnerContribution contrib(Long id, String amount, String profit, int days, int orders) {
        return new FePartnerContribution().setPartnerId(id).setAmount(new BigDecimal(amount))
                .setGrossProfit(new BigDecimal(profit)).setLastOrderDays(days).setOrders(orders);
    }

    private static FePartner master(Long id, String shortName, int riskScore, String status) {
        return new FePartner().setId(id).setShortName(shortName).setRiskScore(riskScore)
                .setStatus(status).setRoles(SUPPLIER);
    }
}