package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.dev33.satoken.stp.StpUtil;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.function.Supplier;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.mapper.SysUserMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 网关 run-as 身份路径单测（P2-2a）：OaActionGatewayImpl.runAsApplicant /
 * invokeActionRunConfirmed / buildApplicantLoginUser。
 *
 * <p>覆盖：入参守卫（缺租户/缺申请人/缺 work）；以租户内真实用户构建 LoginUser 并在
 * runAs 作用域内执行（不读写 Sa-Token 会话）；身份构建组件缺失或用户不存在时 fail-closed；
 * invokeActionRunConfirmed 在 run-as 作用域内以 tenantId:uid 作为 caller 委派 invokeRunConfirmed。
 */
@Tag("local")
class OaActionGatewayRunAsTest {

    private static final String TENANT = "000000";
    private static final Long USER_ID = 7L;

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private OaActionGatewayImpl gateway;
    private ActionGatewayActionPort port;
    private SysLoginService loginService;
    private SysUserMapper userMapper;

    @BeforeEach
    void setUp() {
        stp = mockStatic(StpUtil.class);
        tenant = mockStatic(TenantHelper.class);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        gateway = newGateway();
        port = mock(ActionGatewayActionPort.class);
        loginService = mock(SysLoginService.class);
        userMapper = mock(SysUserMapper.class);
    }

    @AfterEach
    void tearDown() {
        stp.close();
        tenant.close();
    }

    private static OaActionGatewayImpl newGateway() {
        return new OaActionGatewayImpl(
                null, // ProcessInstanceApplicationService
                null, // TaskApplicationService
                null, // FormDataSaveService
                null, // ImMessageApplicationService
                null, // HrAttRequestApplicationService
                null, // AttRequestEffectService
                null, // ObjectProvider<CollabTaskActionService>
                null, // FeFileOperationService
                null, // FormDesignApplicationService
                null, // FormTableDocApplicationService
                null, // PmProjectApplicationService
                null, // PmMemberApplicationService
                null, // PmIssueApplicationService
                null, // OaTaskService
                null, // OaTaskCommentService
                null, // OaTaskCheckItemService
                null, // ObjectiveApplicationService
                null, // KeyResultApplicationService
                null, // CheckinApplicationService
                null, // PlanApplicationService
                null, // CustomerApplicationService
                null, // OpportunityApplicationService
                null, // FollowupApplicationService
                null, // MeetingAppService
                null, // OaCalendarEventApplicationService
                null, // AssetCommandAppService
                null, // PurchaseAppService
                null, // StudioProjectApplicationService
                null, // StudioPageApplicationService
                null, // StudioVersionApplicationService
                null, // StudioQueryApplicationService
                null, // StudioCanvasApplicationService
                null, // StudioComponentApplicationService
                null, // StudioAssetApplicationService
                null, // StudioTemplateApplicationService
                null, // StudioTokenCollectionApplicationService
                null, // StudioVariableApplicationService
                null, // StudioEventApplicationService
                null, // StudioAiDraftApplicationService
                null, // CommunityService
                null, // SysNoticeApplicationService
                null, // StudioCommentApplicationService
                null, // StudioCollabApplicationService
                null, // StudioPreferenceApplicationService
                null, // StudioViewSessionApplicationService
                null  // StudioReleaseApplicationService
        );
    }

    private static void inject(Object target, String field, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("注入字段失败: " + field, e);
        }
    }

    private void injectIdentity(SysUserVo vo, LoginUser builtUser) {
        inject(gateway, "sysLoginService", loginService);
        inject(gateway, "sysUserMapper", userMapper);
        when(userMapper.selectVoById(USER_ID)).thenReturn(vo);
        when(loginService.buildLoginUser(vo)).thenReturn(builtUser);
    }

    @Test
    void runAsApplicantRejectsMissingTenantApplicantAndWork() {
        ServiceException noTenant = assertThrows(ServiceException.class,
                () -> gateway.runAsApplicant(null, USER_ID, () -> "x"));
        assertTrue(noTenant.getMessage().contains("AI_RUN_FORBIDDEN"), noTenant.getMessage());
        ServiceException blankTenant = assertThrows(ServiceException.class,
                () -> gateway.runAsApplicant("  ", USER_ID, () -> "x"));
        assertTrue(blankTenant.getMessage().contains("AI_RUN_FORBIDDEN"), blankTenant.getMessage());

        ServiceException noApplicant = assertThrows(ServiceException.class,
                () -> gateway.runAsApplicant(TENANT, null, () -> "x"));
        assertTrue(noApplicant.getMessage().contains("AI_RUN_FORBIDDEN"), noApplicant.getMessage());

        IllegalArgumentException noWork = assertThrows(IllegalArgumentException.class,
                () -> gateway.runAsApplicant(TENANT, USER_ID, null));
        assertTrue(noWork.getMessage().contains("work"), noWork.getMessage());
        assertFalse(LoginHelper.isRunAs());
    }

    @Test
    void runAsApplicantExecutesUnderApplicantIdentityAndBackfillsTenant() {
        SysUserVo vo = new SysUserVo();
        vo.setUserId(USER_ID);
        vo.setTenantId(TENANT);
        vo.setUserName("applicant7");
        LoginUser built = new LoginUser();
        built.setUserId(USER_ID);
        built.setTenantId(null); // 触发以入参租户回填
        injectIdentity(vo, built);

        String result = gateway.runAsApplicant(TENANT, USER_ID, () -> "done");

        assertEquals("done", result);
        assertEquals(TENANT, built.getTenantId());
        assertFalse(LoginHelper.isRunAs(), "runAs 结束后必须恢复线程原身份");
    }

    @Test
    void runAsApplicantKeepsExistingTenantWhenPresent() {
        SysUserVo vo = new SysUserVo();
        vo.setUserId(USER_ID);
        vo.setTenantId(TENANT);
        LoginUser built = new LoginUser();
        built.setUserId(USER_ID);
        built.setTenantId("000000");
        injectIdentity(vo, built);

        String result = gateway.runAsApplicant(TENANT, USER_ID, () -> "ok");

        assertEquals("ok", result);
        assertEquals(TENANT, built.getTenantId());
    }

    @Test
    void runAsApplicantFailsClosedWhenIdentityComponentsMissingOrApplicantAbsent() {
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> gateway.runAsApplicant(TENANT, USER_ID, () -> "x"));
        assertTrue(missing.getMessage().contains("申请人身份构建组件未装配"), missing.getMessage());

        inject(gateway, "sysLoginService", loginService);
        inject(gateway, "sysUserMapper", userMapper);
        when(userMapper.selectVoById(USER_ID)).thenReturn(null);
        ServiceException absent = assertThrows(ServiceException.class,
                () -> gateway.runAsApplicant(TENANT, USER_ID, () -> "x"));
        assertTrue(absent.getMessage().contains("AI_RUN_FORBIDDEN"), absent.getMessage());
        assertFalse(LoginHelper.isRunAs());
    }

    @Test
    void invokeActionRunConfirmedDelegatesWithApplicantCallerUnderRunAs() {
        inject(gateway, "actionGatewayPort", port);
        SysUserVo vo = new SysUserVo();
        vo.setUserId(USER_ID);
        vo.setTenantId(TENANT);
        LoginUser built = new LoginUser();
        built.setUserId(USER_ID);
        built.setTenantId(null);
        injectIdentity(vo, built);

        Map<String, Object> expected = Map.of("success", true, "status", "SUCCESS");
        when(port.invokeRunConfirmed(eq("workflow.ai.step"), eq("1.0.0"), anyMap(), eq("rk-1"),
                eq(TENANT + ":" + USER_ID), eq(true), eq("run-1"), eq("step-1"), eq("proposal-1"),
                eq("idem-1"), eq(Boolean.FALSE))).thenReturn(expected);

        Map<String, Object> out = gateway.invokeActionRunConfirmed(TENANT, USER_ID, "workflow.ai.step",
                "1.0.0", Map.of("taskId", "T1"), "rk-1", true, "run-1", "step-1", "proposal-1",
                "idem-1", Boolean.FALSE);

        assertEquals(expected, out);
        verify(port).invokeRunConfirmed(eq("workflow.ai.step"), eq("1.0.0"), anyMap(), eq("rk-1"),
                eq(TENANT + ":" + USER_ID), eq(true), eq("run-1"), eq("step-1"), eq("proposal-1"),
                eq("idem-1"), eq(Boolean.FALSE));
        assertFalse(LoginHelper.isRunAs());
        assertNotNull(built.getTenantId());
    }

    @Test
    void invokeActionRunConfirmedFailsClosedWhenGatewayPortMissing() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> gateway.invokeActionRunConfirmed(TENANT, USER_ID, "workflow.ai.step", "1.0.0",
                        Map.of(), "rk", true, null, null, null, null, null));
        assertTrue(ex.getMessage().contains("Action Gateway 未装配"), ex.getMessage());
    }

    @Test
    void invokeActionRunConfirmedPropagatesWorkFailureAndRestoresRunAs() {
        inject(gateway, "actionGatewayPort", port);
        SysUserVo vo = new SysUserVo();
        vo.setUserId(USER_ID);
        vo.setTenantId(TENANT);
        LoginUser built = new LoginUser();
        built.setUserId(USER_ID);
        injectIdentity(vo, built);
        when(port.invokeRunConfirmed(anyString(), any(), anyMap(), any(), anyString(), anyBoolean(),
                any(), any(), any(), any(), any())).thenThrow(new IllegalStateException("port boom"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> gateway.invokeActionRunConfirmed(TENANT, USER_ID, "workflow.ai.step", "1.0.0",
                        Map.of(), "rk", false, null, null, null, null, null));
        assertEquals("port boom", ex.getMessage());
        assertFalse(LoginHelper.isRunAs(), "异常路径也必须恢复线程原身份");
    }
}
