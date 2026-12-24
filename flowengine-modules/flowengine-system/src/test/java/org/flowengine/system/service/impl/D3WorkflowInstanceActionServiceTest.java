package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD3WorkflowInstance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD3WorkflowInstanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D3-01-02 Workflow 实例状态机核心不变量单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3WorkflowInstanceActionServiceTest {

    @Mock SysD3WorkflowInstanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeAll
    static void initLambdaCache() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), SysD3WorkflowInstance.class);
    }

    private D3WorkflowInstanceActionService service() {
        return new D3WorkflowInstanceActionService(mapper, new D3ActionSupport(outboxMapper, objectMapper));
    }

    private LoginUser user(Long userId, String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private SysD3WorkflowInstance row(String status, Long starter, Long assignee) {
        SysD3WorkflowInstance r = new SysD3WorkflowInstance();
        r.setId(10L);
        r.setTenantId("000000");
        r.setInstanceKey("leave-2026-001");
        r.setModelKey("leave.flow");
        r.setTitle("请假申请");
        r.setStatus(status);
        r.setStarterId(starter);
        r.setCurrentAssignee(assignee);
        r.setNodesJson("[{\"key\":\"mgr\"}]");
        r.setFlowSvgXml("<svg/>");
        r.setPrintJson("{\"template\":\"leave\"}");
        return r;
    }

    @Test
    void shouldStartRunningInstanceAndBeIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, row("RUNNING", 1L, 2L));
            Map<String, Object> first = service().start(
                    Map.of("instanceKey", "leave-2026-001", "modelKey", "leave.flow", "assignee", 2L), "req-1");
            assertEquals("RUNNING", first.get("status"));
            assertEquals(2L, first.get("currentAssignee"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, org.mockito.Mockito.times(1)).insert(any(SysD3WorkflowInstance.class));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            assertEquals(true, service().start(Map.of(), "req-1").get("idempotent"));
            verify(mapper, org.mockito.Mockito.times(1)).insert(any(SysD3WorkflowInstance.class));
        }
    }

    @Test
    void shouldRejectStartWithoutAssignee() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().start(Map.of("instanceKey", "k1", "modelKey", "m1"), "req-2"));
            assertTrue(ex.getMessage().contains("D3_ASSIGNEE_REQUIRED"));
            verify(mapper, never()).insert(any(SysD3WorkflowInstance.class));
        }
    }

    @Test
    void shouldApproveByCurrentAssignee() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L), row("APPROVED", 1L, null));
            when(mapper.update(any(), any())).thenReturn(1);
            assertEquals("APPROVED", service().approve(10L, "同意").get("status"));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldBlockApproveByNonAssignee() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(3L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(3L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(3L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L));
            when(mapper.update(any(), any())).thenReturn(0);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().approve(10L, "越权"));
            assertTrue(ex.getMessage().contains("D3_WORKFLOW_STATE_CONFLICT"));
            verify(outboxMapper, never()).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldRejectByCurrentAssigneeWithRejectPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:task:reject"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L), row("REJECTED", 1L, null));
            when(mapper.update(any(), any())).thenReturn(1);
            assertEquals("REJECTED", service().reject(10L, "材料不全").get("status"));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldTransferToAnotherAssignee() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:task:forward"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L), row("RUNNING", 1L, 9L));
            when(mapper.update(any(), any())).thenReturn(1);
            Map<String, Object> out = service().transfer(10L, 9L);
            assertEquals("RUNNING", out.get("status"));
            assertEquals(9L, out.get("currentAssignee"));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldBlockTransferToSelf() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:task:forward"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().transfer(10L, 2L));
            assertTrue(ex.getMessage().contains("D3_TRANSFER_SELF_FORBIDDEN"));
            verify(mapper, never()).update(any(), any());
        }
    }

    @Test
    void shouldWithdrawByStarterOnly() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L), row("WITHDRAWN", 1L, null));
            when(mapper.update(any(), any())).thenReturn(1);
            assertEquals("WITHDRAWN", service().withdraw(10L).get("status"));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldBlockWithdrawByNonStarter() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L));
            when(mapper.update(any(), any())).thenReturn(0);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().withdraw(10L));
            assertTrue(ex.getMessage().contains("D3_WORKFLOW_STATE_CONFLICT"));
            verify(outboxMapper, never()).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldUrgeAndPrintAndFlowChartReadOnly() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "workflow:step:edit", "workflow:task:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L));
            assertEquals("RUNNING", service().urge(10L).get("status"));
            assertEquals("<svg/>", service().flowChart(10L).get("flowSvgXml"));
            assertEquals("{\"template\":\"leave\"}", service().print(10L).get("printJson"));
            verify(mapper, never()).update(any(), any());
            verify(outboxMapper, org.mockito.Mockito.times(2)).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldRejectCrossTenantInstance() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            when(mapper.selectById(10L)).thenReturn(row("RUNNING", 1L, 2L));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().urge(10L));
            assertTrue(ex.getMessage().contains("D3_INSTANCE_NOT_FOUND"));
        }
    }
}
