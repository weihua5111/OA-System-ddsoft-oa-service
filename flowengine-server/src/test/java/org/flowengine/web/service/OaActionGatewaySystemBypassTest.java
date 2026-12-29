package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskExecutionService;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveCapability;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

/**
 * T-01 系统直通授权（受审计旁路）网关守卫测试。
 *
 * <p>覆盖：策略+PENDING 记录+nonce+任务齐备时放行并向领域第三道闸传递令牌；
 * 缺策略/缺记录/nonce 不符/状态非 PENDING/created_by 非 0/风险非 LOW/令牌过期一律拒绝；
 * 外部无法伪造标记（无令牌的 0L 调用被登录一致性拦截）；reject 等其余 SYSTEM(0L) 调用仍被拒；
 * 普通用户 approve 路径行为零变化。
 */
@Tag("local")
class OaActionGatewaySystemBypassTest {

    private static final String TENANT = "000000";
    private static final String TASK_ID = "T1";
    private static final String RECORD_ID = "R1";
    private static final String NONCE = "nonce-1";

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantIsolationGuard> tenantGuard;
    private NamedParameterJdbcTemplate jdbc;
    private TaskApplicationService taskService;
    private OaActionGatewayImpl gateway;

    private int policyCount = 1;
    private long taskCount = 1L;
    private Map<String, Object> recordRow;

    @BeforeEach
    void setUp() throws Exception {
        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn("1001");
        tenantGuard = mockStatic(TenantIsolationGuard.class);
        tenantGuard.when(TenantIsolationGuard::requireTenantId).thenReturn(TENANT);

        jdbc = mock(NamedParameterJdbcTemplate.class);
        taskService = mock(TaskApplicationService.class);
        gateway = newGateway(taskService);
        injectJdbc(gateway, jdbc);

        recordRow = recordRow("PENDING", "0", NONCE, "LOW");
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("fe_wf_auto_approve_record")) {
                return recordRow == null ? List.of() : List.of(recordRow);
            }
            return List.of();
        });
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(Class.class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    if (sql.contains("fe_wf_auto_approve_policy")) {
                        return policyCount;
                    }
                    if (sql.contains("fe_wf_task")) {
                        return taskCount;
                    }
                    return 0;
                });
    }

    @AfterEach
    void tearDown() {
        WorkflowAutoApproveCapability.SystemBypass.clear();
        TaskExecutionService.SystemApprovalBypass.clear();
        stp.close();
        tenantGuard.close();
    }

    // ==================== 成功路径 ====================

    @Test
    void bypassApprovesWhenPolicyRecordNonceAndTaskReady() {
        openValidToken();
        final TaskActionDTO[] captured = new TaskActionDTO[1];
        doAnswer(inv -> {
            captured[0] = inv.getArgument(1);
            // 领域第三道闸令牌必须在 completeTask 调用期间存在且绑定本任务
            TaskExecutionService.SystemApprovalBypass.Token domainToken =
                    TaskExecutionService.SystemApprovalBypass.current();
            assertNotNull(domainToken, "网关复核通过后必须向领域层传递直通令牌");
            assertEquals(TASK_ID, domainToken.taskId());
            assertEquals(RECORD_ID, domainToken.recordId());
            assertEquals(NONCE, domainToken.nonce());
            return null;
        }).when(taskService).completeTask(anyString(), any(TaskActionDTO.class));

        Map<String, Object> out = gateway.approveTask(0L, TASK_ID,
                "系统自动审批：策略 smart-route-v1 / 记录 " + RECORD_ID, null);

        assertEquals(Boolean.TRUE, out.get("success"));
        verify(taskService).completeTask(org.mockito.ArgumentMatchers.eq(TASK_ID), any(TaskActionDTO.class));
        assertEquals("0", captured[0].getUserId(), "系统旁路必须以账号 0 办理，不得被登录管理员覆盖");
        assertNull(TaskExecutionService.SystemApprovalBypass.current(), "调用结束必须清理领域令牌");
    }

    @Test
    void ordinaryUserApproveKeepsOriginalGuardAndIdentity() {
        // 无系统令牌；登录态 1001，普通办理人守卫 SQL（含签署人 EXISTS）返回 1
        when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(Class.class)))
                .thenAnswer(inv -> {
                    String sql = inv.getArgument(0);
                    if (sql.contains("fe_wf_step_sign_user")) {
                        return 1L;
                    }
                    if (sql.contains("fe_wf_task")) {
                        return 1L;
                    }
                    return 0;
                });
        final TaskActionDTO[] captured = new TaskActionDTO[1];
        doAnswer(inv -> {
            captured[0] = inv.getArgument(1);
            assertNull(TaskExecutionService.SystemApprovalBypass.current(), "普通路径不得设置领域旁路令牌");
            return null;
        }).when(taskService).completeTask(anyString(), any(TaskActionDTO.class));

        Map<String, Object> out = gateway.approveTask(1001L, TASK_ID, "同意", null);

        assertEquals(Boolean.TRUE, out.get("success"));
        assertEquals("1001", captured[0].getUserId());
    }

    // ==================== 拒绝路径（fail-closed） ====================

    @Test
    void missingEnabledPolicyDenied() {
        openValidToken();
        policyCount = 0;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("[WORKFLOW_FORBIDDEN]"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void missingPendingRecordDenied() {
        openValidToken();
        recordRow = null;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("缺少本次直通申请落库记录"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void wrongNonceDenied() {
        openValidToken();
        recordRow = recordRow("PENDING", "0", "forged-nonce", "LOW");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("nonce"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void nonPendingRecordDenied() {
        openValidToken();
        recordRow = recordRow("AUTO_APPROVED", "0", NONCE, "LOW");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("记录状态"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void recordCreatedByNonZeroDenied() {
        openValidToken();
        recordRow = recordRow("PENDING", "7", NONCE, "LOW");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("系统标记"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void nonLowRiskRecordDenied() {
        openValidToken();
        recordRow = recordRow("PENDING", "0", NONCE, "MEDIUM");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("风险等级"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void expiredTokenDenied() {
        long past = System.currentTimeMillis() - 1000L;
        WorkflowAutoApproveCapability.SystemBypass.open(new WorkflowAutoApproveCapability.SystemBypass.BypassToken(
                0L, TASK_ID, RECORD_ID, "smart-route-v1", NONCE, past - 60_000L, past));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("不匹配"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void forgedMarkerWithoutDbRowDeniedByLoginGuard() {
        // 外部请求无法开启令牌：无 ThreadLocal 令牌时，0L 系统账号仍被登录一致性守卫拦截
        assertNull(WorkflowAutoApproveCapability.SystemBypass.current());
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("本人身份"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void rejectTaskWithSystemUidStillDeniedEvenWhenTokenPresent() {
        // 白名单仅 workflow.autoapprove.apply 的 approve 委派；reject 不读旁路令牌，SYSTEM(0L) 仍被拒
        openValidToken();
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> gateway.rejectTask(0L, TASK_ID, "驳回意见"));
        assertTrue(ex.getMessage().contains("本人身份"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    @Test
    void taskMissingOrCrossTenantDenied() {
        openValidToken();
        taskCount = 0L;

        ServiceException ex = assertThrows(ServiceException.class,
                () -> gateway.approveTask(0L, TASK_ID, "opinion", null));
        assertTrue(ex.getMessage().contains("任务不存在"), ex.getMessage());
        verify(taskService, never()).completeTask(anyString(), any(TaskActionDTO.class));
    }

    // ==================== 辅助 ====================

    private void openValidToken() {
        long now = System.currentTimeMillis();
        WorkflowAutoApproveCapability.SystemBypass.open(new WorkflowAutoApproveCapability.SystemBypass.BypassToken(
                0L, TASK_ID, RECORD_ID, "smart-route-v1", NONCE, now, now + 300_000L));
    }

    private static Map<String, Object> recordRow(String status, String createdBy, String nonce, String risk) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("record_id", RECORD_ID);
        row.put("status", status);
        row.put("created_by", createdBy);
        row.put("bypass_nonce", nonce);
        row.put("risk_level", risk);
        row.put("policy_version", "smart-route-v1");
        row.put("form_key", "leave");
        return row;
    }

    private static void injectJdbc(OaActionGatewayImpl gateway, NamedParameterJdbcTemplate jdbc) throws Exception {
        Field f = OaActionGatewayImpl.class.getDeclaredField("workflowGuardJdbc");
        f.setAccessible(true);
        f.set(gateway, jdbc);
    }

    /** 与 OaActionGatewayImplExecuteTest 相同的 46 参构造，仅第 2 参注入 mock TaskApplicationService。 */
    private static OaActionGatewayImpl newGateway(TaskApplicationService taskService) {
        return new OaActionGatewayImpl(
                null, // ProcessInstanceApplicationService
                taskService, // TaskApplicationService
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
}
