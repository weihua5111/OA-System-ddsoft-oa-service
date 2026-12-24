package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD3WorkflowModel;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD3WorkflowModelMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D3-01-01 Workflow 模型治理核心不变量单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3WorkflowModelActionServiceTest {

    @Mock SysD3WorkflowModelMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private D3WorkflowModelActionService service() {
        return new D3WorkflowModelActionService(mapper, new D3ActionSupport(outboxMapper, objectMapper), objectMapper);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private String validModel() {
        return "{\"modelKey\":\"leave.flow\",\"modelName\":\"请假流程\",\"formKey\":\"leave_form\","
                + "\"steps\":[{\"key\":\"start\",\"type\":\"START\"},{\"key\":\"mgr\",\"type\":\"APPROVAL\"},"
                + "{\"key\":\"end\",\"type\":\"END\"}],"
                + "\"variables\":[{\"key\":\"days\",\"type\":\"NUMBER\"}],"
                + "\"conditions\":[{\"stepKey\":\"mgr\",\"variableKey\":\"days\"}],"
                + "\"permissions\":[\"workflow:task:query\"],\"notify\":[],\"favorite\":[],\"macro\":[],"
                + "\"modelEditorJson\":\"<editor/>\",\"modelSvgXml\":\"<svg/>\",\"formJson\":\"{}\"}";
    }

    private SysD3WorkflowModel row(String status, String origin) {
        SysD3WorkflowModel r = new SysD3WorkflowModel();
        r.setId(10L);
        r.setTenantId("000000");
        r.setModelKey("leave.flow");
        r.setModelName("请假流程");
        r.setVersion(1);
        r.setStatus(status);
        r.setOrigin(origin);
        r.setFormKey("leave_form");
        r.setModelJson(validModel());
        r.setStepsJson("[{\"key\":\"start\",\"type\":\"START\"},{\"key\":\"mgr\",\"type\":\"APPROVAL\"},"
                + "{\"key\":\"end\",\"type\":\"END\"}]");
        r.setVariablesJson("[{\"key\":\"days\",\"type\":\"NUMBER\"}]");
        r.setModelEditorJson("<editor/>");
        r.setModelSvgXml("<svg/>");
        r.setFormJson("{}");
        return r;
    }

    @Test
    void shouldSaveValidModelAndBeIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(null, row("DRAFT", "HUMAN"));
            Map<String, Object> first = service().save(validModel(), "req-1", false);
            assertEquals("DRAFT", first.get("status"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, times(1)).insert(any(SysD3WorkflowModel.class));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            Map<String, Object> dup = service().save(validModel(), "req-1", false);
            assertEquals(true, dup.get("idempotent"));
            verify(mapper, times(1)).insert(any(SysD3WorkflowModel.class));
        }
    }

    @Test
    void shouldRejectInvalidModelSchema() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            String broken = "{\"modelKey\":\"bad.flow\",\"modelName\":\"坏流程\",\"formKey\":\"f\","
                    + "\"steps\":[{\"key\":\"s1\",\"type\":\"APPROVAL\"},{\"key\":\"s1\",\"type\":\"END\"}]}";
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save(broken, "req-2", false));
            assertTrue(ex.getMessage().contains("D3_WORKFLOW_MODEL_SCHEMA_INVALID"));
            assertTrue(ex.getMessage().contains("START"));
            assertTrue(ex.getMessage().contains("重复"));
            verify(mapper, never()).insert(any(SysD3WorkflowModel.class));
        }
    }

    @Test
    void shouldForbidAiDraftPublish() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "AI_DRAFT"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().publish(10L, false));
            assertTrue(ex.getMessage().contains("D3_WORKFLOW_AI_PUBLISH_FORBIDDEN"));
            verify(mapper, never()).updateById(any(SysD3WorkflowModel.class));
        }
    }

    @Test
    void shouldPublishAndDeprecatePreviousActive() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysD3WorkflowModel draft = row("DRAFT", "HUMAN");
            SysD3WorkflowModel previous = row("ACTIVE", "HUMAN");
            previous.setId(9L);
            when(mapper.selectById(10L)).thenReturn(draft);
            when(mapper.selectList(any())).thenReturn(List.of(previous), List.of(previous, draft));
            assertEquals("ACTIVE", service().publish(10L, false).get("status"));
            assertEquals("DEPRECATED", previous.getStatus());
            assertEquals(2, draft.getVersion());
            verify(outboxMapper, times(1)).insertJsonb(any(SysEventOutbox.class));
        }
    }

    @Test
    void shouldDiscoverStepsAndVariablesFromActiveRegistry() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectList(any())).thenReturn(List.of(row("ACTIVE", "HUMAN")));
            Map<String, Object> reg = service().registry();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> steps = (List<Map<String, Object>>) reg.get("steps");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> vars = (List<Map<String, Object>>) reg.get("variables");
            assertEquals(3, steps.size());
            assertEquals(1, vars.size());
            assertEquals("mgr", steps.get(1).get("stepKey"));
            assertEquals("NUMBER", vars.get(0).get("type"));
        }
    }

    @Test
    void shouldRenderLegacySnapshotVerbatim() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:query"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "LEGACY"));
            Map<String, Object> out = service().render(10L);
            assertEquals(Boolean.TRUE, out.get("legacyParity"));
            assertEquals("<editor/>", out.get("modelEditorJson"));
            assertEquals("<svg/>", out.get("modelSvgXml"));
            assertEquals("leave_form", out.get("formKey"));
        }
    }

    @Test
    void shouldRejectCrossTenantModel() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workflow:step:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "HUMAN"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().publish(10L, false));
            assertTrue(ex.getMessage().contains("D3_WORKFLOW_MODEL_NOT_FOUND"));
        }
    }
}
