package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderNoticePublishCmd;
import org.flowengine.partner.procurement.application.service.impl.FeTenderNoticeServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 招标公告应用服务契约口径测试（契约 06 卷 §6.5.2 发布公告）。
 * 20261117-chenweihua：钉住发布守卫序（公告不存在/仅草稿可发布）、candidate 类 publicityUntil=now+3 日、
 * 非 candidate 不写公示截止、blocked 审计先落、成功审计 role=buyer。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FeTenderNoticeServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;

    private final FeTenderNoticeRepository noticeRepo = mock(FeTenderNoticeRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final FeTenderBidRepository supportBidRepo = mock(FeTenderBidRepository.class);
    private final ProcurementAuditSupport auditSupport = new ProcurementAuditSupport(auditRepo, supportBidRepo);
    private final FeTenderNoticeServiceImpl service = new FeTenderNoticeServiceImpl(noticeRepo, auditSupport);

    // ==================== ① 发布守卫序 ====================

    @Test
    void 发布_守卫序与blocked审计() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("公告不存在",
                    assertThrows(ServiceException.class, () -> service.publish(null)).getMessage());
            assertEquals("公告不存在",
                    assertThrows(ServiceException.class, () -> service.publish(cmd(999999L))).getMessage());

            when(noticeRepo.selectById(95201L)).thenReturn(new FeTenderNotice().setId(95201L).setStatus("published"));
            assertEquals("只有草稿状态的公告可以发布",
                    assertThrows(ServiceException.class, () -> service.publish(cmd(95201L))).getMessage());

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo, org.mockito.Mockito.atLeastOnce()).insert(captor.capture());
            FeTenderAudit last = captor.getValue();
            assertEquals("blocked", last.getResult());
            assertEquals("buyer", last.getRole());
            assertEquals("发布公告", last.getAction());
        }
    }

    // ==================== ② 发布副作用 ====================

    @Test
    void 发布_草稿转published与审计() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderNotice notice = new FeTenderNotice().setId(95201L).setType("tender").setStatus("draft");
            when(noticeRepo.selectById(95201L)).thenReturn(notice);

            FeTenderNotice result = service.publish(cmd(95201L));
            assertEquals("published", result.getStatus());
            assertNotNull(result.getPublishAt());
            assertNull(result.getPublicityUntil(), "非 candidate 不写公示截止");
            verify(noticeRepo).update(notice);

            ArgumentCaptor<FeTenderAudit> captor = ArgumentCaptor.forClass(FeTenderAudit.class);
            verify(auditRepo).insert(captor.capture());
            assertEquals("success", captor.getValue().getResult());
            assertEquals("95201", captor.getValue().getTarget());
        }
    }

    @Test
    void 发布_candidate类公示截止三日() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FeTenderNotice notice = new FeTenderNotice().setId(95202L).setType("candidate").setStatus("draft");
            when(noticeRepo.selectById(95202L)).thenReturn(notice);

            FeTenderNotice result = service.publish(cmd(95202L));
            assertEquals(ProcurementTime.plusDays(3), result.getPublicityUntil());
        }
    }

    // ==================== ③ 主档 CRUD 与分页 ====================

    @Test
    void 主档_外壳文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("公告数据不能为空",
                    assertThrows(ServiceException.class, () -> service.createNotice(null)).getMessage());
            assertEquals("公告数据不能为空",
                    assertThrows(ServiceException.class, () -> service.updateNotice(new FeTenderNotice())).getMessage());
        }
    }

    @Test
    void 分页_归一与上限() {
        when(noticeRepo.selectPage(anyInt(), anyInt(), any(FeTenderNoticeQuery.class)))
                .thenReturn(PageResult.empty(1, 10));
        service.pageNotice(0, 0, null);
        verify(noticeRepo).selectPage(eq(1), eq(10), any(FeTenderNoticeQuery.class));
        service.pageNotice(3, 9999, null);
        verify(noticeRepo).selectPage(eq(3), eq(500), any(FeTenderNoticeQuery.class));
    }

    // ==================== 测试辅助 ====================

    private static TenderNoticePublishCmd cmd(Long noticeId) {
        TenderNoticePublishCmd cmd = new TenderNoticePublishCmd();
        cmd.setNoticeId(noticeId);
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