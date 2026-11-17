package org.flowengine.partner.application.service;

import java.time.LocalDate;
import java.util.List;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerChangeImplementCmd;
import org.flowengine.partner.application.cmd.PartnerChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerChangeSubmitCmd;
import org.flowengine.partner.application.service.impl.FePartnerChangeRequestServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeRequestRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 伙伴变更请求单元测试（05 卷 §5.9 E6：提交守卫序＋伙伴名文案 / 审批 SoD＋状态守卫 / 实施守卫＋文案 / 分页）。
 * 20261116-chenweihua：仓储用 Mockito mock（无 version，不做乐观锁），仅 stub 各路径实际调用方法。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerChangeRequestServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long PARTNER_ID = 9001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FePartnerChangeRequestRepository changeRepo = mock(FePartnerChangeRequestRepository.class);
    private final FePartnerRepository partnerRepo = mock(FePartnerRepository.class);
    private final FePartnerChangeRequestServiceImpl service =
        new FePartnerChangeRequestServiceImpl(changeRepo, partnerRepo);

    // ==================== 分页 ====================

    @Test
    void pageChange_normalizesPaging() {
        when(changeRepo.selectPage(eq(1), eq(10), any()))
            .thenReturn(PageResult.of(List.of(), 0L, 1, 10));
        service.pageChange(0, 0, new FePartnerChangeRequestQuery());
        verify(changeRepo).selectPage(eq(1), eq(10), any());

        when(changeRepo.selectPage(eq(1), eq(500), any()))
            .thenReturn(PageResult.of(List.of(), 0L, 1, 500));
        service.pageChange(1, 9999, new FePartnerChangeRequestQuery());
        verify(changeRepo).selectPage(eq(1), eq(500), any());
    }

    // ==================== 提交 ====================

    @Test
    void submit_nullCmd_throws() {
        assertEquals("变更提交信息不能为空",
            assertThrows(ServiceException.class, () -> service.submit(null)).getMessage());
        verify(changeRepo, never()).insert(any());
    }

    @Test
    void submit_allMissing_joinsInOrder() {
        String msg = assertThrows(ServiceException.class,
            () -> service.submit(new PartnerChangeSubmitCmd())).getMessage();
        assertEquals("变更提交被拦截：请选择伙伴；请选择变更类型；请选择变更分类；请填写变更标题；请填写变更原因；请选择影响程度；请填写提交人", msg);
        verify(changeRepo, never()).insert(any());
    }

    @Test
    void submit_singleFieldGuards() {
        PartnerChangeSubmitCmd noPartner = validSubmitCmd();
        noPartner.setPartnerId(null);
        assertEquals("变更提交被拦截：请选择伙伴",
            assertThrows(ServiceException.class, () -> service.submit(noPartner)).getMessage());

        PartnerChangeSubmitCmd badType = validSubmitCmd();
        badType.setType("unknown");
        assertEquals("变更提交被拦截：请选择变更类型",
            assertThrows(ServiceException.class, () -> service.submit(badType)).getMessage());

        PartnerChangeSubmitCmd badImpact = validSubmitCmd();
        badImpact.setImpact("critical");
        assertEquals("变更提交被拦截：请选择影响程度",
            assertThrows(ServiceException.class, () -> service.submit(badImpact)).getMessage());

        PartnerChangeSubmitCmd noSubmitter = validSubmitCmd();
        noSubmitter.setSubmitter("  ");
        assertEquals("变更提交被拦截：请填写提交人",
            assertThrows(ServiceException.class, () -> service.submit(noSubmitter)).getMessage());

        verify(changeRepo, never()).insert(any());
    }

    @Test
    void submit_success_persistsAndReturnsPartnerNameText() {
        when(partnerRepo.selectById(PARTNER_ID))
            .thenReturn(new FePartner().setId(PARTNER_ID).setShortName("华鼎精密"));
        when(changeRepo.insert(any())).thenReturn(9241L);

        PartnerChangeSubmitCmd cmd = validSubmitCmd();
        cmd.setTitle("  联系人变更  ");
        String text;
        try (MockedStatic<LoginHelper> login = loginAs()) {
            text = service.submit(cmd);
        }

        assertEquals("变更已提交：华鼎精密 · 联系人变更，等待审批", text);
        ArgumentCaptor<FePartnerChangeRequest> captor = ArgumentCaptor.forClass(FePartnerChangeRequest.class);
        verify(changeRepo).insert(captor.capture());
        FePartnerChangeRequest saved = captor.getValue();
        assertEquals("pending", saved.getStatus());
        assertTrue(saved.getChangeNo().startsWith("CR-" + LocalDate.now().getYear() + "-"));
        assertEquals("联系人变更", saved.getTitle());
        assertEquals(LocalDate.now().toString(), saved.getSubmittedAt());
        assertEquals(PARTNER_ID, saved.getPartnerId());
        assertEquals("high", saved.getImpact());
        assertEquals("0", saved.getDelFlag());
        assertEquals("tester", saved.getCreateBy());
        assertNull(saved.getFieldName());
        assertNull(saved.getOldValue());
        assertNull(saved.getNewValue());
    }

    @Test
    void submit_partnerMissing_fallsBackToId() {
        when(partnerRepo.selectById(PARTNER_ID)).thenReturn(null);
        when(changeRepo.insert(any())).thenReturn(9242L);

        String text = service.submit(validSubmitCmd());
        assertEquals("变更已提交：9001 · 联系人变更，等待审批", text);
    }

    @Test
    void submit_partnerBlankShortName_fallsBackToId() {
        when(partnerRepo.selectById(PARTNER_ID))
            .thenReturn(new FePartner().setId(PARTNER_ID).setShortName("   "));
        when(changeRepo.insert(any())).thenReturn(9243L);

        String text = service.submit(validSubmitCmd());
        assertEquals("变更已提交：9001 · 联系人变更，等待审批", text);
    }

    // ==================== 审批 ====================

    @Test
    void review_notFoundOrNotPending_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(null);
        assertEquals("只有待审批的变更可以审批",
            assertThrows(ServiceException.class,
                () -> service.review(9241L, reviewCmd("approved", "王五", "同意"))).getMessage());

        when(changeRepo.selectById(9242L)).thenReturn(change("approved", "张三"));
        assertEquals("只有待审批的变更可以审批",
            assertThrows(ServiceException.class,
                () -> service.review(9242L, reviewCmd("approved", "王五", "同意"))).getMessage());
        verify(changeRepo, never()).update(any());
    }

    @Test
    void review_nullCmd_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        assertEquals("审批信息不能为空",
            assertThrows(ServiceException.class, () -> service.review(9241L, null)).getMessage());
    }

    @Test
    void review_badDecision_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        assertEquals("请选择审批结论",
            assertThrows(ServiceException.class,
                () -> service.review(9241L, reviewCmd("maybe", "王五", "意见"))).getMessage());
    }

    @Test
    void review_missingApproverAndOpinion_joins() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        String msg = assertThrows(ServiceException.class,
            () -> service.review(9241L, reviewCmd("approved", null, null))).getMessage();
        assertEquals("审批被拦截：请填写审批人；请填写审批意见", msg);
        verify(changeRepo, never()).update(any());
    }

    @Test
    void review_approverEqualsSubmitter_sodBlocked() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        assertEquals("审批被拦截：审批人不能与提交人相同（不相容职务分离）",
            assertThrows(ServiceException.class,
                () -> service.review(9241L, reviewCmd("approved", "张三", "同意"))).getMessage());
        verify(changeRepo, never()).update(any());
    }

    @Test
    void review_approveSuccess_setsStatusAndAudit() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        when(changeRepo.update(any())).thenReturn(1);

        service.review(9241L, reviewCmd("approved", " 王五 ", " 同意变更 "));

        ArgumentCaptor<FePartnerChangeRequest> captor = ArgumentCaptor.forClass(FePartnerChangeRequest.class);
        verify(changeRepo).update(captor.capture());
        FePartnerChangeRequest saved = captor.getValue();
        assertEquals("approved", saved.getStatus());
        assertEquals("王五", saved.getApprover());
        assertEquals("同意变更", saved.getOpinion());
        assertEquals(LocalDate.now().toString(), saved.getApprovedAt());
    }

    @Test
    void review_rejectSuccess_setsRejected() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        when(changeRepo.update(any())).thenReturn(1);

        service.review(9241L, reviewCmd("rejected", "王五", "依据不足"));

        ArgumentCaptor<FePartnerChangeRequest> captor = ArgumentCaptor.forClass(FePartnerChangeRequest.class);
        verify(changeRepo).update(captor.capture());
        assertEquals("rejected", captor.getValue().getStatus());
        assertEquals("依据不足", captor.getValue().getOpinion());
    }

    @Test
    void review_conflict_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        when(changeRepo.update(any())).thenReturn(0);
        assertEquals(CONFLICT_MSG,
            assertThrows(ServiceException.class,
                () -> service.review(9241L, reviewCmd("approved", "王五", "同意"))).getMessage());
    }

    // ==================== 实施 ====================

    @Test
    void implement_notApproved_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("pending", "张三"));
        assertEquals("只有已批准的变更可以实施",
            assertThrows(ServiceException.class,
                () -> service.implement(9241L, implementCmd())).getMessage());

        when(changeRepo.selectById(9242L)).thenReturn(null);
        assertEquals("只有已批准的变更可以实施",
            assertThrows(ServiceException.class,
                () -> service.implement(9242L, implementCmd())).getMessage());
        verify(changeRepo, never()).update(any());
    }

    @Test
    void implement_nullCmd_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("approved", "张三"));
        assertEquals("实施信息不能为空",
            assertThrows(ServiceException.class, () -> service.implement(9241L, null)).getMessage());
    }

    @Test
    void implement_allMissing_joinsInOrder() {
        when(changeRepo.selectById(9241L)).thenReturn(change("approved", "张三"));
        String msg = assertThrows(ServiceException.class,
            () -> service.implement(9241L, new PartnerChangeImplementCmd())).getMessage();
        assertEquals("实施被拦截：请选择生效日期；请填写实施说明；请填写实施人", msg);
        verify(changeRepo, never()).update(any());
    }

    @Test
    void implement_success_persistsAndReturnsText() {
        FePartnerChangeRequest c = change("approved", "张三");
        c.setChangeNo("CR-2026-0001");
        when(changeRepo.selectById(9241L)).thenReturn(c);
        when(changeRepo.update(any())).thenReturn(1);

        PartnerChangeImplementCmd cmd = implementCmd();
        cmd.setEffectiveDate("2026-11-20");
        String text = service.implement(9241L, cmd);

        assertEquals("变更 CR-2026-0001 已实施，生效日期 2026-11-20", text);
        ArgumentCaptor<FePartnerChangeRequest> captor = ArgumentCaptor.forClass(FePartnerChangeRequest.class);
        verify(changeRepo).update(captor.capture());
        FePartnerChangeRequest saved = captor.getValue();
        assertEquals("implemented", saved.getStatus());
        assertEquals("2026-11-20", saved.getEffectiveDate());
        assertEquals("已在 ERP 更新联系人", saved.getImplementNote());
        assertEquals(LocalDate.now().toString(), saved.getImplementedAt());
    }

    @Test
    void implement_conflict_throws() {
        when(changeRepo.selectById(9241L)).thenReturn(change("approved", "张三"));
        when(changeRepo.update(any())).thenReturn(0);
        assertEquals(CONFLICT_MSG,
            assertThrows(ServiceException.class, () -> service.implement(9241L, implementCmd())).getMessage());
    }

    // ==================== helpers ====================

    private PartnerChangeSubmitCmd validSubmitCmd() {
        return new PartnerChangeSubmitCmd()
            .setPartnerId(PARTNER_ID)
            .setType("info")
            .setCategory("basic")
            .setTitle("联系人变更")
            .setReason("对接人离职")
            .setImpact("high")
            .setSubmitter("张三");
    }

    private PartnerChangeReviewCmd reviewCmd(String decision, String approver, String opinion) {
        return new PartnerChangeReviewCmd()
            .setDecision(decision).setApprover(approver).setOpinion(opinion);
    }

    private PartnerChangeImplementCmd implementCmd() {
        return new PartnerChangeImplementCmd()
            .setEffectiveDate("2026-11-20")
            .setImplementNote("已在 ERP 更新联系人")
            .setOperator("李四");
    }

    private FePartnerChangeRequest change(String status, String submitter) {
        return new FePartnerChangeRequest()
            .setId(9241L)
            .setChangeNo("CR-2026-0001")
            .setPartnerId(PARTNER_ID)
            .setType("info")
            .setCategory("basic")
            .setTitle("联系人变更")
            .setReason("对接人离职")
            .setImpact("high")
            .setSubmitter(submitter)
            .setSubmittedAt(LocalDate.now().toString())
            .setStatus(status);
    }

    private MockedStatic<LoginHelper> loginAs() {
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
