package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.procurement.application.cmd.TenderAwardArchiveCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardHandoverCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardObjectCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderAwardServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderAwardHandover;
import org.flowengine.partner.procurement.domain.model.TenderObjection;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 定标与公示应用服务契约口径测试（契约 06 卷 §6.5.2 异议受理/公示归档/移交合同/移交订单）。
 * 20261117-chenweihua：钉住异议理由必填与追加、有异议禁归档、归档标段/项目联动 awarded、
 * 移交草稿 id 口径（HT-/PO-{lotId}-01）、合同移交归档而订单移交不改状态、handover 保留既有字段。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderAwardServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final FeTenderBidRepository supportBidRepo = mock(FeTenderBidRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, supportBidRepo);
    private final FeTenderAwardServiceImpl service =
            new FeTenderAwardServiceImpl(awardRepo, lotRepo, projectRepo, auditSupport);

    // ==================== ① 异议受理 ====================

    @Test
    void 异议_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("定标记录不存在",
                    assertThrows(ServiceException.class, () -> service.object(null)).getMessage());
            when(awardRepo.selectById(96001L)).thenReturn(new FeTenderAward().setId(96001L).setStatus("publicity"));
            assertEquals("异议必须写明理由",
                    assertThrows(ServiceException.class, () -> service.object(objectCmd(96001L, " "))).getMessage());
        }
    }

    @Test
    void 异议_追加与状态() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderAward award = new FeTenderAward().setId(96001L).setStatus("publicity").setObjections("[]");
            when(awardRepo.selectById(96001L)).thenReturn(award);

            FeTenderAward result = service.object(objectCmd(96001L, "对评审结果有异议，申请复核。"));
            assertEquals("objected", result.getStatus());
            List<TenderObjection> objections = ProcurementJsonText.readList(result.getObjections(), TenderObjection[].class);
            assertEquals(1, objections.size());
            assertEquals("对评审结果有异议，申请复核。", objections.get(0).getReason());
            assertNotNull(objections.get(0).getAt());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("supervisor", captor.getValue().getRole());
            assertEquals("异议受理", captor.getValue().getAction());
        }
    }

    // ==================== ② 公示归档 ====================

    @Test
    void 归档_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("定标记录不存在",
                    assertThrows(ServiceException.class, () -> service.archive(null)).getMessage());
            when(awardRepo.selectById(96001L)).thenReturn(new FeTenderAward().setId(96001L).setStatus("objected"));
            assertEquals("存在未处理的异议，不能归档",
                    assertThrows(ServiceException.class, () -> service.archive(archiveCmd(96001L))).getMessage());
        }
    }

    @Test
    void 归档_标段项目联动awarded() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderAward award = new FeTenderAward().setId(96001L).setLotId(95101L).setProjectId(95001L).setStatus("publicity");
            when(awardRepo.selectById(96001L)).thenReturn(award);
            FeTenderLot lot = new FeTenderLot().setId(95101L).setStatus("publicity");
            when(lotRepo.selectById(95101L)).thenReturn(lot);
            FeTenderProject project = new FeTenderProject().setId(95001L).setStatus("publicity");
            when(projectRepo.selectById(95001L)).thenReturn(project);

            FeTenderAward result = service.archive(archiveCmd(96001L));
            assertEquals("archived", result.getStatus());
            assertEquals("awarded", lot.getStatus());
            assertEquals("awarded", project.getStatus());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("buyer", captor.getValue().getRole());
            assertEquals("公示归档", captor.getValue().getAction());
        }
    }

    // ==================== ③ 移交合同 ====================

    @Test
    void 移交合同_未找到拦截() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("定标记录不存在",
                    assertThrows(ServiceException.class,
                            () -> service.handoverContract(handoverCmd(95101L))).getMessage());
        }
    }

    @Test
    void 移交合同_草稿id与归档() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderAward award = new FeTenderAward().setId(96001L).setLotId(95101L).setStatus("publicity");
            when(awardRepo.selectByLotId(95101L)).thenReturn(award);

            FeTenderAward result = service.handoverContract(handoverCmd(95101L));
            assertEquals("archived", result.getStatus());
            assertNotNull(result.getHandover());
            assertEquals("HT-95101-01", result.getHandover().getContractId());
            assertNotNull(result.getHandover().getAt());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("移交合同", captor.getValue().getAction());
        }
    }

    // ==================== ④ 移交订单 ====================

    @Test
    void 移交订单_不改状态且保留既有移交() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderAward award = new FeTenderAward().setId(96001L).setLotId(95101L).setStatus("archived");
            award.setHandover(new TenderAwardHandover().setContractId("HT-95101-01").setAt("2026-11-17 09:00:00"));
            when(awardRepo.selectByLotId(95101L)).thenReturn(award);

            FeTenderAward result = service.handoverOrder(handoverCmd(95101L));
            assertEquals("archived", result.getStatus(), "订单移交不改状态");
            assertEquals("PO-95101-01", result.getHandover().getOrderId());
            assertEquals("HT-95101-01", result.getHandover().getContractId(), "既有合同草稿 id 保留");
            assertEquals("2026-11-17 09:00:00", result.getHandover().getAt());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("移交订单", captor.getValue().getAction());
        }
    }

    // ==================== 测试辅助 ====================

    private static TenderAwardObjectCmd objectCmd(Long awardId, String reason) {
        TenderAwardObjectCmd cmd = new TenderAwardObjectCmd();
        cmd.setAwardId(awardId);
        cmd.setReason(reason);
        return cmd;
    }

    private static TenderAwardArchiveCmd archiveCmd(Long awardId) {
        TenderAwardArchiveCmd cmd = new TenderAwardArchiveCmd();
        cmd.setAwardId(awardId);
        return cmd;
    }

    private static TenderAwardHandoverCmd handoverCmd(Long lotId) {
        TenderAwardHandoverCmd cmd = new TenderAwardHandoverCmd();
        cmd.setLotId(lotId);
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