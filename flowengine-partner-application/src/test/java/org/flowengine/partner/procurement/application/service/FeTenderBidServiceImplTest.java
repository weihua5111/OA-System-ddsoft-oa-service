package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderBidSubmitCmd;
import org.flowengine.partner.procurement.application.cmd.TenderBidWithdrawCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderBidServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 投标应用服务契约口径测试（契约 06 卷 §6.5.2 递交/撤回，P4 先落痕再报错）。
 * 20261117-chenweihua：钉住递交守卫序、逾期拒收（rejected + 拒收原因落库 + blocked 审计 + code500 文案）、
 * 报价两位、version 递增（oldVersion+1）、撤回仅截止前。
 * 20261117 审计回归：递交/撤回 update 返回 0（陈旧版本冲突）⇒ 固定文案 + blocked 审计 + 不递增版本（修复丢失更新）。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderBidServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String FUTURE = "2099-12-31 23:59:59";
    private static final String PAST = "2020-01-01 00:00:00";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, bidRepo);
    private final FeTenderBidServiceImpl service = new FeTenderBidServiceImpl(bidRepo, lotRepo, auditSupport);

    // ==================== ① 递交守卫序 ====================

    @Test
    void 递交_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("投标记录不存在",
                    assertThrows(ServiceException.class, () -> service.submit(null)).getMessage());

            when(bidRepo.selectById(95701L)).thenReturn(new FeTenderBid().setId(95701L).setLotId(95101L));
            assertEquals("标段数据不完整",
                    assertThrows(ServiceException.class, () -> service.submit(submitCmd(95701L))).getMessage());

            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(FUTURE));
            when(bidRepo.selectById(95701L)).thenReturn(
                    new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("withdrawn"));
            assertEquals("当前投标状态不允许递交",
                    assertThrows(ServiceException.class, () -> service.submit(submitCmd(95701L))).getMessage());
            when(bidRepo.selectById(95701L)).thenReturn(
                    new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("rejected"));
            assertEquals("当前投标状态不允许递交",
                    assertThrows(ServiceException.class, () -> service.submit(submitCmd(95701L))).getMessage());
        }
    }

    // ==================== ② 逾期拒收（P4） ====================

    @Test
    void 递交_逾期先落痕再报错() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderBid bid = new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("draft").setVersion(0);
            when(bidRepo.selectById(95701L)).thenReturn(bid);
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(PAST));

            assertEquals("已过投标截止时间，递交被拒收",
                    assertThrows(ServiceException.class, () -> service.submit(submitCmd(95701L))).getMessage());
            assertEquals("rejected", bid.getStatus(), "拒收状态须落库");
            assertEquals("已过投标截止时间（" + PAST + "），系统拒收", bid.getRejectReason());
            verify(bidRepo).update(bid);

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("blocked", captor.getValue().getResult());
            assertEquals("递交投标", captor.getValue().getAction());
        }
    }

    // ==================== ③ 递交成功 ====================

    @Test
    void 递交_报价两位与version递增() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderBid bid = new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("draft").setVersion(2);
            when(bidRepo.selectById(95701L)).thenReturn(bid);
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(FUTURE));
            when(bidRepo.update(bid)).thenReturn(1);

            TenderBidSubmitCmd cmd = submitCmd(95701L);
            cmd.setTechFile("技术标.pdf");
            cmd.setBizFile("商务标.pdf");
            cmd.setQuoteAmount(new BigDecimal("88.455"));
            FeTenderBid result = service.submit(cmd);
            assertEquals("submitted", result.getStatus());
            assertEquals(new BigDecimal("88.46"), result.getQuoteAmount());
            assertEquals("技术标.pdf", result.getTechFile());
            assertEquals("商务标.pdf", result.getBizFile());
            assertNotNull(result.getEncryptedAt());
            assertNotNull(result.getSubmittedAt());
            assertEquals(3, result.getVersion(), "version = oldVersion + 1");

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("success", captor.getValue().getResult());
            assertEquals("supplier", captor.getValue().getRole());
        }
    }

    // ==================== ④ 撤回 ====================

    @Test
    void 撤回_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("投标记录不存在",
                    assertThrows(ServiceException.class, () -> service.withdraw(null)).getMessage());
            when(bidRepo.selectById(95701L)).thenReturn(new FeTenderBid().setId(95701L).setLotId(95101L));
            assertEquals("标段数据不完整",
                    assertThrows(ServiceException.class, () -> service.withdraw(withdrawCmd(95701L))).getMessage());
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(PAST));
            assertEquals("已过投标截止时间，不能撤回",
                    assertThrows(ServiceException.class, () -> service.withdraw(withdrawCmd(95701L))).getMessage());
        }
    }

    @Test
    void 撤回_状态与version() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderBid bid = new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("submitted").setVersion(1);
            when(bidRepo.selectById(95701L)).thenReturn(bid);
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(FUTURE));
            when(bidRepo.update(bid)).thenReturn(1);

            FeTenderBid result = service.withdraw(withdrawCmd(95701L));
            assertEquals("withdrawn", result.getStatus());
            assertEquals(2, result.getVersion());
        }
    }

    // ==================== ⑤ 乐观锁冲突（回归：update 返回 0 不得报成功） ====================

    @Test
    void 递交_陈旧版本冲突报固定文案且不递增版本() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderBid bid = new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("draft").setVersion(2);
            when(bidRepo.selectById(95701L)).thenReturn(bid);
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(FUTURE));
            when(bidRepo.update(bid)).thenReturn(0);

            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.submit(submitCmd(95701L))).getMessage());
            assertEquals(2, bid.getVersion(), "冲突不得递增版本");
            verify(bidRepo).update(bid);

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("blocked", captor.getValue().getResult(), "冲突须落 blocked 而非 success");
            assertEquals("递交投标", captor.getValue().getAction());
        }
    }

    @Test
    void 撤回_陈旧版本冲突报固定文案且不递增版本() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderBid bid = new FeTenderBid().setId(95701L).setLotId(95101L).setStatus("submitted").setVersion(1);
            when(bidRepo.selectById(95701L)).thenReturn(bid);
            when(lotRepo.selectById(95101L)).thenReturn(new FeTenderLot().setId(95101L).setBidDeadline(FUTURE));
            when(bidRepo.update(bid)).thenReturn(0);

            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.withdraw(withdrawCmd(95701L))).getMessage());
            assertEquals(1, bid.getVersion(), "冲突不得递增版本");
            verify(bidRepo).update(bid);

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("blocked", captor.getValue().getResult(), "冲突须落 blocked 而非 success");
            assertEquals("撤回投标", captor.getValue().getAction());
        }
    }

    // ==================== 测试辅助 ====================

    private static TenderBidSubmitCmd submitCmd(Long bidId) {
        TenderBidSubmitCmd cmd = new TenderBidSubmitCmd();
        cmd.setBidId(bidId);
        return cmd;
    }

    private static TenderBidWithdrawCmd withdrawCmd(Long bidId) {
        TenderBidWithdrawCmd cmd = new TenderBidWithdrawCmd();
        cmd.setBidId(bidId);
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