package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.AnnualSettleService;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.OffboardingEffectServiceImpl;
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrHandoverItem;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrHandoverItemRepository;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 离职生效联动单测（覆盖清单 #8）。
 * 钉住：交接门禁先于一切写入（handover JSON 未完成项整体拒绝，子表防御同口径）；
 * 停账号 updateUserStatus(id,"1")；active/expiring 合同逐份 terminated（其他状态跳过）；
 * 退休→retired 其他→left；leaveDate 兜底今天回填；幂等零写；乐观锁冲突文案。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class OffboardingEffectServiceImplTest {

    private static final Long DOC_ID = 8804L;
    private static final Long USER = 777L;
    private static final String OPERATOR = "9001";
    private static final LocalDate LAST_DAY = LocalDate.of(2026, 5, 31);
    private static final String DONE_HANDOVER = "[{\"item\":\"归还电脑\",\"done\":true},{\"item\":\"文档移交\",\"done\":true}]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrOffboardingRepository offboardingRepository;
    @Mock
    private HrHandoverItemRepository handoverItemRepository;
    @Mock
    private HrContractRepository contractRepository;
    @Mock
    private HrEmployeeProjectionRepository projectionRepository;
    @Mock
    private HrChangeLogService changeLogService;
    @Mock
    private ISysUserService sysUserService;
    /** 20261117-chenweihua B1-T5：年假结算联动接线（生效事务内调用，逐参数钉住见生效用例） */
    @Mock
    private AnnualSettleService annualSettleService;

    @InjectMocks
    private OffboardingEffectServiceImpl service;

    @BeforeAll
    static void bootstrapJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrOffboarding approvedDoc() {
        HrOffboarding doc = new HrOffboarding();
        doc.setId(DOC_ID);
        doc.setUserId(USER);
        doc.setApprovalStatus("approved");
        doc.setType("辞职");
        doc.setLastWorkDate(LAST_DAY);
        doc.setHandover(DONE_HANDOVER);
        doc.setRevision(1);
        return doc;
    }

    private HrEmployeeView emp() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setNickName("张三");
        emp.setEmpStatus("regular");
        emp.setStatus("0");
        return emp;
    }

    private HrContract contract(Long id, String status) {
        HrContract contract = new HrContract();
        contract.setId(id);
        contract.setUserId(USER);
        contract.setType("劳动合同");
        contract.setContractStatus(status);
        contract.setRevision(0);
        return contract;
    }

    private void stubHappyPath(HrOffboarding doc) {
        lenient().when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);
        lenient().when(handoverItemRepository.selectByOffboardingId(DOC_ID)).thenReturn(List.of());
        lenient().when(projectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp());
        lenient().when(sysUserService.updateUserStatus(USER, "1")).thenReturn(1);
        lenient().when(contractRepository.selectByUserId(USER)).thenReturn(
                List.of(contract(61L, "active"), contract(62L, "expiring"), contract(63L, "terminated")));
        lenient().when(contractRepository.updateById(any(HrContract.class))).thenReturn(1);
        lenient().when(offboardingRepository.updateById(doc)).thenReturn(1);
    }

    @Test
    void 生效_停账号_合同逐份terminated_留痕回写逐参数钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            stubHappyPath(doc);

            service.effect(DOC_ID);

            // 停账号：system 停用口径 status=1
            verify(sysUserService).updateUserStatus(USER, "1");

            // 合同：active/expiring 两份 terminated，terminated 跳过
            ArgumentCaptor<HrContract> contracts = ArgumentCaptor.forClass(HrContract.class);
            verify(contractRepository, times(2)).updateById(contracts.capture());
            assertEquals(61L, contracts.getAllValues().get(0).getId());
            assertEquals(62L, contracts.getAllValues().get(1).getId());
            for (HrContract c : contracts.getAllValues()) {
                assertEquals("terminated", c.getContractStatus());
                assertEquals(OPERATOR, c.getUpdateBy());
            }

            // 留痕：empStatus/accountActive/leaveDate/leaveReason + 2 条合同状态
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(6)).append(logs.capture());
            List<HrChangeLogCmd> all = logs.getAllValues();
            assertEquals("empStatus", all.get(0).getField());
            assertEquals("regular", all.get(0).getBefore());
            assertEquals("left", all.get(0).getAfter());
            assertEquals("accountActive", all.get(1).getField());
            assertEquals("true", all.get(1).getBefore());
            assertEquals("false", all.get(1).getAfter());
            assertEquals("leaveDate", all.get(2).getField());
            assertEquals("2026-05-31", all.get(2).getAfter());
            assertEquals("leaveReason", all.get(3).getField());
            assertEquals("辞职", all.get(3).getAfter());
            assertEquals("contract", all.get(4).getEntity());
            assertEquals("contractStatus", all.get(4).getField());
            assertEquals("active", all.get(4).getBefore());
            assertEquals("terminated", all.get(4).getAfter());
            assertEquals("expiring", all.get(5).getBefore());

            // 回写：effected + 最后工作日 + 审计
            assertEquals("effected", doc.getApprovalStatus());
            assertEquals(LAST_DAY, doc.getLastWorkDate());
            assertEquals(OPERATOR, doc.getUpdateBy());
            verify(offboardingRepository).updateById(doc);

            // 年假结算联动（20261117-chenweihua B1-T5 接线）：lastWorkDate 取离职单，sourceDoc 溯源本单
            verify(annualSettleService).settleAnnualOnLeave(USER, "2026-05-31", String.valueOf(DOC_ID));
        }
    }

    @Test
    void 交接门禁_JSON快照有未完成项_整体拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            doc.setHandover("[{\"item\":\"归还电脑\",\"done\":true},{\"item\":\"客户交接\",\"done\":false}]");
            when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(handoverItemRepository.selectByOffboardingId(DOC_ID)).thenReturn(List.of());

            assertEquals("交接未完成：客户交接",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            verify(sysUserService, never()).updateUserStatus(anyLong(), anyString());
            verifyNoInteractions(contractRepository, changeLogService);
            verify(offboardingRepository, never()).updateById(any());
        }
    }

    @Test
    void 交接门禁_子表有未完成项_防御口径同样拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            HrHandoverItem undone = new HrHandoverItem();
            undone.setItem("门禁卡");
            undone.setDone(false);
            when(handoverItemRepository.selectByOffboardingId(DOC_ID)).thenReturn(List.of(undone));

            assertEquals("交接未完成：门禁卡",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
            verify(sysUserService, never()).updateUserStatus(anyLong(), anyString());
            verifyNoInteractions(contractRepository, changeLogService);
        }
    }

    @Test
    void 交接清单非法JSON_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            doc.setHandover("not json");
            when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);

            assertEquals("交接清单格式非法，应为 JSON 数组",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
            verifyNoInteractions(handoverItemRepository, contractRepository, changeLogService);
        }
    }

    @Test
    void 退休类型_empStatus派生retired() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            doc.setType("退休");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(6)).append(logs.capture());
            assertEquals("retired", logs.getAllValues().get(0).getAfter(), "退休→retired（b0-t6 口径）");
            assertEquals("退休", logs.getAllValues().get(3).getAfter());
        }
    }

    @Test
    void 最后工作日为空_兜底今天回填() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            doc.setLastWorkDate(null);
            stubHappyPath(doc);

            service.effect(DOC_ID);

            assertEquals(LocalDate.now(), doc.getLastWorkDate());
        }
    }

    @Test
    void 幂等_已effected二次生效_零写入零门禁() {
        HrOffboarding doc = approvedDoc();
        doc.setApprovalStatus("effected");
        when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);

        service.effect(DOC_ID);

        verify(offboardingRepository, never()).updateById(any());
        verifyNoInteractions(handoverItemRepository, contractRepository, projectionRepository,
                changeLogService, sysUserService);
    }

    @Test
    void 状态门_非approved_拒绝() {
        HrOffboarding doc = approvedDoc();
        doc.setApprovalStatus("pending");
        when(offboardingRepository.selectById(DOC_ID)).thenReturn(doc);
        assertEquals("仅已审批通过的离职单可生效",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        verifyNoInteractions(sysUserService, contractRepository, changeLogService);
    }

    @Test
    void 停账号失败或合同或回写0行_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(sysUserService.updateUserStatus(USER, "1")).thenReturn(0);
            assertEquals("离职生效失败：停用账号未成功",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(contractRepository.updateById(any(HrContract.class))).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(offboardingRepository.updateById(doc)).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
    }

    @Test
    void 无合同员工_跳过合同段_其余照常() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(contractRepository.selectByUserId(USER)).thenReturn(List.of());

            service.effect(DOC_ID);

            verify(contractRepository, never()).updateById(any());
            ArgumentCaptor<HrChangeLogCmd> logs = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, times(4)).append(logs.capture());
            assertTrue(logs.getAllValues().stream().noneMatch(l -> "contract".equals(l.getEntity())));
            assertEquals("effected", doc.getApprovalStatus());
        }
    }
}
