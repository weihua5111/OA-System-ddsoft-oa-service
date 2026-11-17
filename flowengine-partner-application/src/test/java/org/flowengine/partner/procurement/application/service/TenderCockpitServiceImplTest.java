package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerIdentityRegisterRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.procurement.application.service.impl.TenderCockpitServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.CategoryMetric;
import org.flowengine.partner.procurement.application.view.CockpitSnapshot;
import org.flowengine.partner.procurement.application.view.LabelValue;
import org.flowengine.partner.procurement.application.view.MetricDef;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.TrendPoint;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderExpertRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购驾驶舱契约口径测试（契约 06 卷 §6.7）。
 * 20261117-chenweihua：钉住快照 8 组一次算全、字典 28 项、漏斗累计口径、五分类分布、
 * 节约率用限价、avgEvalDays 用真实报告时间、avgPublicityDays 无数据回退 3、报价离散度只统计 ≥2 家、
 * top5 返回供应商名称、identity 六项来自 identity 族 + 派生待办逾期计数。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderCockpitServiceImplTest {

    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderOpeningRepository openingRepo = mock(FeTenderOpeningRepository.class);
    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderExpertRepository expertRepo = mock(FeTenderExpertRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final FePartnerIdentityRegisterRepository identityRegisterRepo = mock(FePartnerIdentityRegisterRepository.class);
    private final FePartnerRepository partnerRepo = mock(FePartnerRepository.class);
    private final ProcurementTodoSupport todoSupport = mock(ProcurementTodoSupport.class);
    private final TenderCockpitServiceImpl service = new TenderCockpitServiceImpl(
            projectRepo, lotRepo, awardRepo, registrationRepo, bidRepo, openingRepo, evaluationRepo,
            supplierRepo, expertRepo, auditRepo, identityRegisterRepo, partnerRepo, todoSupport);

    @Test
    void 指标字典_28项_key唯一() {
        List<MetricDef> dictionary = service.dictionary();
        assertEquals(28, dictionary.size());
        Set<String> keys = new HashSet<>();
        for (MetricDef def : dictionary) {
            assertTrue(keys.add(def.getKey()), "重复 key: " + def.getKey());
        }
        assertEquals("online_count", dictionary.get(0).getKey());
        assertEquals("audit_blocked", dictionary.get(27).getKey());
        MetricDef depositOverdue = dictionary.stream()
                .filter(d -> "deposit_overdue".equals(d.getKey())).findFirst().orElseThrow();
        assertEquals("保证金逾期未退", depositOverdue.getName());
        assertEquals("履约与结算", depositOverdue.getGroup());
    }

    @Test
    void 阶段漏斗_累计口径() {
        when(projectRepo.selectAll()).thenReturn(List.of(
                project(95001L, "planning"), project(95002L, "bidding"), project(95003L, "awarded"),
                project(95004L, "cancelled"), project(95005L, "draft")));
        List<LabelValue> funnel = service.stageFunnel();
        assertEquals(8, funnel.size());
        assertEquals("立项", funnel.get(0).getLabel());
        assertEquals(3, funnel.get(0).getValue());
        assertEquals(2, funnel.get(1).getValue());
        assertEquals(2, funnel.get(2).getValue());
        assertEquals(2, funnel.get(3).getValue());
        assertEquals(1, funnel.get(4).getValue());
        assertEquals(1, funnel.get(5).getValue());
        assertEquals("公示", funnel.get(6).getLabel());
        assertEquals(1, funnel.get(6).getValue());
        assertEquals("定标", funnel.get(7).getLabel());
        assertEquals(1, funnel.get(7).getValue());
    }

    @Test
    void 五分类分布_固定顺序与中文标签() {
        when(projectRepo.selectAll()).thenReturn(List.of(
                project(95001L, "bidding").setCategory("goods_operating"),
                project(95002L, "bidding").setCategory("goods_operating"),
                project(95003L, "awarded").setCategory("construction_engineering")));
        List<LabelValue> distribution = service.categoryDistribution();
        assertEquals(5, distribution.size());
        assertEquals("经营货物", distribution.get(0).getLabel());
        assertEquals(2, distribution.get(0).getValue());
        assertEquals("经营服务", distribution.get(1).getLabel());
        assertEquals(0, distribution.get(1).getValue());
        assertEquals("工程货物", distribution.get(2).getLabel());
        assertEquals("工程服务", distribution.get(3).getLabel());
        assertEquals("工程施工", distribution.get(4).getLabel());
        assertEquals(1, distribution.get(4).getValue());
    }

    @Test
    void 快照_八组全量口径() {
        when(projectRepo.selectAll()).thenReturn(List.of(
                project(95001L, "published").setBudget(new BigDecimal("1000")).setOrgId("org-1")
                        .setCategory("goods_operating").setMethod("public_tender"),
                project(95002L, "bidding").setBudget(new BigDecimal("500")).setOrgId("org-1")
                        .setCategory("service_operating").setMethod("invited_tender"),
                project(95003L, "awarded").setBudget(new BigDecimal("800")).setOrgId("org-2")
                        .setCategory("goods_engineering").setMethod("single_source"),
                project(95004L, "draft").setBudget(new BigDecimal("200")).setOrgId("org-2")
                        .setCategory("construction_engineering").setMethod("competitive_negotiation"),
                project(95005L, "failed").setBudget(new BigDecimal("100")).setOrgId("org-1")
                        .setCategory("goods_operating").setMethod("public_tender")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setProjectId(95003L).setTitle("标段一")
                        .setCap(new BigDecimal("780")).setBudget(new BigDecimal("800"))
                        .setBidDeadline("2026-09-01 09:00:00"),
                new FeTenderLot().setId(95102L).setProjectId(95001L).setCap(new BigDecimal("1050"))
                        .setBudget(new BigDecimal("1000")).setBidDeadline("2026-11-20 09:00:00")));
        when(awardRepo.selectAll()).thenReturn(List.of(
                new FeTenderAward().setId(96001L).setProjectId(95003L).setLotId(95101L)
                        .setWinnerId(95301L).setSupplierName("华东电气").setAwardAmount(new BigDecimal("750"))
                        .setApprovedAt("2026-09-10 10:00:00").setPublicityStart("2026-09-11")
                        .setPublicityEnd("2026-09-14").setStatus("archived")
                        .setObjections("[{\"id\":\"obj-1\"}]")));
        when(registrationRepo.selectAll()).thenReturn(List.of(
                reg(95501L, 95301L, 95101L), reg(95502L, 95302L, 95101L),
                reg(95503L, 95301L, 95102L), reg(95504L, 95303L, 95102L)));
        when(bidRepo.selectAll()).thenReturn(List.of(
                bid(95701L, 95101L, "750"), bid(95702L, 95101L, "760"), bid(95703L, 95102L, "980")));
        when(openingRepo.selectAll()).thenReturn(List.of(
                new FeTenderOpening().setId(95801L).setLotId(95101L).setDisqualified("[{\"bidId\":\"95703\"}]")));
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                new FeTenderEvaluation().setId(95901L).setProjectId(95003L).setLotId(95101L)
                        .setStatus("reported").setMethod("comprehensive")
                        .setUpdateTime(LocalDateTime.of(2026, 9, 5, 16, 0))
                        .setCommittee("[{\"expertId\":\"95401\",\"avoided\":false},{\"expertId\":\"95402\",\"avoided\":true}]")
                        .setDeviations("[{\"expertId\":\"95402\",\"field\":\"total\",\"deviation\":0.162,\"level\":\"warn\"}]")
                        .setScores("[]")));
        when(supplierRepo.selectAll()).thenReturn(List.of(
                new FeTenderSupplier().setId(95301L).setName("华东电气").setBlacklisted(false),
                new FeTenderSupplier().setId(95302L).setName("南方电缆").setBlacklisted(true)));
        when(expertRepo.selectAll()).thenReturn(List.of(
                new FeTenderExpert().setId(95401L).setStatus("active"),
                new FeTenderExpert().setId(95402L).setStatus("idle"),
                new FeTenderExpert().setId(95403L).setStatus("disabled")));
        when(auditRepo.selectAll()).thenReturn(List.of(
                new FeTenderAudit().setResult("blocked"), new FeTenderAudit().setResult("blocked"),
                new FeTenderAudit().setResult("success")));
        stubIdentity(10, 6, 2, 1, 24);
        when(todoSupport.allTodos()).thenReturn(List.of(
                new PendingTodo().setStatus("open").setDueAt("2020-01-01 00:00:00"),
                new PendingTodo().setStatus("open").setDueAt("2099-01-01 00:00:00"),
                new PendingTodo().setStatus("closed").setDueAt("2020-01-01 00:00:00")));

        CockpitSnapshot snapshot = service.snapshot();

        // 总览：上线 published/registering/bidding；成交 publicity/awarded/closed；报备 draft/planning
        assertEquals(2, snapshot.getOverview().getOnlineCount());
        assertAmount("1500", snapshot.getOverview().getOnlineAmount());
        assertEquals(1, snapshot.getOverview().getDealCount());
        assertAmount("750", snapshot.getOverview().getDealAmount());
        assertEquals(1, snapshot.getOverview().getReportCount());
        assertAmount("200", snapshot.getOverview().getReportAmount());
        assertEquals(2, snapshot.getOverview().getBuyerCount());
        assertEquals(3, snapshot.getOverview().getSupplierCount());
        assertEquals(2, snapshot.getOverview().getExpertCount());
        assertEquals(3, snapshot.getOverview().getInProgressCount());

        // 五分类：成交额按项目类别归集
        List<CategoryMetric> categories = snapshot.getCategories();
        assertEquals(5, categories.size());
        assertEquals("goods_operating", categories.get(0).getKey());
        assertEquals(2, categories.get(0).getCount());
        assertAmount("0", categories.get(0).getAmount());
        assertEquals(1, categories.get(2).getCount());
        assertAmount("750", categories.get(2).getAmount());

        // 趋势：按定标月份升序
        List<TrendPoint> trend = snapshot.getTrend();
        assertEquals(1, trend.size());
        assertEquals("2026-09", trend.get(0).getMonth());
        assertEquals(1, trend.get(0).getCount());
        assertAmount("750", trend.get(0).getAmount());

        // 效率：覆盖率 1600/2600；节约率用限价 (780-750)/780；单一来源 800/2600
        assertAmount("0.6154", snapshot.getEfficiency().getTenderCoverage());
        assertAmount("0.0385", snapshot.getEfficiency().getSavingRate());
        assertAmount("30", snapshot.getEfficiency().getSavingAmount());
        assertAmount("2600", snapshot.getEfficiency().getTotalBudget());
        assertAmount("750", snapshot.getEfficiency().getAwardAmount());
        assertAmount("0.3077", snapshot.getEfficiency().getSingleSourceRate());

        // 流程：参与率 3/4；废标率 1/1；流标率 1/5；评标周期真实报告时间 4 天；公示 3 天
        assertEquals(4, snapshot.getProcess().getRegistrationCount());
        assertEquals(3, snapshot.getProcess().getBidCount());
        assertAmount("0.75", snapshot.getProcess().getBidParticipation());
        assertEquals(1, snapshot.getProcess().getOpenedCount());
        assertEquals(1, snapshot.getProcess().getDisqualifiedCount());
        assertAmount("1", snapshot.getProcess().getDiscardRate());
        assertEquals(1, snapshot.getProcess().getFailedCount());
        assertAmount("0.2", snapshot.getProcess().getFailedRate());
        assertEquals(4, snapshot.getProcess().getAvgEvalDays());
        assertEquals(3, snapshot.getProcess().getAvgPublicityDays());

        // 供应商：top5 名称取供应商名；newApproved 取 identity 族通过数
        assertEquals(2, snapshot.getSupplier().getTotal());
        assertEquals(1, snapshot.getSupplier().getBlacklisted());
        assertEquals(6, snapshot.getSupplier().getNewApproved());
        assertAmount("1", snapshot.getSupplier().getTop5Share());
        assertEquals(1, snapshot.getSupplier().getTop5().size());
        assertEquals("华东电气", snapshot.getSupplier().getTop5().get(0).getName());
        assertAmount("750", snapshot.getSupplier().getTop5().get(0).getAmount());

        // 风险：回避 1/2；偏离 1 条 warn；离散度仅 ≥2 家标段 [750,760] → 0.0066；拦截 2；异议 1
        assertEquals(1, snapshot.getRisk().getConflictHits());
        assertEquals(2, snapshot.getRisk().getExpertTotal());
        assertAmount("0.5", snapshot.getRisk().getConflictRate());
        assertEquals(1, snapshot.getRisk().getDeviationCount());
        assertEquals(1, snapshot.getRisk().getWarnCount());
        assertAmount("0.0066", snapshot.getRisk().getQuoteDispersion());
        assertEquals(2, snapshot.getRisk().getBlockedActions());
        assertEquals(1, snapshot.getRisk().getObjectionCount());

        // 身份：转化 6/10；驳回 (2+1)/10；账号=通过数；待办 open 2 逾期 1
        assertEquals(10, snapshot.getIdentity().getSubmitted());
        assertEquals(6, snapshot.getIdentity().getApproved());
        assertEquals(2, snapshot.getIdentity().getRejected());
        assertEquals(1, snapshot.getIdentity().getNeedsFix());
        assertAmount("0.6", snapshot.getIdentity().getConversion());
        assertAmount("0.3", snapshot.getIdentity().getRejectRate());
        assertEquals(6, snapshot.getIdentity().getAccounts());
        assertEquals(24, snapshot.getIdentity().getIdentities());
        assertEquals(2, snapshot.getIdentity().getOpenTodos());
        assertEquals(1, snapshot.getIdentity().getOverdueTodos());
    }

    @Test
    void 快照_空数据回退口径() {
        stubIdentity(0, 0, 0, 0, 0);
        CockpitSnapshot snapshot = service.snapshot();
        assertEquals(0, snapshot.getOverview().getOnlineCount());
        assertAmount("0", snapshot.getOverview().getOnlineAmount());
        assertEquals(5, snapshot.getCategories().size());
        assertTrue(snapshot.getTrend().isEmpty());
        assertAmount("0", snapshot.getEfficiency().getTenderCoverage());
        assertAmount("0", snapshot.getEfficiency().getSavingRate());
        // 无公示数据回退法定下限 3
        assertEquals(3, snapshot.getProcess().getAvgPublicityDays());
        assertEquals(0, snapshot.getProcess().getAvgEvalDays());
        assertTrue(snapshot.getSupplier().getTop5().isEmpty());
        assertAmount("0", snapshot.getRisk().getQuoteDispersion());
        assertEquals(0, snapshot.getIdentity().getOpenTodos());
        assertAmount("0", snapshot.getIdentity().getConversion());
    }

    @Test
    void 趋势_跳过无定标月份_按月升序聚合() {
        when(awardRepo.selectAll()).thenReturn(List.of(
                new FeTenderAward().setAwardAmount(new BigDecimal("100")).setApprovedAt("2026-10-05 10:00:00"),
                new FeTenderAward().setAwardAmount(new BigDecimal("200")).setApprovedAt("2026-09-01 10:00:00"),
                new FeTenderAward().setAwardAmount(new BigDecimal("999")).setApprovedAt(null),
                new FeTenderAward().setAwardAmount(new BigDecimal("50")).setApprovedAt("2026-10-20 10:00:00")));
        stubIdentity(0, 0, 0, 0, 0);
        List<TrendPoint> trend = service.snapshot().getTrend();
        assertEquals(2, trend.size());
        assertEquals("2026-09", trend.get(0).getMonth());
        assertEquals(1, trend.get(0).getCount());
        assertAmount("200", trend.get(0).getAmount());
        assertEquals("2026-10", trend.get(1).getMonth());
        assertEquals(2, trend.get(1).getCount());
        assertAmount("150", trend.get(1).getAmount());
    }

    @Test
    void 报价离散度_零报价与单家标段() {
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L), new FeTenderLot().setId(95102L)));
        when(bidRepo.selectAll()).thenReturn(List.of(
                bid(95701L, 95101L, "0"), bid(95702L, 95101L, "0"), bid(95703L, 95102L, "980")));
        stubIdentity(0, 0, 0, 0, 0);
        // 零均值标段离散度记 0；单家标段不参与统计
        assertAmount("0", service.snapshot().getRisk().getQuoteDispersion());
    }

    private void stubIdentity(long submitted, long approved, long rejected, long needsFix, long identities) {
        when(identityRegisterRepo.selectPage(eq(1), eq(1), isNull()))
                .thenReturn(PageResult.of(List.of(), submitted, 1, 1));
        when(identityRegisterRepo.selectPage(eq(1), eq(1), eq("approved")))
                .thenReturn(PageResult.of(List.of(), approved, 1, 1));
        when(identityRegisterRepo.selectPage(eq(1), eq(1), eq("rejected")))
                .thenReturn(PageResult.of(List.of(), rejected, 1, 1));
        when(identityRegisterRepo.selectPage(eq(1), eq(1), eq("needs_fix")))
                .thenReturn(PageResult.of(List.of(), needsFix, 1, 1));
        when(partnerRepo.selectPage(eq(1), eq(1), any(FePartnerQuery.class)))
                .thenReturn(PageResult.of(List.of(), identities, 1, 1));
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "期望 " + expected + " 实际 " + actual);
    }

    private static FeTenderProject project(Long id, String status) {
        return new FeTenderProject().setId(id).setStatus(status);
    }

    private static FeTenderRegistration reg(Long id, Long supplierId, Long lotId) {
        return new FeTenderRegistration().setId(id).setSupplierId(supplierId).setLotId(lotId);
    }

    private static FeTenderBid bid(Long id, Long lotId, String quote) {
        return new FeTenderBid().setId(id).setLotId(lotId).setQuoteAmount(new BigDecimal(quote));
    }
}
