package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.impl.TenderPortalSupplierServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementTodoSupport;
import org.flowengine.partner.procurement.application.view.OpenLotView;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.flowengine.partner.procurement.application.view.SupplierBidView;
import org.flowengine.partner.procurement.application.view.SupplierDepositView;
import org.flowengine.partner.procurement.application.view.SupplierRegistrationView;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 供应商工作台契约口径测试（契约 06 卷 §6.6，P8 身份隔离）。
 * 20261117-chenweihua：钉住按 supplierId 服务端过滤（A 查 B 返回空）、channel 转文案、保证金经报名关联、
 * 品类准入 + 黑名单判定 eligible 与文案、预算只给 budgetHint、待办委托派生支撑。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderPortalSupplierServiceImplTest {

    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderDepositRepository depositRepo = mock(FeTenderDepositRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final ProcurementTodoSupport todoSupport = mock(ProcurementTodoSupport.class);
    private final TenderPortalSupplierServiceImpl service = new TenderPortalSupplierServiceImpl(
            registrationRepo, bidRepo, depositRepo, lotRepo, projectRepo, supplierRepo, todoSupport);

    @Test
    void 报名_channel转文案_保证金经报名关联() {
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setProjectId(95001L).setLotId(95101L)
                        .setStatus("qualified").setChannel("invited").setAppliedAt("2026-10-01 10:00:00"),
                new FeTenderRegistration().setId(95502L).setProjectId(95001L).setLotId(95101L)
                        .setStatus("applied").setChannel("public").setAppliedAt("2026-10-02 10:00:00")));
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setName("华东电气采购项目")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setTitle("标段一")));
        when(depositRepo.selectByRegistrationId(95501L)).thenReturn(List.of(
                new FeTenderDeposit().setStatus("paid").setAmount(new BigDecimal("20"))
                        .setCapRatio(new BigDecimal("0.02"))));
        when(depositRepo.selectByRegistrationId(95502L)).thenReturn(List.of());
        PageResult<SupplierRegistrationView> page = service.registrations(1, 10, 95301L);
        assertEquals(2, page.getTotal());
        SupplierRegistrationView invited = page.getRows().get(0);
        assertEquals("95501", invited.getRegistrationId());
        assertEquals("定向邀请", invited.getChannel());
        assertEquals("paid", invited.getDepositStatus());
        assertEquals(0, new BigDecimal("20").compareTo(invited.getDepositAmount()));
        assertEquals(0, new BigDecimal("0.02").compareTo(invited.getDepositCapRatio()));
        assertEquals("华东电气采购项目", invited.getProjectName());
        assertEquals("标段一", invited.getLotTitle());
        SupplierRegistrationView open = page.getRows().get(1);
        assertEquals("公开报名", open.getChannel());
        assertEquals("unpaid", open.getDepositStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(open.getDepositAmount()));
    }

    @Test
    void 身份隔离_A查B返回空() {
        when(registrationRepo.selectBySupplierId(95302L)).thenReturn(List.of());
        when(projectRepo.selectAll()).thenReturn(List.of());
        when(lotRepo.selectAll()).thenReturn(List.of());
        assertEquals(0, service.registrations(1, 10, 95302L).getTotal());
        // 空主体不查投标库
        assertEquals(0, service.bids(1, 10, null).getTotal());
        assertEquals(0, service.registrations(1, 10, null).getTotal());
    }

    @Test
    void 投标_版本与报价与澄清() {
        when(bidRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderBid().setId(95701L).setProjectId(95001L).setLotId(95101L)
                        .setStatus("submitted").setVersion(2).setQuoteAmount(new BigDecimal("750"))
                        .setTechFile("tech.pdf").setBizFile("biz.pdf").setSubmittedAt("2026-10-10 10:00:00")
                        .setClarifications("[{\"round\":1,\"question\":\"问\",\"answer\":\"答\"}]")));
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setName("华东电气采购项目")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setTitle("标段一")));
        PageResult<SupplierBidView> page = service.bids(1, 10, 95301L);
        assertEquals(1, page.getTotal());
        SupplierBidView bid = page.getRows().get(0);
        assertEquals("95701", bid.getBidId());
        assertEquals(2, bid.getVersion());
        assertEquals(0, new BigDecimal("750").compareTo(bid.getQuoteAmount()));
        assertEquals("tech.pdf", bid.getTechFile());
        assertEquals(1, bid.getClarifications().size());
        assertEquals("submitted", bid.getStatus());
    }

    @Test
    void 保证金_只聚合本人报名关联() {
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setProjectId(95001L).setLotId(95101L)));
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setName("华东电气采购项目")));
        when(depositRepo.selectAll()).thenReturn(List.of(
                new FeTenderDeposit().setId(95601L).setRegistrationId(95501L).setMethod("transfer")
                        .setAmount(new BigDecimal("20")).setCapRatio(new BigDecimal("0.02")).setStatus("verified")
                        .setPaidAt("2026-10-05 10:00:00").setRefundDueAt("2026-12-01").setInterest(new BigDecimal("0.0100")),
                new FeTenderDeposit().setId(95602L).setRegistrationId(99999L).setStatus("paid")));
        PageResult<SupplierDepositView> page = service.deposits(1, 10, 95301L);
        assertEquals(1, page.getTotal());
        SupplierDepositView deposit = page.getRows().get(0);
        assertEquals("95601", deposit.getDepositId());
        assertEquals("95501", deposit.getRegistrationId());
        assertEquals("95101", deposit.getLotId());
        assertEquals("transfer", deposit.getMethod());
        assertEquals("verified", deposit.getStatus());
        assertEquals("2026-12-01", deposit.getRefundDueAt());
        assertEquals(0, new BigDecimal("0.0100").compareTo(deposit.getInterest()));
        assertEquals("华东电气采购项目", deposit.getProjectName());
    }

    @Test
    void 可参与标段_品类准入与已报名标记() {
        when(supplierRepo.selectById(95301L)).thenReturn(new FeTenderSupplier().setId(95301L)
                .setCategories("[\"goods_operating\"]").setBlacklisted(false));
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of(
                new FeTenderRegistration().setId(95501L).setLotId(95101L)));
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setName("华东电气采购项目").setCategory("goods_operating"),
                new FeTenderProject().setId(95002L).setName("南方服务采购").setCategory("service_operating")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setProjectId(95001L).setLotNo("LOT-001").setTitle("标段一")
                        .setBudget(new BigDecimal("1200")).setRegisterDeadline("2026-11-20 09:00:00")
                        .setBidDeadline("2026-11-25 09:00:00"),
                new FeTenderLot().setId(95102L).setProjectId(95002L).setTitle("标段二")
                        .setBudget(new BigDecimal("500"))));
        PageResult<OpenLotView> page = service.openLots(1, 10, 95301L);
        assertEquals(2, page.getTotal());
        OpenLotView eligible = page.getRows().get(0);
        assertTrue(eligible.getEligible());
        assertTrue(eligible.getRegistered());
        assertNull(eligible.getIneligibleReason());
        assertEquals("1000 万元以上", eligible.getBudgetHint());
        assertEquals("经营货物", eligible.getCategoryName());
        OpenLotView ineligible = page.getRows().get(1);
        assertFalse(ineligible.getEligible());
        assertFalse(ineligible.getRegistered());
        assertEquals("不覆盖该项目的品类准入范围", ineligible.getIneligibleReason());
        assertEquals("300–1000 万元", ineligible.getBudgetHint());
    }

    @Test
    void 可参与标段_黑名单一票否决() {
        when(supplierRepo.selectById(95312L)).thenReturn(new FeTenderSupplier().setId(95312L)
                .setCategories("[\"goods_operating\"]").setBlacklisted(true));
        when(registrationRepo.selectBySupplierId(95312L)).thenReturn(List.of());
        when(projectRepo.selectAll()).thenReturn(List.of(
                new FeTenderProject().setId(95001L).setCategory("goods_operating")));
        when(lotRepo.selectAll()).thenReturn(List.of(
                new FeTenderLot().setId(95101L).setProjectId(95001L).setBudget(new BigDecimal("100"))));
        OpenLotView lot = service.openLots(1, 10, 95312L).getRows().get(0);
        assertFalse(lot.getEligible());
        assertEquals("该供应商在风险黑名单内", lot.getIneligibleReason());
    }

    @Test
    void 待办_委托派生支撑() {
        when(todoSupport.supplierTodos(95301L)).thenReturn(List.of(
                new PendingTodo().setId("td-sup-qualify-95501").setStatus("open")));
        PageResult<PendingTodo> page = service.todos(1, 10, 95301L);
        assertEquals(1, page.getTotal());
        assertEquals("td-sup-qualify-95501", page.getRows().get(0).getId());
    }

    @Test
    void 分页_归一与上限() {
        when(registrationRepo.selectBySupplierId(95301L)).thenReturn(List.of());
        when(projectRepo.selectAll()).thenReturn(List.of());
        when(lotRepo.selectAll()).thenReturn(List.of());
        service.registrations(0, 0, 95301L);
        PageResult<SupplierRegistrationView> page = service.registrations(2, 9999, 95301L);
        assertEquals(2, page.getPageNum());
        assertEquals(500, page.getPageSize());
    }
}
