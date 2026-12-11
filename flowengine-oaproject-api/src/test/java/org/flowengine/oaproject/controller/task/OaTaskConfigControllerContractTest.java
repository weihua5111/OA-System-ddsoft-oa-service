package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.domain.model.CollabTag;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OaTaskConfigController 行为/契约锁定测试（M3 oaproject 7→0 前置安全网）。
 *
 * <p>锁定口径：接口地址/请求方式/参数名/出参结构零变化；JSON 全字段经
 * 生产语义（yyyy-MM-dd HH:mm:ss + Number→String + 未知字段忽略）绑定后
 * 逐字段透传应用服务；失败文案逐字不变。
 *
 * <p>绑定目标类型取自方法签名反射，断言一律落在 domain 接口上——
 * @RequestBody 绑定类型由 PO 替换为 api DTO 时本测试不改一字即可复验。
 */
@Tag("dev")
@DisplayName("任务配置控制器契约锁定")
class OaTaskConfigControllerContractTest {

    private final OaTaskConfigService configService = mock(OaTaskConfigService.class);
    private final OaTaskService taskService = mock(OaTaskService.class);
    private final OaTaskConfigController controller = new OaTaskConfigController(configService, taskService);
    private final ObjectMapper om = prodStyleMapper();

    private static final String FIELD_JSON = """
            {"id":11,"projectId":22,"fieldKey":"amount","fieldName":"金额","fieldType":"number",
             "required":1,"sortOrder":3,"enabled":1,"options":"[\\"A\\"]","createBy":44,
             "createTime":"2026-12-12 10:00:00","updateBy":55,"updateTime":"2026-12-13 11:00:00",
             "delFlag":0,"tenantId":"000000","unknownField":"ignored"}""";

    private static final String STATUS_JSON = """
            [{"id":1,"projectId":22,"statusCode":2,"statusName":"进行中","sortOrder":1,
              "transitions":"3,4","enabled":1,"createBy":44,"createTime":"2026-12-12 10:00:00",
              "updateBy":55,"updateTime":"2026-12-13 11:00:00","delFlag":0,"tenantId":"000000"},
             {"id":2,"projectId":22,"statusCode":3,"statusName":"已完成","sortOrder":2,
              "transitions":"","enabled":1,"createBy":44,"createTime":"2026-12-12 10:00:00",
              "updateBy":55,"updateTime":"2026-12-13 11:00:00","delFlag":0,"tenantId":"000000"}]""";

    private static final String TAG_JSON = """
            {"id":1,"name":"紧急","color":"#ff0000","useCount":3,"createBy":44,
             "createTime":"2026-12-12 10:00:00","delFlag":0,"tenantId":"000000"}""";

    private static final String SET_JSON = """
            {"id":1,"projectId":22,"name":"一期清单","sortOrder":2,"createBy":44,
             "createTime":"2026-12-12 10:00:00","updateBy":55,"updateTime":"2026-12-13 11:00:00",
             "delFlag":0,"tenantId":"000000"}""";

    private static final String VIEW_JSON = """
            {"id":1,"userId":99,"name":"我的视图","query":"{\\"status\\":2}",
             "createTime":"2026-12-12 10:00:00","updateTime":"2026-12-13 11:00:00",
             "delFlag":0,"tenantId":"000000"}""";

    private static final String FORM_JSON = """
            {"id":1,"name":"收集表","token":"tk123","projectId":22,"enabled":1,
             "fieldMapping":"{\\"title\\":\\"summary\\"}","createBy":44,
             "createTime":"2026-12-12 10:00:00","delFlag":0,"tenantId":"000000"}""";

    @Test
    @DisplayName("字段保存：JSON 全字段透传服务，响应 data 经生产语义为字符串 ID")
    void 字段保存JSON全字段透传服务且响应data为字符串ID() throws Throwable {
        when(configService.saveField(any(CollabTaskFieldDef.class), eq(UID))).thenReturn(5L);
        Method m = method(OaTaskConfigController.class, "saveField");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, FIELD_JSON));
            assertEquals(200, r.getCode());
            assertEquals("操作成功", r.getMsg());
            assertEquals(5L, r.getData());
            // Long→String 序列化语义锁定（生产 JacksonConfig Number→String）
            assertTrue(om.writeValueAsString(r).contains("\"data\":\"5\""));
        }
        ArgumentCaptor<CollabTaskFieldDef> cap = ArgumentCaptor.forClass(CollabTaskFieldDef.class);
        verify(configService).saveField(cap.capture(), eq(UID));
        CollabTaskFieldDef po = cap.getValue();
        assertEquals(11L, po.getId());
        assertEquals(22L, po.getProjectId());
        assertEquals("amount", po.getFieldKey());
        assertEquals("金额", po.getFieldName());
        assertEquals("number", po.getFieldType());
        assertEquals(1, po.getRequired());
        assertEquals(3, po.getSortOrder());
        assertEquals(1, po.getEnabled());
        assertEquals("[\"A\"]", po.getOptions());
        assertEquals(44L, po.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 12, 13, 11, 0, 0), po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("状态工作流保存：数组按序逐字段透传领域列表")
    @SuppressWarnings("unchecked")
    void 状态工作流保存按序透传领域列表() throws Throwable {
        Method m = method(OaTaskConfigController.class, "saveStatus");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, STATUS_JSON));
            assertEquals(200, r.getCode());
            assertEquals("操作成功", r.getMsg());
            assertNull(r.getData());
        }
        ArgumentCaptor<List<CollabTaskStatusConfig>> cap = ArgumentCaptor.forClass(List.class);
        verify(configService).saveStatusConfig(cap.capture(), eq(UID));
        List<CollabTaskStatusConfig> items = cap.getValue();
        assertEquals(2, items.size());
        CollabTaskStatusConfig first = items.get(0);
        assertEquals(1L, first.getId());
        assertEquals(22L, first.getProjectId());
        assertEquals(2, first.getStatusCode());
        assertEquals("进行中", first.getStatusName());
        assertEquals(1, first.getSortOrder());
        assertEquals("3,4", first.getTransitions());
        assertEquals(1, first.getEnabled());
        assertEquals(44L, first.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), first.getCreateTime());
        assertEquals(55L, first.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 12, 13, 11, 0, 0), first.getUpdateTime());
        assertEquals(0, first.getDelFlag());
        assertEquals("000000", first.getTenantId());
        CollabTaskStatusConfig second = items.get(1);
        assertEquals(2L, second.getId());
        assertEquals(3, second.getStatusCode());
        assertEquals("已完成", second.getStatusName());
        assertEquals("", second.getTransitions());
    }

    @Test
    @DisplayName("标签保存：JSON 全字段透传服务")
    void 标签保存JSON全字段透传服务() throws Throwable {
        when(configService.saveTag(any(CollabTag.class), eq(UID))).thenReturn(6L);
        Method m = method(OaTaskConfigController.class, "saveTag");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, TAG_JSON));
            assertEquals(200, r.getCode());
            assertEquals(6L, r.getData());
        }
        ArgumentCaptor<CollabTag> cap = ArgumentCaptor.forClass(CollabTag.class);
        verify(configService).saveTag(cap.capture(), eq(UID));
        CollabTag po = cap.getValue();
        assertEquals(1L, po.getId());
        assertEquals("紧急", po.getName());
        assertEquals("#ff0000", po.getColor());
        assertEquals(3, po.getUseCount());
        assertEquals(44L, po.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("任务集保存：JSON 全字段透传服务")
    void 任务集保存JSON全字段透传服务() throws Throwable {
        when(configService.saveSet(any(CollabTaskSet.class), eq(UID))).thenReturn(7L);
        Method m = method(OaTaskConfigController.class, "saveSet");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, SET_JSON));
            assertEquals(200, r.getCode());
            assertEquals(7L, r.getData());
        }
        ArgumentCaptor<CollabTaskSet> cap = ArgumentCaptor.forClass(CollabTaskSet.class);
        verify(configService).saveSet(cap.capture(), eq(UID));
        CollabTaskSet po = cap.getValue();
        assertEquals(1L, po.getId());
        assertEquals(22L, po.getProjectId());
        assertEquals("一期清单", po.getName());
        assertEquals(2, po.getSortOrder());
        assertEquals(44L, po.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(55L, po.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 12, 13, 11, 0, 0), po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("视图保存：JSON 全字段透传服务")
    void 视图保存JSON全字段透传服务() throws Throwable {
        when(configService.saveView(any(CollabTaskView.class), eq(UID))).thenReturn(8L);
        Method m = method(OaTaskConfigController.class, "saveView");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, VIEW_JSON));
            assertEquals(200, r.getCode());
            assertEquals(8L, r.getData());
        }
        ArgumentCaptor<CollabTaskView> cap = ArgumentCaptor.forClass(CollabTaskView.class);
        verify(configService).saveView(cap.capture(), eq(UID));
        CollabTaskView po = cap.getValue();
        assertEquals(1L, po.getId());
        assertEquals(99L, po.getUserId());
        assertEquals("我的视图", po.getName());
        assertEquals("{\"status\":2}", po.getQuery());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(LocalDateTime.of(2026, 12, 13, 11, 0, 0), po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("表单保存：JSON 全字段透传服务")
    void 表单保存JSON全字段透传服务() throws Throwable {
        when(configService.saveForm(any(CollabTaskForm.class), eq(UID))).thenReturn(9L);
        Method m = method(OaTaskConfigController.class, "saveForm");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));
            R<?> r = invoke(m, controller, bind(om, m, 0, FORM_JSON));
            assertEquals(200, r.getCode());
            assertEquals(9L, r.getData());
        }
        ArgumentCaptor<CollabTaskForm> cap = ArgumentCaptor.forClass(CollabTaskForm.class);
        verify(configService).saveForm(cap.capture(), eq(UID));
        CollabTaskForm po = cap.getValue();
        assertEquals(1L, po.getId());
        assertEquals("收集表", po.getName());
        assertEquals("tk123", po.getToken());
        assertEquals(22L, po.getProjectId());
        assertEquals(1, po.getEnabled());
        assertEquals("{\"title\":\"summary\"}", po.getFieldMapping());
        assertEquals(44L, po.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0, 0), po.getCreateTime());
        assertEquals(0, po.getDelFlag());
        assertEquals("000000", po.getTenantId());
    }

    @Test
    @DisplayName("保存类端点地址/请求方式/RequestBody/权限注解逐字锁定")
    void 保存类端点地址请求方式与权限注解逐字锁定() {
        RequestMapping root = OaTaskConfigController.class.getAnnotation(RequestMapping.class);
        assertArrayEquals(new String[]{"/oa/task/config"}, root.value());

        assertPost("saveField", "/field/save", "task:task:edit");
        assertPost("saveStatus", "/status/save", "task:task:edit");
        assertPost("saveTag", "/tag/save", "task:task:edit");
        assertPost("saveSet", "/set/save", "task:task:edit");
        assertPost("saveView", "/view/save", null);
        assertPost("saveForm", "/form/save", "task:task:edit");

        Method publicForm = method(OaTaskConfigController.class, "publicForm");
        assertArrayEquals(new String[]{"/form/public/{token}"}, publicForm.getAnnotation(GetMapping.class).value());
        Method submitForm = method(OaTaskConfigController.class, "submitForm");
        assertArrayEquals(new String[]{"/form/submit/{token}"}, submitForm.getAnnotation(PostMapping.class).value());
        assertNotNull(submitForm.getParameters()[1].getAnnotation(RequestBody.class));
    }

    private void assertPost(String methodName, String path, String permission) {
        Method m = method(OaTaskConfigController.class, methodName);
        assertArrayEquals(new String[]{path}, m.getAnnotation(PostMapping.class).value());
        assertNotNull(m.getParameters()[0].getAnnotation(RequestBody.class));
        SaCheckPermission check = m.getAnnotation(SaCheckPermission.class);
        if (permission == null) {
            assertNull(check);
        } else {
            assertArrayEquals(new String[]{permission}, check.value());
        }
    }

    @Test
    @DisplayName("公开表单不存在时文案逐字返回失败")
    void 公开表单不存在时文案逐字返回失败() throws Throwable {
        when(configService.formByToken("nope")).thenReturn(null);
        R<?> r = invoke(method(OaTaskConfigController.class, "publicForm"), controller, "nope");
        assertEquals(500, r.getCode());
        assertEquals("表单不存在或已停用", r.getMsg());

        R<?> s = invoke(method(OaTaskConfigController.class, "submitForm"), controller, "nope", Map.of("title", "x"));
        assertEquals(500, s.getCode());
        assertEquals("表单不存在或已停用", s.getMsg());
    }

    @Test
    @DisplayName("公开表单 fieldMapping 为空时回退空对象字符串")
    void 公开表单fieldMapping为空时回退空对象字符串() throws Throwable {
        CollabTaskForm form = mock(CollabTaskForm.class);
        when(form.getName()).thenReturn("收集表");
        when(form.getFieldMapping()).thenReturn(null);
        when(configService.formByToken("tk")).thenReturn(form);
        R<?> r = invoke(method(OaTaskConfigController.class, "publicForm"), controller, "tk");
        assertEquals(200, r.getCode());
        assertEquals(Map.of("name", "收集表", "fieldMapping", "{}"), r.getData());

        when(form.getFieldMapping()).thenReturn("{\"a\":1}");
        R<?> r2 = invoke(method(OaTaskConfigController.class, "publicForm"), controller, "tk");
        assertEquals(Map.of("name", "收集表", "fieldMapping", "{\"a\":1}"), r2.getData());
    }

    @Test
    @DisplayName("公开表单提交标题为空时文案逐字返回失败")
    void 公开表单提交标题为空时文案逐字返回失败() throws Throwable {
        CollabTaskForm form = mock(CollabTaskForm.class);
        when(configService.formByToken("tk")).thenReturn(form);
        R<?> r = invoke(method(OaTaskConfigController.class, "submitForm"), controller, "tk", Map.of("title", "  "));
        assertEquals(500, r.getCode());
        assertEquals("标题必填", r.getMsg());
    }

    @Test
    @DisplayName("公开表单提交按固定缺省组装创建DTO并透传创建人")
    void 公开表单提交按固定缺省组装创建DTO并透传创建人() throws Throwable {
        CollabTaskForm form = mock(CollabTaskForm.class);
        when(form.getProjectId()).thenReturn(22L);
        when(form.getCreateBy()).thenReturn(44L);
        when(configService.formByToken("tk")).thenReturn(form);
        when(taskService.createTask(any(OaTaskCreateDTO.class), eq(44L), eq("表单收集"))).thenReturn(42L);

        R<?> r = invoke(method(OaTaskConfigController.class, "submitForm"), controller,
                "tk", Map.of("title", "T", "description", "D"));
        assertEquals(200, r.getCode());
        assertEquals(42L, r.getData());

        ArgumentCaptor<OaTaskCreateDTO> cap = ArgumentCaptor.forClass(OaTaskCreateDTO.class);
        verify(taskService).createTask(cap.capture(), eq(44L), eq("表单收集"));
        OaTaskCreateDTO dto = cap.getValue();
        assertEquals("T", dto.title());
        assertEquals("D", dto.description());
        assertNull(dto.type());
        assertNull(dto.category());
        assertEquals(2, dto.priority());
        assertNull(dto.parentId());
        assertEquals(22L, dto.projectId());
        assertNull(dto.moduleId());
        assertNull(dto.deptId());
        assertNull(dto.planStart());
        assertNull(dto.planEnd());
        assertNull(dto.dueDate());
        assertEquals(0, dto.estHours());
        assertEquals(1, dto.weight());
        assertNull(dto.storyPoints());
        assertNull(dto.acceptanceCriteria());
        assertNull(dto.tags());
        assertNull(dto.participantIds());
        assertNull(dto.ccIds());
        assertEquals(2, dto.status());
        assertEquals(44L, dto.ownerId());
        assertNull(dto.goalIds());
        assertNull(dto.projectIds());
        assertNull(dto.customFields());
        assertNull(dto.setId());
        assertNull(dto.bizType());
        assertNull(dto.bizId());
        assertNull(dto.bizName());
    }

    @Test
    @DisplayName("公开表单提交创建人为空时回退零号用户")
    void 公开表单提交创建人为空时回退零号用户() throws Throwable {
        CollabTaskForm form = mock(CollabTaskForm.class);
        when(form.getProjectId()).thenReturn(22L);
        when(form.getCreateBy()).thenReturn(null);
        when(configService.formByToken("tk")).thenReturn(form);
        when(taskService.createTask(any(OaTaskCreateDTO.class), eq(0L), eq("表单收集"))).thenReturn(43L);

        R<?> r = invoke(method(OaTaskConfigController.class, "submitForm"), controller, "tk", Map.of("title", "T"));
        assertEquals(200, r.getCode());
        assertEquals(43L, r.getData());
        ArgumentCaptor<OaTaskCreateDTO> cap = ArgumentCaptor.forClass(OaTaskCreateDTO.class);
        verify(taskService).createTask(cap.capture(), eq(0L), eq("表单收集"));
        assertEquals("", cap.getValue().description());
        assertNull(cap.getValue().ownerId());
    }

    @Test
    @DisplayName("查询与删除端点委托及当前用户透传")
    void 查询与删除端点委托及当前用户透传() throws Throwable {
        List<CollabTaskFieldDef> fields = List.of();
        when(configService.listFields(22L)).thenReturn(fields);
        when(configService.nextStatuses(22L, 2)).thenReturn(List.of(3));
        List<CollabTaskView> views = List.of();
        when(configService.listViews(UID)).thenReturn(views);
        when(configService.taskTagIds(5L)).thenReturn(List.of(1L, 2L));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserIdStr).thenReturn(String.valueOf(UID));

            assertSame(fields, invoke(method(OaTaskConfigController.class, "listFields"), controller, 22L).getData());
            assertEquals(List.of(3), invoke(method(OaTaskConfigController.class, "nextStatuses"), controller, 22L, 2).getData());
            assertSame(views, invoke(method(OaTaskConfigController.class, "listViews"), controller).getData());
            assertEquals(List.of(1L, 2L), invoke(method(OaTaskConfigController.class, "taskTags"), controller, 5L).getData());

            invoke(method(OaTaskConfigController.class, "deleteField"), controller, 11L);
            verify(configService).deleteField(11L);
            invoke(method(OaTaskConfigController.class, "deleteTag"), controller, 12L);
            verify(configService).deleteTag(12L);
            invoke(method(OaTaskConfigController.class, "tagTask"), controller, 5L, List.of(1L, 2L));
            verify(configService).tagTask(5L, List.of(1L, 2L));
            invoke(method(OaTaskConfigController.class, "deleteSet"), controller, 13L);
            verify(configService).deleteSet(13L);
            invoke(method(OaTaskConfigController.class, "deleteView"), controller, 14L);
            verify(configService).deleteView(14L, UID);
            invoke(method(OaTaskConfigController.class, "deleteForm"), controller, 15L);
            verify(configService).deleteForm(15L);
        }
    }
}