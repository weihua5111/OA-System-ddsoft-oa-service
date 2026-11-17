package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationApplyCmd;
import org.flowengine.partner.procurement.application.cmd.TenderRegistrationQualifyCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderRegistrationServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 投标报名应用服务契约口径测试（契约 06 卷 §6.5.2 报名/资格审查，真源 demo/procurement.ts）。
 * 20261117-chenweihua：钉住报名七连守卫序、缺省值（applied/public/默认材料）、保证金待缴记录联动、
 * 资格审查通过缺省结论 + 补建投标草稿（version 0，已有不重复）、不通过必填理由。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderRegistrationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String FUTURE = "2099-12-31 23:59:59";

    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderDepositRepository depositRepo = mock(FeTenderDepositRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, bidRepo);
    private final FeTenderRegistrationServiceImpl service = new FeTenderRegistrationServiceImpl(
            registrationRepo, lotRepo, projectRepo, supplierRepo, depositRepo, bidRepo, auditSupport);

    // ==================== ① 报名守卫序 ====================

    @Test
    void 报名_七连守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("标段不存在",
                    assertThrows(ServiceException.class, () -> service.apply(null)).getMessage());
            assertEquals("标段不存在",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            FeTenderLot lot = new FeTenderLot().setId(95101L).setProjectId(95001L).setRegisterDeadline(FUTURE);
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            assertEquals("项目数据不完整",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L).setCategory("goods"));
            assertEquals("供应商不存在",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            FeTenderSupplier supplier = new FeTenderSupplier().setId(95301L)
                    .setBlacklisted(true).setCategories("[\"goods\"]");
            when(supplierRepo.selectById(95301L)).thenReturn(supplier);
            assertEquals("该供应商在风险黑名单内，不能报名",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            supplier.setBlacklisted(false).setCategories("[\"services\"]");
            assertEquals("不覆盖该项目的品类准入范围",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            supplier.setCategories("[\"goods\"]");
            lot.setRegisterDeadline("2020-01-01 00:00:00");
            assertEquals("已过报名截止时间，不能报名",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());

            lot.setRegisterDeadline(FUTURE);
            when(registrationRepo.selectByLotIdAndSupplierId(95101L, 95301L))
                    .thenReturn(List.of(new FeTenderRegistration()));
            assertEquals("已报名该标段，请勿重复提交",
                    assertThrows(ServiceException.class, () -> service.apply(applyCmd(95101L, 95301L))).getMessage());
        }
    }

    // ==================== ② 报名副作用 ====================

    @Test
    void 报名_缺省值与保证金待缴联动() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            stubHappyPath();
            when(registrationRepo.insert(any(FeTenderRegistration.class))).thenAnswer(invocation -> {
                FeTenderRegistration entity = invocation.getArgument(0);
                entity.setId(95501L);
                return 1;
            });
            when(depositRepo.insert(any(FeTenderDeposit.class))).thenAnswer(invocation -> {
                FeTenderDeposit entity = invocation.getArgument(0);
                entity.setId(95601L);
                return 1;
            });

            FeTenderRegistration registration = service.apply(applyCmd(95101L, 95301L));
            assertEquals("applied", registration.getStatus());
            assertEquals("public", registration.getChannel());
            assertNotNull(registration.getAppliedAt());
            assertEquals(95601L, registration.getDepositId(), "报名回写保证金 id");
            List<String> documents = ProcurementJsonText.readList(registration.getDocuments(), String[].class);
            assertTrue(documents.contains("营业执照.pdf"));
            assertTrue(documents.contains("资质证书.pdf"));

            ArgumentCaptor<FeTenderDeposit> depositCaptor = ArgumentCaptor.forClass(FeTenderDeposit.class);
            verify(depositRepo).insert(depositCaptor.capture());
            FeTenderDeposit deposit = depositCaptor.getValue();
            assertEquals("unpaid", deposit.getStatus());
            assertEquals(95501L, deposit.getRegistrationId());
            assertEquals(0, deposit.getAmount().signum());

            ArgumentCaptor<FeTenderAudit> auditCaptor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(auditCaptor.capture());
            assertEquals("success", auditCaptor.getValue().getResult());
            assertEquals("supplier", auditCaptor.getValue().getRole());
            assertEquals("报名", auditCaptor.getValue().getAction());
        }
    }

    // ==================== ③ 资格审查 ====================

    @Test
    void 审查_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("报名记录不存在",
                    assertThrows(ServiceException.class, () -> service.qualify(null)).getMessage());
            when(registrationRepo.selectById(95501L)).thenReturn(new FeTenderRegistration().setId(95501L));
            assertEquals("资格不通过必须写明理由",
                    assertThrows(ServiceException.class,
                            () -> service.qualify(qualifyCmd(95501L, false, " "))).getMessage());
        }
    }

    @Test
    void 审查_通过缺省结论与补建投标草稿() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderRegistration registration = new FeTenderRegistration().setId(95501L)
                    .setProjectId(95001L).setLotId(95101L).setSupplierId(95301L).setStatus("applied");
            when(registrationRepo.selectById(95501L)).thenReturn(registration);

            FeTenderRegistration result = service.qualify(qualifyCmd(95501L, true, null));
            assertEquals("qualified", result.getStatus());
            assertEquals("资质齐全，符合品类准入要求", result.getQualifyResult());
            assertNull(result.getRejectReason());

            ArgumentCaptor<FeTenderBid> bidCaptor = ArgumentCaptor.forClass(FeTenderBid.class);
            verify(bidRepo).insert(bidCaptor.capture());
            FeTenderBid draft = bidCaptor.getValue();
            assertEquals("draft", draft.getStatus());
            assertEquals(0, draft.getVersion());
            assertEquals(95501L, draft.getRegistrationId());
            assertEquals(95301L, draft.getSupplierId());
        }
    }

    @Test
    void 审查_通过自定义结论与已有草稿不重复() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderRegistration registration = new FeTenderRegistration().setId(95501L).setStatus("applied");
            when(registrationRepo.selectById(95501L)).thenReturn(registration);
            when(bidRepo.selectByRegistrationId(95501L)).thenReturn(List.of(new FeTenderBid()));

            FeTenderRegistration result = service.qualify(qualifyCmd(95501L, true, "核验通过"));
            assertEquals("核验通过", result.getQualifyResult());
            verify(bidRepo, never()).insert(any(FeTenderBid.class));
        }
    }

    @Test
    void 审查_不通过记录理由() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderRegistration registration = new FeTenderRegistration().setId(95501L).setStatus("applied");
            when(registrationRepo.selectById(95501L)).thenReturn(registration);

            FeTenderRegistration result = service.qualify(qualifyCmd(95501L, false, "资质已过期"));
            assertEquals("rejected", result.getStatus());
            assertEquals("资质已过期", result.getRejectReason());
            assertNull(result.getQualifyResult());
            verify(bidRepo, never()).insert(any(FeTenderBid.class));
        }
    }

    // ==================== 测试辅助 ====================

    private void stubHappyPath() {
        when(lotRepo.selectById(95101L)).thenReturn(
                new FeTenderLot().setId(95101L).setProjectId(95001L).setRegisterDeadline(FUTURE));
        when(projectRepo.selectById(95001L)).thenReturn(new FeTenderProject().setId(95001L).setCategory("goods"));
        when(supplierRepo.selectById(95301L)).thenReturn(
                new FeTenderSupplier().setId(95301L).setBlacklisted(false).setCategories("[\"goods\"]"));
    }

    private static TenderRegistrationApplyCmd applyCmd(Long lotId, Long supplierId) {
        TenderRegistrationApplyCmd cmd = new TenderRegistrationApplyCmd();
        cmd.setLotId(lotId);
        cmd.setSupplierId(supplierId);
        return cmd;
    }

    private static TenderRegistrationQualifyCmd qualifyCmd(Long id, Boolean passed, String reason) {
        TenderRegistrationQualifyCmd cmd = new TenderRegistrationQualifyCmd();
        cmd.setId(id);
        cmd.setPassed(passed);
        cmd.setReason(reason);
        return cmd;
    }

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }
}