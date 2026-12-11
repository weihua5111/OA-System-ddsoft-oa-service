package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.service.OaTaskAutomationService;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.flowengine.oaproject.controller.task.ControllerContractSupport.UID;
import static org.flowengine.oaproject.controller.task.ControllerContractSupport.bind;
import static org.flowengine.oaproject.controller.task.ControllerContractSupport.invoke;
import static org.flowengine.oaproject.controller.task.ControllerContractSupport.method;
import static org.flowengine.oaproject.controller.task.ControllerContractSupport.prodStyleMapper;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OaTaskAutomationController 行为/契约锁定测试（M3 oaproject 7→0 前置安全网）。
 *
 * <p>锁定口径与 OaTaskConfigControllerContractTest 一致：地址/请求方式/
 * 权限注解逐字不变，JSON 全字段经生产语义绑定后逐字段透传应用服务。
 * 绑定目标类型取自方法签名反射，替换 @RequestBody 绑定类型无需改本测试。
 */
@Tag("dev")
@DisplayName("自动化规则控制器契约锁定")
class OaTaskAutomationControllerContractTest {

    private final OaTaskAutomationService automationService = mock(OaTaskAutomationService.class);
    private final OaTaskAutomationController controller = new OaTaskAutomationController(automationService);
    private final ObjectMapper om = prodStyleMapper();

    private static final String AUTOMATION_JSON = """
            {"id":11,"name":"到期提醒","projectId":22,"triggerType":"due","actionType":"notify",
             "enabled":1,"triggerConfig":"{\\"to\\":3}","actionConfig":"{\\"text\\":\\"hi\\"}",
             "createBy":44,"createTime":"2026-12-12 10:00:00","updateBy":55,
             "updateTime":"2026-12-13 11:00:00","delFlag":0,"tenantId":"000000"}""";

    @Test
    @DisplayName("规则保存：JSON 全字段透传服务且响应 data 为字符串 ID")
    void 规则保存JSON全字段透传服务且响应data为字符串ID() throws Throwable {
        when(automationService.save(any(CollabTaskAutomation.class), eq(UID))).thenReturn(5L);
        Method m = method(OaTaskAutomationController.class, "save");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, AUTOMATION_JSON));
            assertEquals(200, r.getCode());
            assertEquals("操作成功", r.getMsg());
            assertEquals(5L, r.getData());
            assertTrue(om.writeValueAsString(r).contains("\"data\":\"5\""));
        }
        ArgumentCaptor<CollabTaskAutomation> cap = ArgumentCaptor.forClass(CollabTaskAutomation.class);
        verify(automationService).save(cap.capture(), eq(UID));
        CollabTaskAutomation po = cap.getValue();
        assertEquals(11L, po.getId());
        assertEquals("到期提醒", po.getName());
        assertEquals(22L, po.getProjectId());
        assertEquals("due", po.getTriggerType());
        assertEquals("notify", po.getActionType());
        assertEquals(1, po.getEnabled());
        assertEquals("{\"to\":3}", po.getTriggerConfig());
        assertEquals("{\"text\":\"hi\"}", po.getActionConfig());
        assertEquals(44L, po.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 12, 13, 11, 0, 0), po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("端点地址/请求方式/RequestBody/权限注解逐字锁定")
    void 端点地址请求方式与权限注解逐字锁定() {
        RequestMapping root = OaTaskAutomationController.class.getAnnotation(RequestMapping.class);
        assertArrayEquals(new String[]{"/oa/task/automation"}, root.value());

        Method save = method(OaTaskAutomationController.class, "save");
        assertArrayEquals(new String[]{"/save"}, save.getAnnotation(PostMapping.class).value());
        assertNotNull(save.getParameters()[0].getAnnotation(RequestBody.class));
        assertArrayEquals(new String[]{"task:task:edit"}, save.getAnnotation(SaCheckPermission.class).value());

        Method list = method(OaTaskAutomationController.class, "list");
        assertArrayEquals(new String[]{"/list"}, list.getAnnotation(GetMapping.class).value());
        Method delete = method(OaTaskAutomationController.class, "delete");
        assertArrayEquals(new String[]{"/{id}"}, delete.getAnnotation(DeleteMapping.class).value());
        assertArrayEquals(new String[]{"task:task:edit"}, delete.getAnnotation(SaCheckPermission.class).value());
        Method logs = method(OaTaskAutomationController.class, "logs");
        assertArrayEquals(new String[]{"/logs"}, logs.getAnnotation(GetMapping.class).value());
    }

    @Test
    @DisplayName("查询/删除/日志端点委托透传")
    void 查询删除日志端点委托透传() throws Throwable {
        List<CollabTaskAutomation> rules = List.of();
        when(automationService.list(22L)).thenReturn(rules);
        List<Map<String, Object>> logs = List.of();
        when(automationService.logs(5L, 50)).thenReturn(logs);

        assertSame(rules, invoke(method(OaTaskAutomationController.class, "list"), controller, 22L).getData());
        invoke(method(OaTaskAutomationController.class, "delete"), controller, 11L);
        verify(automationService).delete(11L);
        assertSame(logs, invoke(method(OaTaskAutomationController.class, "logs"), controller, 5L, 50).getData());
    }
}