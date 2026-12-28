package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.BusinessException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.system.service.impl.D3AuditTrailService;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.service.FavoriteProcessApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessDefinitionApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceManagementService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceStatisticsService;
import org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessOperateLogService;
import org.flowengine.workflow.application.workflow.service.WorkflowFavoriteApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowSubscriptionApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowUrgeApplicationService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * D-11 / B-12 覆盖率补测：ProcessInstanceController.start 的经典渠道身份校验、
 * 审计账本写入与 D3WorkflowInstanceStarted 声明事件发布（含未装配/发布失败/未登录分支）。
 */
@Tag("local")
@Tag("dev")
class ProcessInstanceControllerStartAuditTest {

    private static final String TENANT = "000000";

    private ProcessInstanceApplicationService appService;
    private D3AuditTrailService auditTrail;
    private EventBackboneActionPort eventBackbone;

    private ProcessInstanceController controller(boolean withAudit, boolean withBackbone) {
        appService = mock(ProcessInstanceApplicationService.class);
        ProcessInstanceController c = new ProcessInstanceController(
                appService,
                mock(ProcessInstanceStatisticsService.class),
                mock(WorkflowUrgeApplicationService.class),
                mock(WorkflowSubscriptionApplicationService.class),
                mock(WorkflowFavoriteApplicationService.class),
                mock(FavoriteProcessApplicationService.class),
                mock(ProcessDefinitionApplicationService.class),
                mock(ProcessOperateLogService.class),
                mock(ProcessInstanceManagementService.class),
                mock(ProcessMonitorApplicationService.class));
        if (withAudit) {
            auditTrail = mock(D3AuditTrailService.class);
            c.setAuditTrail(auditTrail);
        }
        if (withBackbone) {
            eventBackbone = mock(EventBackboneActionPort.class);
            c.setEventBackbone(eventBackbone);
        }
        return c;
    }

    private static ProcessInstanceCreateDTO dto(boolean minimal) {
        ProcessInstanceCreateDTO dto = new ProcessInstanceCreateDTO();
        dto.setProcKey("leave");
        if (!minimal) {
            dto.setProcId("P-1");
            dto.setTitle("请假申请");
            dto.setBusinessType("LEAVE");
            dto.setVariables(new LinkedHashMap<>(Map.of("days", 2)));
        }
        return dto;
    }

    private static ProcessInstanceVO vo() {
        ProcessInstanceVO vo = new ProcessInstanceVO();
        vo.setInstId("INST-1");
        vo.setSn("SN-1");
        vo.setStatus(1);
        return vo;
    }

    @Test
    void startWritesClassicAuditAndPublishesDeclaredEventWithinTransaction() {
        ProcessInstanceController c = controller(true, true);
        when(appService.start(any(ProcessInstanceCreateDTO.class), eq("9"))).thenReturn(vo());
        when(auditTrail.record(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                anyBoolean(), anyInt(), any(), any(), anyBoolean(), any())).thenReturn("audit-classic-1");
        when(eventBackbone.publishRuntime(anyString(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenReturn(Map.of("eventId", "EV-1"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("9");
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

            var resp = c.start(dto(false));
            assertEquals(200, resp.getCode());
            assertEquals("INST-1", resp.getData().getInstId());

            ArgumentCaptor<Map<String, Object>> extra = ArgumentCaptor.forClass(Map.class);
            verify(auditTrail).record(eq(TENANT), eq("workflow.instance.start"), anyString(), eq(9L),
                    eq("CLASSIC_REST"), eq("classic-rest"), any(), any(), any(), anyString(), anyString(),
                    eq(true), anyInt(), any(), any(), eq(false), extra.capture());
            Map<String, Object> detail = extra.getValue();
            assertEquals("L2", detail.get("risk"));
            assertEquals("COMMAND", detail.get("capabilityType"));
            assertEquals("SUCCESS", detail.get("outcome"));
            @SuppressWarnings("unchecked")
            Map<String, Object> input = (Map<String, Object>) detail.get("input");
            assertEquals("P-1", input.get("procId"));
            assertEquals("leave", input.get("procKey"));
            assertEquals("请假申请", input.get("title"));
            assertEquals("LEAVE", input.get("businessType"));
            @SuppressWarnings("unchecked")
            Map<String, Object> after = (Map<String, Object>) detail.get("after");
            assertEquals("INST-1", after.get("instId"));
            assertEquals("SN-1", after.get("sn"));
            assertEquals(1, after.get("status"));

            ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
            verify(eventBackbone).publishRuntime(eq("D3WorkflowInstanceStarted"), eq("1.0.0"),
                    eq("D3WorkflowInstance"), eq("INST-1"), payload.capture(), anyString());
            assertEquals("workflow.instance.start", payload.getValue().get("action"));
            assertEquals("L2", payload.getValue().get("risk"));
            assertEquals(TENANT, payload.getValue().get("tenantId"));
            assertEquals(9L, payload.getValue().get("actorId"));
            assertEquals("classic-rest", payload.getValue().get("caller"));
            assertEquals(false, payload.getValue().get("agent"));
        }
    }

    @Test
    void startMinimalDtoAndAuditOnlySkipsEventPublish() {
        ProcessInstanceController c = controller(true, false);
        when(appService.start(any(ProcessInstanceCreateDTO.class), eq("9"))).thenReturn(vo());
        when(auditTrail.record(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                anyBoolean(), anyInt(), any(), any(), anyBoolean(), any())).thenReturn("audit-classic-2");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("9");
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);

            c.start(dto(true));
            ArgumentCaptor<Map<String, Object>> extra = ArgumentCaptor.forClass(Map.class);
            verify(auditTrail).record(any(), eq("workflow.instance.start"), anyString(), eq(9L),
                    eq("CLASSIC_REST"), eq("classic-rest"), any(), any(), any(), anyString(), anyString(),
                    eq(true), anyInt(), any(), any(), eq(false), extra.capture());
            @SuppressWarnings("unchecked")
            Map<String, Object> input = (Map<String, Object>) extra.getValue().get("input");
            assertEquals("leave", input.get("procKey"));
            assertTrue(input.size() == 1, "仅设置 procKey 时 input 只含 procKey");
        }
    }

    @Test
    void startWithoutAuditAndBackboneStillSucceeds() {
        ProcessInstanceController c = controller(false, false);
        when(appService.start(any(ProcessInstanceCreateDTO.class), eq("9"))).thenReturn(vo());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("9");
            var resp = c.start(dto(true));
            assertEquals("INST-1", resp.getData().getInstId());
        }
    }

    @Test
    void startRejectsMissingLoginContextAndPublishFailurePropagates() {
        ProcessInstanceController c = controller(false, false);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(null);
            stp.when(StpUtil::getLoginIdAsString).thenThrow(new IllegalStateException("no token"));
            assertThrows(BusinessException.class, () -> c.start(dto(true)));
            verifyNoInteractions(appService);
        }

        ProcessInstanceController c2 = controller(true, true);
        when(appService.start(any(ProcessInstanceCreateDTO.class), eq("9"))).thenReturn(vo());
        when(auditTrail.record(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
                anyBoolean(), anyInt(), any(), any(), anyBoolean(), any())).thenReturn("audit-classic-3");
        when(eventBackbone.publishRuntime(anyString(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenThrow(new IllegalStateException("outbox down"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn("9");
            login.when(LoginHelper::getUserId).thenReturn(9L);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            RuntimeException failure = assertThrows(RuntimeException.class, () -> c2.start(dto(false)));
            assertNotNull(failure.getMessage());
            assertTrue(failure.getMessage().contains("ACTION_EVENT_PUBLISH_FAILED"), failure.getMessage());
        }
    }
}
