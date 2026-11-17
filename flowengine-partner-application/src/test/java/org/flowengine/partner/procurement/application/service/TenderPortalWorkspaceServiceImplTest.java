package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerCommissionRepository;
import org.flowengine.partner.domain.repository.FePartnerDealRegistrationRepository;
import org.flowengine.partner.domain.repository.FePartnerMarketingCampaignRepository;
import org.flowengine.partner.domain.repository.FePartnerPosImportRepository;
import org.flowengine.partner.domain.repository.FePartnerRebateSettlementRepository;
import org.flowengine.partner.domain.repository.FePartnerReconciliationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.flowengine.partner.domain.repository.FePartnerStockReportRepository;
import org.flowengine.partner.domain.repository.FePartnerTrainingRepository;
import org.flowengine.partner.procurement.application.service.impl.TenderPortalWorkspaceServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.DealerWorkspaceView;
import org.flowengine.partner.procurement.application.view.PartnerWorkspaceView;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 渠道商/生态伙伴工作台契约口径测试（契约 06 卷 §6.6）。
 * 20261117-chenweihua：id 源按 partnerId 下推（POS/促销 query.partnerId、工单 selectAlive）、
 * 名称源按 FePartner.name 经 selectByDealer/selectBySupplier/selectByPartner 精确名下推 DB
 * （新增向后兼容查询方法，不改既有端口签名；DB 侧已过滤，桩只返回该伙伴匹配行）、
 * grade 取授权等级、无授权 authStatus 未申请、待办空态、未知伙伴返回 null。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderPortalWorkspaceServiceImplTest {

    private final FePartnerRepository partnerRepo = mock(FePartnerRepository.class);
    private final FePartnerAuthorizationRepository authorizationRepo = mock(FePartnerAuthorizationRepository.class);
    private final FePartnerStockReportRepository stockReportRepo = mock(FePartnerStockReportRepository.class);
    private final FePartnerPosImportRepository posImportRepo = mock(FePartnerPosImportRepository.class);
    private final FePartnerMarketingCampaignRepository campaignRepo = mock(FePartnerMarketingCampaignRepository.class);
    private final FePartnerRebateSettlementRepository rebateRepo = mock(FePartnerRebateSettlementRepository.class);
    private final FePartnerReconciliationRepository reconciliationRepo = mock(FePartnerReconciliationRepository.class);
    private final FePartnerDealRegistrationRepository dealRepo = mock(FePartnerDealRegistrationRepository.class);
    private final FePartnerCommissionRepository commissionRepo = mock(FePartnerCommissionRepository.class);
    private final FePartnerServiceTicketRepository ticketRepo = mock(FePartnerServiceTicketRepository.class);
    private final FePartnerTrainingRepository trainingRepo = mock(FePartnerTrainingRepository.class);
    private final ProcurementTodoSupport todoSupport = mock(ProcurementTodoSupport.class);
    private final TenderPortalWorkspaceServiceImpl service = new TenderPortalWorkspaceServiceImpl(
            partnerRepo, authorizationRepo, stockReportRepo, posImportRepo, campaignRepo, rebateRepo,
            reconciliationRepo, dealRepo, commissionRepo, ticketRepo, trainingRepo, todoSupport);

    @Test
    void 渠道商工作台_id源与名称源过滤() {
        when(partnerRepo.selectById(9001L)).thenReturn(new FePartner().setId(9001L).setName("华东渠道"));
        when(authorizationRepo.selectByPartnerId(9001L)).thenReturn(List.of(
                new FePartnerAuthorization().setGrade("A").setStatus("active").setAuthNo("AUTH-001")));
        when(stockReportRepo.selectByDealer("华东渠道"))
                .thenReturn(List.of(
                        new FePartnerStockReport().setDealer("华东渠道").setPeriod("2026-10"),
                        new FePartnerStockReport().setDealer("华东渠道").setPeriod("2026-09")));
        when(posImportRepo.selectPage(eq(1), eq(500), any(FePartnerPosImportQuery.class)))
                .thenReturn(PageResult.of(List.of(
                        new FePartnerPosImport().setPartnerId(9001L),
                        new FePartnerPosImport().setPartnerId(9002L)), 2, 1, 500));
        when(campaignRepo.selectPage(eq(1), eq(500), any(FePartnerMarketingCampaignQuery.class)))
                .thenReturn(PageResult.of(List.of(
                        new FePartnerMarketingCampaign().setPartnerId(9001L)), 1, 1, 500));
        when(rebateRepo.selectByDealer("华东渠道"))
                .thenReturn(List.of(
                        new FePartnerRebateSettlement().setDealer("华东渠道").setStatus("pending"),
                        new FePartnerRebateSettlement().setDealer("华东渠道").setStatus("settled")));
        when(reconciliationRepo.selectBySupplier("华东渠道"))
                .thenReturn(List.of(
                        new FePartnerReconciliation().setSupplier("华东渠道")));
        DealerWorkspaceView view = service.dealerWorkspace(9001L);
        assertEquals("9001", view.getPartnerId());
        assertEquals("华东渠道", view.getPartnerName());
        assertEquals("A", view.getGrade());
        assertEquals("active", view.getAuthStatus());
        assertEquals("AUTH-001", view.getAuthNo());
        assertEquals(2, view.getStockReportCount());
        assertEquals("2026-10", view.getLastStockAt());
        assertEquals(1, view.getPosImportCount());
        assertEquals(1, view.getCampaignCount());
        assertEquals(1, view.getRebatePending());
        assertEquals(1, view.getStatementCount());
        assertTrue(view.getTodos().isEmpty());
    }

    @Test
    void 渠道商工作台_无授权未申请() {
        when(partnerRepo.selectById(9001L)).thenReturn(new FePartner().setId(9001L).setName("华东渠道"));
        when(authorizationRepo.selectByPartnerId(9001L)).thenReturn(List.of());
        when(stockReportRepo.selectByDealer("华东渠道")).thenReturn(List.of());
        when(posImportRepo.selectPage(eq(1), eq(500), any(FePartnerPosImportQuery.class)))
                .thenReturn(PageResult.of(List.of(), 0, 1, 500));
        when(campaignRepo.selectPage(eq(1), eq(500), any(FePartnerMarketingCampaignQuery.class)))
                .thenReturn(PageResult.of(List.of(), 0, 1, 500));
        when(rebateRepo.selectByDealer("华东渠道")).thenReturn(List.of());
        when(reconciliationRepo.selectBySupplier("华东渠道")).thenReturn(List.of());
        DealerWorkspaceView view = service.dealerWorkspace(9001L);
        assertEquals("", view.getGrade());
        assertEquals("未申请", view.getAuthStatus());
        assertEquals("", view.getAuthNo());
        assertEquals(0, view.getStockReportCount());
        assertEquals("", view.getLastStockAt());
    }

    @Test
    void 生态伙伴工作台_报备分润工单培训() {
        when(partnerRepo.selectById(9002L)).thenReturn(new FePartner().setId(9002L).setName("生态伙伴甲"));
        when(authorizationRepo.selectByPartnerId(9002L)).thenReturn(List.of());
        when(dealRepo.selectByPartner("生态伙伴甲"))
                .thenReturn(List.of(
                        new FePartnerDealRegistration().setPartner("生态伙伴甲")
                                .setCreateTime(LocalDateTime.of(2026, 10, 1, 10, 0)),
                        new FePartnerDealRegistration().setPartner("生态伙伴甲")
                                .setCreateTime(LocalDateTime.of(2026, 11, 1, 10, 0))));
        when(campaignRepo.selectPage(eq(1), eq(500), any(FePartnerMarketingCampaignQuery.class)))
                .thenReturn(PageResult.of(List.of(
                        new FePartnerMarketingCampaign().setPartnerId(9002L)), 1, 1, 500));
        when(commissionRepo.selectByPartner("生态伙伴甲"))
                .thenReturn(List.of(
                        new FePartnerCommission().setPartner("生态伙伴甲").setStatus("pending"),
                        new FePartnerCommission().setPartner("生态伙伴甲").setStatus("settled")));
        when(ticketRepo.selectAlive())
                .thenReturn(List.of(
                        new FePartnerServiceTicket().setPartnerId(9002L).setStatus("open"),
                        new FePartnerServiceTicket().setPartnerId(9002L).setStatus("closed"),
                        new FePartnerServiceTicket().setPartnerId(9001L).setStatus("open")));
        when(trainingRepo.selectByPartner("生态伙伴甲"))
                .thenReturn(List.of(
                        new FePartnerTraining().setPartner("生态伙伴甲").setCertified(true),
                        new FePartnerTraining().setPartner("生态伙伴甲").setCertified(false)));
        PartnerWorkspaceView view = service.partnerWorkspace(9002L);
        assertEquals("9002", view.getPartnerId());
        assertEquals("生态伙伴甲", view.getPartnerName());
        assertEquals("", view.getGrade());
        assertEquals(2, view.getDealCount());
        assertEquals("2026-11-01 10:00:00", view.getLastDealAt());
        assertEquals(1, view.getCampaignCount());
        assertEquals(2, view.getCommissionCount());
        assertEquals(1, view.getCommissionPending());
        assertEquals(1, view.getTicketOpen());
        assertEquals(1, view.getTrainingDone());
        assertTrue(view.getTodos().isEmpty());
    }

    @Test
    void 未知伙伴_返回null() {
        when(partnerRepo.selectById(999L)).thenReturn(null);
        assertNull(service.dealerWorkspace(999L));
        assertNull(service.partnerWorkspace(999L));
        assertNull(service.dealerWorkspace(null));
        assertNull(service.partnerWorkspace(null));
    }
}