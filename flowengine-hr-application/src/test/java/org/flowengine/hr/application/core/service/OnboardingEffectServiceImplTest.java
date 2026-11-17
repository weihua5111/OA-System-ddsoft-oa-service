package org.flowengine.hr.application.core.service;

import cn.hutool.crypto.digest.BCrypt;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.impl.OnboardingEffectServiceImpl;
import org.flowengine.hr.application.core.support.HrEmployeeNoGenerator;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.system.service.ISysUserService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 入职生效联动单测（覆盖清单 #5）。
 * 钉住：事务内 insertUser（userName=手机号空则工号/BCrypt 初始密码/employeeNo/entryDate）
 * + extension 四列（含 primary_post_id=入职岗位） + 首份 36 个月劳动合同 + 薪资沿革 + 留痕 + 回写 effected/user_id/工号；
 * 幂等二次 effect 零写；手机号/账号/工号冲突前置拒绝零写入；前置校验全部先于写入。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class OnboardingEffectServiceImplTest {

    private static final Long DOC_ID = 8801L;
    private static final Long NEW_USER_ID = 777L;
    private static final String OPERATOR = "9001";
    private static final String NICK = "人事专员";
    private static final String PHONE = "13800001111";
    private static final String INIT_PWD = "Init@12345";
    private static final LocalDate ENTRY = LocalDate.of(2026, 3, 15);
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrOnboardingRepository onboardingRepository;
    @Mock
    private HrContractRepository contractRepository;
    @Mock
    private HrSalaryHistoryRepository salaryHistoryRepository;
    @Mock
    private HrEmployeeExtensionRepository extensionRepository;
    @Mock
    private HrEmployeeProjectionRepository projectionRepository;
    @Mock
    private HrEmployeeNoGenerator employeeNoGenerator;
    @Mock
    private HrChangeLogService changeLogService;
    @Mock
    private ISysUserService sysUserService;
    @Mock
    private ISysConfigService sysConfigService;

    @InjectMocks
    private OnboardingEffectServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        login.when(LoginHelper::getNickName).thenReturn(NICK);
        return login;
    }

    private HrOnboarding approvedDoc() {
        HrOnboarding doc = new HrOnboarding();
        doc.setId(DOC_ID);
        doc.setApprovalStatus("approved");
        doc.setName("张三");
        doc.setPhone(PHONE);
        doc.setDeptId(201L);
        doc.setPostId(301L);
        doc.setLevelId(11L);
        doc.setPlannedEntryDate(ENTRY);
        doc.setSalary(new BigDecimal("12000"));
        doc.setRevision(2);
        return doc;
    }

    /** 全链路放行桩：取号 20260007、账号/手机唯一、初始密码、建档回填 userId。
     * 共享便捷桩按用例实际触达（空手机号不查手机唯一/失败路径覆盖重桩），用 lenient 防误报未用桩。 */
    private void stubHappyPath(HrOnboarding doc) {
        org.mockito.Mockito.lenient().when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
        org.mockito.Mockito.lenient().when(employeeNoGenerator.nextEmployeeNo(2026)).thenReturn("20260007");
        org.mockito.Mockito.lenient().when(projectionRepository.existsEmployeeNo("20260007")).thenReturn(false);
        org.mockito.Mockito.lenient().when(sysUserService.checkUserNameUnique(any(SysUserBo.class))).thenReturn(true);
        org.mockito.Mockito.lenient().when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(true);
        org.mockito.Mockito.lenient().when(sysConfigService.selectConfigByKey("sys.user.initPassword")).thenReturn(INIT_PWD);
        org.mockito.Mockito.lenient().when(sysUserService.insertUser(any(SysUserBo.class))).thenAnswer(inv -> {
            SysUserBo bo = inv.getArgument(0);
            bo.setUserId(NEW_USER_ID);
            return 1;
        });
        org.mockito.Mockito.lenient().when(onboardingRepository.updateById(doc)).thenReturn(1);
    }

    @Test
    void 生效_全链路写入_账号工号密码合同留痕回写逐参数钉住() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            stubHappyPath(doc);

            service.effect(DOC_ID);

            // 1. sys_user：userName=手机号、BCrypt 初始密码、工号/入职日期/部门/主岗位
            ArgumentCaptor<SysUserBo> user = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).insertUser(user.capture());
            assertEquals(PHONE, user.getValue().getUserName());
            assertEquals("张三", user.getValue().getNickName());
            assertEquals("20260007", user.getValue().getEmployeeNo());
            assertEquals(java.sql.Date.valueOf(ENTRY), user.getValue().getEntryDate());
            assertEquals(201L, user.getValue().getDeptId());
            assertEquals("0", user.getValue().getStatus());
            assertTrue(BCrypt.checkpw(INIT_PWD, user.getValue().getPassword()), "初始密码必须 BCrypt 散列");
            assertEquals(301L, user.getValue().getPostIds()[0]);

            // 2. extension 四列（bank_card 入职为空；primary_post_id=入职岗位，R1 主岗裁决）
            verify(extensionRepository).insertHireInfo(NEW_USER_ID, 11L, ENTRY, null, 301L, OPERATOR);

            // 3. 首份劳动合同：劳动合同/首签/36 个月/active/effected
            ArgumentCaptor<HrContract> contract = ArgumentCaptor.forClass(HrContract.class);
            verify(contractRepository).insert(contract.capture());
            assertEquals(NEW_USER_ID, contract.getValue().getUserId());
            assertEquals("劳动合同", contract.getValue().getType());
            assertEquals(ENTRY, contract.getValue().getSignDate());
            assertEquals(ENTRY, contract.getValue().getStartDate());
            assertEquals(ENTRY.plusMonths(36), contract.getValue().getEndDate());
            assertEquals(1, contract.getValue().getSignTimes());
            assertEquals("active", contract.getValue().getContractStatus());
            assertEquals("effected", contract.getValue().getApprovalStatus());
            assertEquals(OPERATOR, contract.getValue().getCreateBy());
            assertEquals(NICK, contract.getValue().getApprovedBy());

            // 4. 薪资沿革（入职定薪）
            ArgumentCaptor<HrSalaryHistory> salary = ArgumentCaptor.forClass(HrSalaryHistory.class);
            verify(salaryHistoryRepository).append(salary.capture());
            assertEquals(new BigDecimal("12000"), salary.getValue().getSalary());
            assertEquals(ENTRY, salary.getValue().getEffectDate());
            assertEquals(String.valueOf(DOC_ID), salary.getValue().getSourceDoc());

            // 5. 留痕：入职建档 → 工号
            ArgumentCaptor<HrChangeLogCmd> log = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService).append(log.capture());
            assertEquals("employee", log.getValue().getEntity());
            assertEquals(NEW_USER_ID, log.getValue().getEntityId());
            assertEquals("入职建档", log.getValue().getField());
            assertEquals("20260007", log.getValue().getAfter());

            // 6. 回写：effected + 工号 + user_id + 审计
            ArgumentCaptor<HrOnboarding> saved = ArgumentCaptor.forClass(HrOnboarding.class);
            verify(onboardingRepository).updateById(saved.capture());
            assertEquals("effected", saved.getValue().getApprovalStatus());
            assertEquals("20260007", saved.getValue().getEmployeeNo());
            assertEquals(NEW_USER_ID, saved.getValue().getUserId());
            assertEquals(OPERATOR, saved.getValue().getUpdateBy());
        }
    }

    @Test
    void 生效_手机号为空_账号名回退工号_不查手机唯一() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            doc.setPhone("  ");
            stubHappyPath(doc);

            service.effect(DOC_ID);

            ArgumentCaptor<SysUserBo> user = ArgumentCaptor.forClass(SysUserBo.class);
            verify(sysUserService).insertUser(user.capture());
            assertEquals("20260007", user.getValue().getUserName(), "手机号空则账号名=工号");
            assertNull(user.getValue().getPhonenumber());
            verify(sysUserService, never()).checkPhoneUnique(any());
        }
    }

    @Test
    void 生效_手工工号优先_不再自动取号() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            doc.setEmployeeNo(" 20260099 ");
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(projectionRepository.existsEmployeeNo("20260099")).thenReturn(false);
            when(sysUserService.checkUserNameUnique(any(SysUserBo.class))).thenReturn(true);
            when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(true);
            when(sysConfigService.selectConfigByKey("sys.user.initPassword")).thenReturn(INIT_PWD);
            when(sysUserService.insertUser(any(SysUserBo.class))).thenAnswer(inv -> {
                SysUserBo bo = inv.getArgument(0);
                bo.setUserId(NEW_USER_ID);
                return 1;
            });
            when(onboardingRepository.updateById(doc)).thenReturn(1);

            service.effect(DOC_ID);

            verifyNoInteractions(employeeNoGenerator);
            assertEquals("20260099", doc.getEmployeeNo(), "手工工号 trim 后回填");
        }
    }

    @Test
    void 生效_手机号重复_前置拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(employeeNoGenerator.nextEmployeeNo(2026)).thenReturn("20260007");
            when(projectionRepository.existsEmployeeNo("20260007")).thenReturn(false);
            when(sysUserService.checkUserNameUnique(any(SysUserBo.class))).thenReturn(true);
            when(sysUserService.checkPhoneUnique(any(SysUserBo.class))).thenReturn(false);

            assertEquals("手机号码已存在：" + PHONE,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            verify(sysUserService, never()).insertUser(any());
            verifyNoInteractions(extensionRepository, contractRepository, salaryHistoryRepository, changeLogService);
            verify(onboardingRepository, never()).updateById(any());
        }
    }

    @Test
    void 生效_工号冲突或账号重复_前置拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);
            when(employeeNoGenerator.nextEmployeeNo(2026)).thenReturn("20260007");
            when(projectionRepository.existsEmployeeNo("20260007")).thenReturn(true);
            assertEquals("工号冲突：20260007",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            when(projectionRepository.existsEmployeeNo("20260007")).thenReturn(false);
            when(sysUserService.checkUserNameUnique(any(SysUserBo.class))).thenReturn(false);
            assertEquals("登录账号已存在：" + PHONE,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

            verify(sysUserService, never()).insertUser(any());
            verifyNoInteractions(extensionRepository, contractRepository, salaryHistoryRepository, changeLogService);
            verify(onboardingRepository, never()).updateById(any());
        }
    }

    @Test
    void 幂等_已effected二次生效_零写入零校验() {
        HrOnboarding doc = approvedDoc();
        doc.setApprovalStatus("effected");
        when(onboardingRepository.selectById(DOC_ID)).thenReturn(doc);

        service.effect(DOC_ID);

        verify(onboardingRepository, never()).updateById(any());
        verifyNoInteractions(sysUserService, sysConfigService, extensionRepository, contractRepository,
                salaryHistoryRepository, changeLogService, employeeNoGenerator, projectionRepository);
    }

    @Test
    void 状态门与必填_非approved或无入职日期或单据不存在_拒绝() {
        HrOnboarding draft = approvedDoc();
        draft.setApprovalStatus("draft");
        when(onboardingRepository.selectById(DOC_ID)).thenReturn(draft);
        assertEquals("仅已审批通过的入职单可生效",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

        HrOnboarding noDate = approvedDoc();
        noDate.setPlannedEntryDate(null);
        when(onboardingRepository.selectById(DOC_ID)).thenReturn(noDate);
        assertEquals("计划入职日期必填",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());

        when(onboardingRepository.selectById(DOC_ID)).thenReturn(null);
        assertEquals("入职单不存在或已删除",
                assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        assertEquals("入职单 id 不能为空",
                assertThrows(ServiceException.class, () -> service.effect(null)).getMessage());
        verifyNoInteractions(sysUserService, extensionRepository, contractRepository, changeLogService);
    }

    @Test
    void 生效_建档失败或回写0行_中文拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(sysUserService.insertUser(any(SysUserBo.class))).thenReturn(0);
            assertEquals("入职建档失败：创建账号未成功",
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            stubHappyPath(doc);
            when(onboardingRepository.updateById(doc)).thenReturn(0);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.effect(DOC_ID)).getMessage());
        }
    }

    @Test
    void 生效_无定薪_不写薪资沿革() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOnboarding doc = approvedDoc();
            doc.setSalary(null);
            stubHappyPath(doc);

            service.effect(DOC_ID);

            verifyNoInteractions(salaryHistoryRepository);
            verify(contractRepository).insert(any());
        }
    }
}