package org.flowengine.web.service;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * D-11 覆盖率补测：OaActionGatewayImpl 本轮改动行的写守卫（B-04 流程写跨租户）、
 * Studio 契约扩展重载（page/project/version/canvas）与 execute 扩展分支分流。
 */
@Tag("local")
@Tag("dev")
class OaActionGatewayImplCoverageExtensionTest {

    private static final String TENANT = "000000";
    private static final Long USER_ID = 1001L;
    private static final String UID = "1001";

    private MockedStatic<StpUtil> stp;
    private MockedStatic<TenantHelper> tenant;
    private MockedStatic<LoginHelper> login;
    private ProcessInstanceApplicationService processInstanceService;
    private TaskApplicationService taskService;
    private StudioProjectApplicationService projectService;
    private StudioPageApplicationService pageService;
    private StudioVersionApplicationService versionService;
    private StudioCanvasApplicationService canvasService;
    private NamedParameterJdbcTemplate guardJdbc;
    private OaActionGatewayImpl gateway;

    @BeforeEach
    void setUp() throws Exception {
        stp = mockStatic(StpUtil.class);
        stp.when(StpUtil::getLoginIdDefaultNull).thenReturn(UID);
        tenant = mockStatic(TenantHelper.class);
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
        tenant.when(() -> TenantHelper.dynamic(anyString(), org.mockito.ArgumentMatchers.<Supplier<Object>>any()))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());
        login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isAdmin).thenReturn(true);

        processInstanceService = mock(ProcessInstanceApplicationService.class);
        taskService = mock(TaskApplicationService.class);
        projectService = mock(StudioProjectApplicationService.class);
        pageService = mock(StudioPageApplicationService.class);
        versionService = mock(StudioVersionApplicationService.class);
        canvasService = mock(StudioCanvasApplicationService.class);
        guardJdbc = mock(NamedParameterJdbcTemplate.class);

        gateway = new OaActionGatewayImpl(
                processInstanceService, taskService, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                projectService, pageService, versionService, null,
                canvasService, null, null, null, null,
                null, null, null, null, null,
                null, null, null, null, null);
        setGuardJdbc(guardJdbc);
    }

    private void setGuardJdbc(NamedParameterJdbcTemplate jdbc) throws Exception {
        Field guardField = OaActionGatewayImpl.class.getDeclaredField("workflowGuardJdbc");
        guardField.setAccessible(true);
        guardField.set(gateway, jdbc);
    }

    @AfterEach
    void tearDown() {
        login.close();
        tenant.close();
        stp.close();
    }

    private void stubGuardRows(Long rows) {
        when(guardJdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class))).thenReturn(rows);
    }

    // ==================== 流程写守卫（B-04） ====================

    @Test
    void startWorkflowDelegatesWhenTenantNumericAndRejectsNonNumericTenant() {
        ProcessInstanceVO vo = new ProcessInstanceVO();
        vo.setInstId("inst-1");
        vo.setSn("SN-1");
        vo.setStatus(2);
        when(processInstanceService.start(any(ProcessInstanceCreateDTO.class), eq(UID))).thenReturn(vo);

        Map<String, Object> out = gateway.startWorkflow(USER_ID, "proc-1", null, "报销申请", "expense", Map.of("k", "v"));
        assertEquals(true, out.get("success"));
        assertEquals("inst-1", out.get("instId"));
        assertEquals("SN-1", out.get("sn"));
        assertEquals(2, out.get("status"));
        ArgumentCaptor<ProcessInstanceCreateDTO> dto = ArgumentCaptor.forClass(ProcessInstanceCreateDTO.class);
        verify(processInstanceService).start(dto.capture(), eq(UID));
        assertEquals("proc-1", dto.getValue().getProcId());
        assertEquals("报销申请", dto.getValue().getTitle());
        assertEquals("expense", dto.getValue().getBusinessType());

        tenant.when(TenantHelper::getTenantId).thenReturn("t1");
        ServiceException nonNumeric = assertThrows(ServiceException.class,
                () -> gateway.startWorkflow(USER_ID, "proc-1", null, "报销申请", null, null));
        assertTrue(nonNumeric.getMessage().contains("TENANT_CROSS_DENIED"), nonNumeric.getMessage());
        tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
    }

    @Test
    void workflowWriteGuardsFailClosedWhenJdbcMissingOrRowsZero() throws Exception {
        // 未装配守卫 JDBC 时三类写操作均拒绝
        setGuardJdbc(null);
        IllegalStateException rejectNoJdbc = assertThrows(IllegalStateException.class,
                () -> gateway.rejectTask(USER_ID, "T1", "驳回"));
        assertTrue(rejectNoJdbc.getMessage().contains("WORKFLOW_WRITE_GUARD_UNAVAILABLE"));
        IllegalStateException withdrawNoJdbc = assertThrows(IllegalStateException.class,
                () -> gateway.withdrawProcess(USER_ID, "I1", "撤回"));
        assertTrue(withdrawNoJdbc.getMessage().contains("WORKFLOW_WRITE_GUARD_UNAVAILABLE"));
        IllegalStateException transferNoJdbc = assertThrows(IllegalStateException.class,
                () -> gateway.transferTask(USER_ID, "T1", "2002"));
        assertTrue(transferNoJdbc.getMessage().contains("WORKFLOW_WRITE_GUARD_UNAVAILABLE"));

        // 守卫行数为 0：任务/实例/目标员工不属于当前租户均拒绝
        setGuardJdbc(guardJdbc);
        stubGuardRows(0L);
        ServiceException rejectDenied = assertThrows(ServiceException.class,
                () -> gateway.rejectTask(USER_ID, "T1", "驳回"));
        assertTrue(rejectDenied.getMessage().contains("WORKFLOW_FORBIDDEN"));
        ServiceException withdrawDenied = assertThrows(ServiceException.class,
                () -> gateway.withdrawProcess(USER_ID, "I1", "撤回"));
        assertTrue(withdrawDenied.getMessage().contains("WORKFLOW_FORBIDDEN"));

        stubGuardRows(1L);
        when(guardJdbc.queryForObject(anyString(), any(SqlParameterSource.class), eq(Long.class)))
                .thenReturn(1L, 0L);
        ServiceException targetDenied = assertThrows(ServiceException.class,
                () -> gateway.transferTask(USER_ID, "T1", "2002"));
        assertTrue(targetDenied.getMessage().contains("WORKFLOW_FORBIDDEN"));

        // 转办目标非数字员工 ID 直接拒绝
        stubGuardRows(1L);
        IllegalArgumentException badTarget = assertThrows(IllegalArgumentException.class,
                () -> gateway.transferTask(USER_ID, "T1", "not-a-number"));
        assertTrue(badTarget.getMessage().contains("targetUserId"));
    }

    @Test
    void workflowWriteGuardsAllowSameTenantParticipant() {
        stubGuardRows(1L);

        when(taskService.completeTask(eq("T1"), any(TaskActionDTO.class))).thenReturn("已驳回");
        Map<String, Object> rejected = gateway.rejectTask(USER_ID, "T1", "材料不全");
        assertEquals(true, rejected.get("success"));
        assertEquals("已驳回", rejected.get("message"));
        ArgumentCaptor<TaskActionDTO> dto = ArgumentCaptor.forClass(TaskActionDTO.class);
        verify(taskService).completeTask(eq("T1"), dto.capture());
        assertEquals("reject", dto.getValue().getActionType());
        assertEquals("source", dto.getValue().getRejectMode());
        assertEquals("材料不全", dto.getValue().getOpinion());

        Map<String, Object> withdrawn = gateway.withdrawProcess(USER_ID, "I1", "撤回申请");
        assertEquals(true, withdrawn.get("success"));
        assertEquals("流程已撤回", withdrawn.get("message"));
        verify(taskService).withdrawProcess("I1", UID, "撤回申请");

        Map<String, Object> transferred = gateway.transferTask(USER_ID, "T1", "2002");
        assertEquals(true, transferred.get("success"));
        assertEquals("任务已转办", transferred.get("message"));
        verify(taskService).transferTask("T1", "2002", UID);
    }

    // ==================== Studio 扩展重载与 execute 扩展分支 ====================

    @Test
    void studioExtendedOverloadsDelegateAndKeepOutputContract() {
        when(pageService.createOwned(TENANT, USER_ID, 7L, "首页", 1280, 800, null, null, null, null))
                .thenReturn(new StudioPage().setId(12L).setPageName("首页"));
        Map<String, Object> pageCompat = gateway.createStudioPage(TENANT, USER_ID, 7L, "首页", 1280, 800);
        assertEquals("12", pageCompat.get("pageId"));
        assertEquals("", pageCompat.get("canvasId"));
        assertEquals(true, pageCompat.get("created"));

        when(pageService.createOwned(TENANT, USER_ID, 7L, "首页", 1280, 800, 21L, 2, "{}", "bg"))
                .thenReturn(new StudioPage().setId(11L).setPageName("首页").setCanvasId(21L));
        Map<String, Object> pageExtended = gateway.createStudioPage(TENANT, USER_ID, 7L, "首页", 1280, 800,
                21L, 2, "{}", "bg");
        assertEquals("11", pageExtended.get("pageId"));
        assertEquals("21", pageExtended.get("canvasId"));

        when(projectService.createOwned(TENANT, USER_ID, "项目", "app", "描述", null, null, null, null, null, null))
                .thenReturn(new StudioProject().setId(5L).setProjectName("项目"));
        Map<String, Object> projectCompat = gateway.createStudioProject(TENANT, USER_ID, "项目", "app", "描述");
        assertEquals("5", projectCompat.get("projectId"));
        assertEquals(true, projectCompat.get("created"));

        when(projectService.createOwned(TENANT, USER_ID, "新项目", "app", "描述", "{}", 1440, 900, "0", "u", "0"))
                .thenReturn(new StudioProject().setId(7L).setProjectName("新项目"));
        Map<String, Object> projectExtended = gateway.createStudioProject(TENANT, USER_ID, "新项目", "app", "描述",
                "{}", 1440, 900, "0", "u", "0");
        assertEquals("7", projectExtended.get("projectId"));
        assertEquals(true, projectExtended.get("created"));

        when(projectService.updateOwned(TENANT, USER_ID, false, 7L, 4, "新名", "app", "描述", "u",
                "{}", 1440, 900, "0")).thenReturn(6);
        Map<String, Object> projectUpdated = gateway.updateStudioProject(TENANT, USER_ID, false, 7L, 4,
                "新名", "app", "描述", "u", "{}", 1440, 900, "0");
        assertEquals("7", projectUpdated.get("projectId"));
        assertEquals(6, projectUpdated.get("revision"));
        assertEquals(true, projectUpdated.get("updated"));

        when(versionService.createSnapshotOwned(TENANT, USER_ID, false, 7L, 11L, "v1", "{\"nodes\":[]}", 3))
                .thenReturn(88L);
        Map<String, Object> versionExtended = gateway.createStudioVersion(TENANT, USER_ID, false, 7L, 11L,
                "v1", "{\"nodes\":[]}", 3);
        assertEquals("88", versionExtended.get("versionId"));
        assertEquals("11", versionExtended.get("pageId"));

        when(versionService.createSnapshotOwned(TENANT, USER_ID, false, 7L, null, "v2", "{\"nodes\":[]}", 1))
                .thenReturn(89L);
        Map<String, Object> versionNoPage = gateway.createStudioVersion(TENANT, USER_ID, false, 7L, null,
                "v2", "{\"nodes\":[]}", 1);
        assertEquals("89", versionNoPage.get("versionId"));
        assertEquals("", versionNoPage.get("pageId"));
    }

    @Test
    void executeRoutesExtendedStudioContracts() {
        when(pageService.createOwned(TENANT, USER_ID, 7L, "首页", 1280, 800, 21L, 2, "{}", "bg"))
                .thenReturn(new StudioPage().setId(11L).setPageName("首页").setCanvasId(21L));
        Map<String, Object> page = gateway.execute("studio.page.create", Map.of(
                "projectId", "7", "pageName", "首页", "width", 1280, "height", 800,
                "canvasId", "21", "sortOrder", 2, "content", "{}", "background", "bg"), TENANT, USER_ID);
        assertEquals("11", page.get("pageId"));
        assertEquals("21", page.get("canvasId"));

        when(projectService.createOwned(TENANT, USER_ID, "新项目", "app", "描述", "{}", 1440, 900, "0", "u", "0"))
                .thenReturn(new StudioProject().setId(7L).setProjectName("新项目"));
        Map<String, Object> project = gateway.execute("studio.project.create", Map.of(
                "projectName", "新项目", "projectType", "app", "description", "描述",
                "libraryJson", "{}", "canvasWidth", 1440, "canvasHeight", 900,
                "status", "0", "coverUrl", "u", "starred", "0"), TENANT, USER_ID);
        assertEquals("7", project.get("projectId"));

        when(projectService.updateOwned(TENANT, USER_ID, true, 7L, 4, "新名", "app", "描述", "u",
                "{}", 1440, 900, "0")).thenReturn(5);
        Map<String, Object> projectUpdated = gateway.execute("studio.project.update", Map.of(
                "projectId", "7", "revision", 4, "projectName", "新名", "projectType", "app",
                "description", "描述", "coverUrl", "u",
                "libraryJson", "{}", "canvasWidth", 1440, "canvasHeight", 900, "status", "0"),
                TENANT, USER_ID);
        assertEquals(5, projectUpdated.get("revision"));

        when(projectService.updateOwned(TENANT, USER_ID, true, 7L, 4, "新名", "app", null, null))
                .thenReturn(6);
        Map<String, Object> projectUpdatedCompat = gateway.execute("studio.project.update", Map.of(
                "projectId", "7", "revision", 4, "projectName", "新名", "projectType", "app"),
                TENANT, USER_ID);
        assertEquals(6, projectUpdatedCompat.get("revision"));

        when(versionService.createSnapshotOwned(TENANT, USER_ID, true, 7L, 11L, "v1", "{\"nodes\":[]}", 3))
                .thenReturn(88L);
        Map<String, Object> version = gateway.execute("studio.version.create", Map.of(
                "projectId", "7", "pageId", "11", "versionLabel", "v1",
                "snapshot", "{\"nodes\":[]}", "nodeCount", 3), TENANT, USER_ID);
        assertEquals("88", version.get("versionId"));

        when(versionService.createSnapshotOwned(TENANT, USER_ID, true, 7L, 11L, "v2"))
                .thenReturn(90L);
        Map<String, Object> versionCompat = gateway.execute("studio.version.create", Map.of(
                "projectId", "7", "pageId", "11", "versionLabel", "v2"), TENANT, USER_ID);
        assertEquals("90", versionCompat.get("versionId"));

        when(canvasService.updateOwned(TENANT, USER_ID, true, 21L, 3, null, null, null, ""))
                .thenReturn(4);
        Map<String, Object> canvas = gateway.execute("studio.canvas.update", Map.of(
                "canvasId", "21", "revision", 3, "background", ""), TENANT, USER_ID);
        assertEquals(4, canvas.get("revision"));
    }
}
