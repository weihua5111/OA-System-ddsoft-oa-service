package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.HrDocActionServiceImpl;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 单据状态机单测（覆盖清单 #2，action 端点服务路径）。
 * 钉住：draft→pending→approved 合法链；非法迁移零写入；approve/reject 服务端写审批人/时间/意见；
 * effect 不走此入口；乐观锁冲突整体拒绝且不留痕；状态变更留痕 entity=doc field=status。
 * effected 幂等由各 EffectService 承载（见对应生效服务单测）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrDocActionServiceImplTest {

    private static final Long DOC_ID = 8801L;
    private static final String OPERATOR = "9001";
    private static final String NICK = "人事专员";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrOnboardingRepository onboardingRepository;
    @Mock
    private HrRegularizationRepository regularizationRepository;
    @Mock
    private HrTransferRepository transferRepository;
    @Mock
    private HrOffboardingRepository offboardingRepository;
    @Mock
    private HrChangeLogService changeLogService;

    @InjectMocks
    private HrDocActionServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        // 登录上下文桩按用例实际触达取值（非法迁移路径不会取昵称），故用 lenient 避免误报未用桩
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        login.when(LoginHelper::getNickName).thenReturn(NICK);
        return login;
    }

    private HrOnboarding onboarding(String status) {
        HrOnboarding doc = new HrOnboarding();
        doc.setId(DOC_ID);
        doc.setApprovalStatus(status);
        doc.setRevision(2);
        return doc;
    }

    @Test
    void 提交_draft到pending_审计与留痕口径() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("draft");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(1);

            service.apply("onboarding", DOC_ID, "submit", null);

            ArgumentCaptor<HrOnboarding> saved = ArgumentCaptor.forClass(HrOnboarding.class);
            verify(onboardingRepository).updateById(saved.capture());
            assertEquals("pending", saved.getValue().getApprovalStatus());
            assertEquals(OPERATOR, saved.getValue().getUpdateBy(), "审计列必须是登录用户 id 字符串");
            assertNotNull(saved.getValue().getUpdateTime());

            ArgumentCaptor<HrChangeLogCmd> log = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(log.capture());
            assertEquals("doc", log.getValue().getEntity());
            assertEquals("status", log.getValue().getField());
            assertEquals("draft", log.getValue().getBefore());
            assertEquals("pending", log.getValue().getAfter());
            assertEquals(DOC_ID, log.getValue().getEntityId());
        }
    }

    @Test
    void 审批通过_pending到approved_服务端写审批人时间意见() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("pending");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(1);

            service.apply("onboarding", DOC_ID, "approve", "同意入职");

            ArgumentCaptor<HrOnboarding> saved = ArgumentCaptor.forClass(HrOnboarding.class);
            verify(onboardingRepository).updateById(saved.capture());
            assertEquals("approved", saved.getValue().getApprovalStatus());
            assertEquals(NICK, saved.getValue().getApprovedBy(), "审批人取登录昵称，不接受入参");
            assertNotNull(saved.getValue().getApprovedTime());
            assertEquals("同意入职", saved.getValue().getApprovalComment());

            ArgumentCaptor<HrChangeLogCmd> log = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(log.capture());
            assertEquals("同意入职", log.getValue().getSourceDoc(), "状态留痕 sourceDoc=审批意见");
        }
    }

    @Test
    void 非法跳转_draft直接approve_拒绝且零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("draft");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);

            assertEquals("单据状态 draft 不允许操作 approve",
                    assertThrows(ServiceException.class,
                            () -> service.apply("onboarding", DOC_ID, "approve", "x")).getMessage());

            verify(onboardingRepository, never()).updateById(any());
            verifyNoInteractions(changeLogService);
            assertEquals("draft", doc.getApprovalStatus(), "拒绝后内存态也不得被改写");
        }
    }

    @Test
    void 终态_effected与cancelled_任何操作拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(onboarding("effected"));
            assertThrows(ServiceException.class, () -> service.apply("onboarding", DOC_ID, "submit", null));

            when(onboardingRepository.selectById(DOC_ID)).thenReturn(onboarding("cancelled"));
            assertThrows(ServiceException.class, () -> service.apply("onboarding", DOC_ID, "resubmit", null));

            verify(onboardingRepository, never()).updateById(any());
            verifyNoInteractions(changeLogService);
        }
    }

    @Test
    void 驳回后重提_rejected经resubmit回draft() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("rejected");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(1);

            service.apply("onboarding", DOC_ID, "resubmit", null);

            assertEquals("draft", doc.getApprovalStatus());
        }
    }

    @Test
    void 驳回_pending到rejected() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("pending");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(1);

            service.apply("onboarding", DOC_ID, "reject", "材料不齐");

            assertEquals("rejected", doc.getApprovalStatus());
            assertEquals(NICK, doc.getApprovedBy());
            assertEquals("材料不齐", doc.getApprovalComment());
        }
    }

    @Test
    void effect不走action入口_未知action与docType与空id_拒绝() {
        assertEquals("生效请调用单据生效端点",
                assertThrows(ServiceException.class,
                        () -> service.apply("onboarding", DOC_ID, "effect", null)).getMessage());
        assertEquals("单据 id 不能为空",
                assertThrows(ServiceException.class,
                        () -> service.apply("onboarding", null, "submit", null)).getMessage());
        assertEquals("未知单据操作：fly",
                assertThrows(ServiceException.class,
                        () -> service.apply("onboarding", DOC_ID, "fly", null)).getMessage());
        assertEquals("未知单据类型：spaceship",
                assertThrows(ServiceException.class,
                        () -> service.apply("spaceship", DOC_ID, "submit", null)).getMessage());
        verifyNoInteractions(onboardingRepository, regularizationRepository, transferRepository,
                offboardingRepository, changeLogService);
    }

    @Test
    void 乐观锁冲突_updateById返回0_拒绝且不留痕() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = onboarding("draft");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(0);

            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.apply("onboarding", DOC_ID, "submit", null)).getMessage());
            verifyNoInteractions(changeLogService);
        }
    }

    @Test
    void 单据不存在_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(null);
            assertEquals("入职单不存在或已删除",
                    assertThrows(ServiceException.class,
                            () -> service.apply("onboarding", DOC_ID, "submit", null)).getMessage());
        }
    }

    @Test
    void 四类单据_状态机同口径_各自仓储落库() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrRegularization reg = new HrRegularization();
            reg.setId(DOC_ID);
            reg.setApprovalStatus("draft");
            when(regularizationRepository.selectById(DOC_ID)).thenReturn(reg);
            when(regularizationRepository.updateById(reg)).thenReturn(1);
            service.apply("regularization", DOC_ID, "submit", null);
            assertEquals("pending", reg.getApprovalStatus());
            assertEquals(OPERATOR, reg.getUpdateBy());

            HrTransfer transfer = new HrTransfer();
            transfer.setId(DOC_ID);
            transfer.setApprovalStatus("draft");
            when(transferRepository.selectById(DOC_ID)).thenReturn(transfer);
            when(transferRepository.updateById(transfer)).thenReturn(1);
            service.apply("transfer", DOC_ID, "submit", null);
            assertEquals("pending", transfer.getApprovalStatus());

            HrOffboarding off = new HrOffboarding();
            off.setId(DOC_ID);
            off.setApprovalStatus("pending");
            when(offboardingRepository.selectById(DOC_ID)).thenReturn(off);
            when(offboardingRepository.updateById(off)).thenReturn(1);
            service.apply("offboarding", DOC_ID, "approve", "ok");
            assertEquals("approved", off.getApprovalStatus());
            assertEquals(NICK, off.getApprovedBy());

            verifyNoInteractions(onboardingRepository);
        }
    }
}