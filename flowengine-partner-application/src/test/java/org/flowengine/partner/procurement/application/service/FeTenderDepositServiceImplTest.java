package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRefundCmd;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRegisterCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderDepositServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDepositRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 投标保证金应用服务契约口径测试（契约 06 卷 §6.5.2 缴纳/退还）。
 * 20261117-chenweihua：钉住缴纳五连守卫序、上限文案（估算价×2% 两位小数）、容差边界（恰上限+容差放行）、
 * capRatio 四位、退还三连守卫序（已退还/仅已核验）、利息 4 位。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderDepositServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderDepositRepository depositRepo = mock(FeTenderDepositRepository.class);
    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final FeTenderBidRepository supportBidRepo = mock(FeTenderBidRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, supportBidRepo);
    private final FeTenderDepositServiceImpl service =
            new FeTenderDepositServiceImpl(depositRepo, registrationRepo, projectRepo, auditSupport);

    // ==================== ① 缴纳守卫序 ====================

    @Test
    void 缴纳_五连守卫序与上限文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("报名记录不存在",
                    assertThrows(ServiceException.class, () -> service.register(null)).getMessage());

            when(registrationRepo.selectById(95501L)).thenReturn(
                    new FeTenderRegistration().setId(95501L).setProjectId(95001L));
            assertEquals("项目数据不完整",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, new BigDecimal("15")))).getMessage());

            when(projectRepo.selectById(95001L)).thenReturn(
                    new FeTenderProject().setId(95001L).setEstimate(new BigDecimal("1000")));
            assertEquals("保证金金额必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, null))).getMessage());
            assertEquals("保证金金额必须大于 0",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, BigDecimal.ZERO))).getMessage());
            assertEquals("保证金不得超过项目估算价的 2%（上限 20.00 万元）",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, new BigDecimal("20.01")))).getMessage());
            assertEquals("该报名未生成保证金记录",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, new BigDecimal("15")))).getMessage());
        }
    }

    @Test
    void 缴纳_容差边界放行() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            when(registrationRepo.selectById(95501L)).thenReturn(
                    new FeTenderRegistration().setId(95501L).setProjectId(95001L));
            when(projectRepo.selectById(95001L)).thenReturn(
                    new FeTenderProject().setId(95001L).setEstimate(new BigDecimal("1000")));
            // 20 + 0.0001 容差：恰等于上限+容差不触发上限拦截，走到「未生成保证金记录」证明上限校验已过
            assertEquals("该报名未生成保证金记录",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd(95501L, new BigDecimal("20.0001")))).getMessage());
        }
    }

    // ==================== ② 缴纳副作用 ====================

    @Test
    void 缴纳_金额两位与比例四位() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            when(registrationRepo.selectById(95501L)).thenReturn(
                    new FeTenderRegistration().setId(95501L).setProjectId(95001L));
            when(projectRepo.selectById(95001L)).thenReturn(
                    new FeTenderProject().setId(95001L).setEstimate(new BigDecimal("1000")));
            FeTenderDeposit deposit = new FeTenderDeposit().setId(95601L).setRegistrationId(95501L).setStatus("unpaid");
            when(depositRepo.selectByRegistrationId(95501L)).thenReturn(List.of(deposit));

            TenderDepositRegisterCmd cmd = registerCmd(95501L, new BigDecimal("15"));
            cmd.setMethod("transfer");
            cmd.setPaidAt("2026-11-17 09:00:00");
            FeTenderDeposit result = service.register(cmd);
            assertEquals("paid", result.getStatus());
            assertEquals(new BigDecimal("15.00"), result.getAmount());
            assertEquals(new BigDecimal("0.0150"), result.getCapRatio());
            assertEquals("transfer", result.getMethod());
            assertEquals("2026-11-17 09:00:00", result.getPaidAt());
            verify(depositRepo).update(deposit);

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("success", captor.getValue().getResult());
            assertEquals("缴纳保证金", captor.getValue().getAction());
        }
    }

    // ==================== ③ 退还 ====================

    @Test
    void 退还_三连守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("保证金记录不存在",
                    assertThrows(ServiceException.class, () -> service.refund(null)).getMessage());
            when(depositRepo.selectById(95601L)).thenReturn(
                    new FeTenderDeposit().setId(95601L).setStatus("refunded"));
            assertEquals("该保证金已退还",
                    assertThrows(ServiceException.class, () -> service.refund(refundCmd(95601L))).getMessage());
            when(depositRepo.selectById(95601L)).thenReturn(
                    new FeTenderDeposit().setId(95601L).setStatus("paid"));
            assertEquals("只有已核验的保证金可以退还",
                    assertThrows(ServiceException.class, () -> service.refund(refundCmd(95601L))).getMessage());
        }
    }

    @Test
    void 退还_利息四位与审计() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderDeposit deposit = new FeTenderDeposit().setId(95601L)
                    .setStatus("verified").setAmount(new BigDecimal("100"));
            when(depositRepo.selectById(95601L)).thenReturn(deposit);

            FeTenderDeposit result = service.refund(refundCmd(95601L));
            assertEquals("refunded", result.getStatus());
            assertEquals(new BigDecimal("0.0500"), result.getInterest());
            assertNotNull(result.getRefundedAt());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("buyer", captor.getValue().getRole());
            assertEquals("退还保证金", captor.getValue().getAction());
        }
    }

    // ==================== 测试辅助 ====================

    private static TenderDepositRegisterCmd registerCmd(Long registrationId, BigDecimal amount) {
        TenderDepositRegisterCmd cmd = new TenderDepositRegisterCmd();
        cmd.setRegistrationId(registrationId);
        cmd.setAmount(amount);
        return cmd;
    }

    private static TenderDepositRefundCmd refundCmd(Long depositId) {
        TenderDepositRefundCmd cmd = new TenderDepositRefundCmd();
        cmd.setDepositId(depositId);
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