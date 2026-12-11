package org.flowengine.avue.application;

import org.flowengine.avue.application.support.AvueInstanceColumnService;
import org.flowengine.avue.application.support.AvueSubmitContext;
import org.flowengine.avue.application.support.AvueSubmitHook;
import org.flowengine.avue.application.support.AvueTableMetaService;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据执行器入口校验 / 行ID解析 / 钩子分发 / 搜索转义的行为锁定（重构前基线）。
 * <p>
 * 意图：把纯规则收进领域之前钉死现状——resolveTarget 三段校验文案与顺序、
 * parseRowId 空白/格式文案与 trim 语义、删除空选择文案、crud 直存系统列回填、
 * freeflow 钩子上下文（_title/_freeflow 解析、null 元素剔除、非列表落空）、
 * 未知行为尚未接线文案、编辑无可写字段静默返回、LIKE 字面量转义与数值列判定。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueDataServiceBehaviorLockTest {

    @Mock
    private AvueBindingService bindingService;
    @Mock
    private AvueTableMetaService tableMetaService;
    @Mock
    private AvueInstanceColumnService instanceColumnService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private List<AvueSubmitHook> submitHooks;
    @Mock
    private FormulaConfigService formulaConfigService;

    @InjectMocks
    private AvueDataService service;

    private MockedStatic<LoginHelper> loginHelper;
    private MockedStatic<TenantHelper> tenantHelper;

    @BeforeEach
    void mockLogin() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("U1");
        loginHelper.when(LoginHelper::getDeptId).thenReturn(10L);
        tenantHelper = mockStatic(TenantHelper.class);
        tenantHelper.when(TenantHelper::getTenantIdOrDefault).thenReturn("123");
        lenient().when(formulaConfigService.resolve(anyString()))
                .thenReturn(FormulaConfigService.RuntimeConfig.EMPTY);
    }

    @AfterEach
    void closeLogin() {
        loginHelper.close();
        tenantHelper.close();
    }

    private static FrmFieldMetaPO meta(String fieldName, String dbType) {
        FrmFieldMetaPO m = new FrmFieldMetaPO();
        m.setTableId(1L);
        m.setFieldName(fieldName);
        m.setDbColumn("f_" + fieldName);
        m.setDbComment(fieldName);
        m.setDbType(dbType);
        m.setDbLength(255);
        m.setDbDecimal(0);
        m.setNullable((short) 1);
        m.setWidgetType("input");
        return m;
    }

    private void bind(String behavior) {
        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding()
                .setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior(behavior)
                .setProcKey("pk").setRowScope("self"));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1,
                        List.of(meta("name", "VARCHAR"))));
    }

    // ==================== resolveTarget：入口校验 ====================

    @Test
    void 入口校验_配置ID空白拒绝且不查绑定() {
        assertEquals("配置ID不能为空", assertThrows(ServiceException.class,
                () -> service.get(" ", "1")).getMessage());
        verify(bindingService, never()).resolve(anyString());
    }

    @Test
    void 入口校验_未绑定三种形态同文案() {
        when(bindingService.resolve("cfg1")).thenReturn(null);
        assertEquals("该表格尚未绑定数据来源，请先在配置器中绑定表单",
                assertThrows(ServiceException.class, () -> service.get("cfg1", "1")).getMessage());

        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding().setBindType(""));
        assertEquals("该表格尚未绑定数据来源，请先在配置器中绑定表单",
                assertThrows(ServiceException.class, () -> service.get("cfg1", "1")).getMessage());

        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding().setBindType("none"));
        assertEquals("该表格尚未绑定数据来源，请先在配置器中绑定表单",
                assertThrows(ServiceException.class, () -> service.get("cfg1", "1")).getMessage());
    }

    @Test
    void 入口校验_表单未发布两种形态同文案() {
        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding()
                .setBindType("form").setFormKey("fd_1").setFormVersion(1));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(null);
        assertEquals("绑定的表单尚未发布生成物理表：fd_1",
                assertThrows(ServiceException.class, () -> service.get("cfg1", "1")).getMessage());

        when(tableMetaService.resolve("fd_1", 1)).thenReturn(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1, List.of()));
        assertEquals("绑定的表单尚未发布生成物理表：fd_1",
                assertThrows(ServiceException.class, () -> service.get("cfg1", "1")).getMessage());
    }

    // ==================== parseRowId：行ID解析 ====================

    @Test
    void 行ID校验_空白拒绝文案_读写删同口径() {
        bind("crud");
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> service.get("cfg1", " ")).getMessage());
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> service.edit("cfg1", null, Map.of("name", "x"))).getMessage());
        assertEquals("数据ID不能为空", assertThrows(ServiceException.class,
                () -> service.delete("cfg1", List.of(""))).getMessage());
    }

    @Test
    void 行ID校验_非数字拒绝文案() {
        bind("crud");
        assertEquals("数据ID格式错误", assertThrows(ServiceException.class,
                () -> service.get("cfg1", "abc")).getMessage());
    }

    @Test
    void 行ID解析_首尾空白trim后按long参数绑定() {
        bind("crud");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.get("cfg1", " 12 "));

        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(anyString(), args.capture());
        assertEquals(12L, args.getValue()[0]);
    }

    @Test
    void 删除校验_空列表拒绝文案() {
        bind("crud");
        assertEquals("请选择要删除的数据", assertThrows(ServiceException.class,
                () -> service.delete("cfg1", List.of())).getMessage());
    }

    // ==================== add：crud 直存与钩子分发 ====================

    @Test
    void 新增crud_返回行ID与实例ID并回填系统列() {
        bind("crud");
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(55L);

        Map<String, Object> result = service.add("cfg1", Map.of("name", "x", "unknown", "y"));

        assertEquals("55", result.get("rowId"));
        assertNotNull(result.get("instId"));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForObject(sql.capture(), eq(Long.class), args.capture());
        assertTrue(sql.getValue().contains("RETURNING id"), sql.getValue());
        assertTrue(sql.getValue().contains("\"f_name\""), sql.getValue());
        assertFalse(sql.getValue().contains("unknown"), sql.getValue());
        assertTrue(sql.getValue().contains("inst_id"), sql.getValue());
        assertTrue(sql.getValue().contains("tenant_id"), sql.getValue());
        // 系统列参数：starter/create_by=U1、dept_id 字符串化、租户值
        List<Object> argList = List.of(args.getValue());
        assertTrue(argList.contains("U1"));
        assertTrue(argList.contains("10"));
        assertTrue(argList.contains("123"));
        assertTrue(argList.contains("fd_1"));
    }

    @Test
    void 新增freeflow_钩子上下文携带标题与用户解析() {
        bind("freeflow");
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(55L);
        AvueSubmitHook hook = mock(AvueSubmitHook.class);
        when(hook.supports("freeflow")).thenReturn(true);
        when(submitHooks.iterator()).thenReturn(List.of(hook).iterator());

        Map<String, Object> freeflow = new HashMap<>();
        freeflow.put("targetUsers", java.util.Arrays.asList("u1", null, 2));
        freeflow.put("ccUsers", "notalist");
        Map<String, Object> data = new HashMap<>();
        data.put("name", "x");
        data.put("_title", "标题");
        data.put("_freeflow", freeflow);

        service.add("cfg1", data);

        ArgumentCaptor<AvueSubmitContext> context = ArgumentCaptor.forClass(AvueSubmitContext.class);
        verify(hook).afterSubmit(context.capture());
        assertEquals("cfg1", context.getValue().getConfigId());
        assertEquals("55", context.getValue().getRowId());
        assertEquals("fd_1", context.getValue().getFormKey());
        assertEquals(1, context.getValue().getFormVersion());
        assertEquals("fe_frm_fd_1_v1", context.getValue().getTableName());
        assertEquals("pk", context.getValue().getProcKey());
        assertEquals("标题", context.getValue().getTitle());
        // null 元素剔除、非字符串 toString；非列表抄送落空列表
        assertEquals(List.of("u1", "2"), context.getValue().getTargetUsers());
        assertEquals(List.of(), context.getValue().getCcUsers());
        // 钩子拿到的是白名单过滤后的物理列值
        assertEquals(Map.of("f_name", "x"), context.getValue().getData());
    }

    @Test
    void 新增未知行为_尚未接线文案() {
        bind("weird");
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(55L);
        when(submitHooks.iterator()).thenReturn(List.<AvueSubmitHook>of().iterator());

        assertEquals("新建行为 weird 尚未接线", assertThrows(ServiceException.class,
                () -> service.add("cfg1", Map.of("name", "x"))).getMessage());
    }

    @Test
    void 编辑_无可写字段静默返回不发SQL() {
        bind("crud");
        service.edit("cfg1", "1", Map.of("_x", 1, "unknown", 2));
        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
    }

    // ==================== page：搜索转义与数值判定 ====================

    private void stubPage() {
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenReturn(0L);
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
    }

    @Test
    void 搜索_LIKE通配符按字面量转义() {
        bind("crud");
        stubPage();

        service.page("cfg1", 1, 20, Map.of("name", "a%b_c\\d"), null, null);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrue(sql.getValue().contains("LIKE ? ESCAPE '\\'"), sql.getValue());
        // 先转义反斜杠再转义 % 与 _：%a\%b\_c\\d%
        assertEquals("%a\\%b\\_c\\\\d%", args.getValue()[args.getValue().length - 3]);
    }

    @Test
    void 搜索_数值列数字串按等值比较() {
        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding()
                .setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior("crud").setRowScope("self"));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1,
                        List.of(meta("age", "INT"))));
        stubPage();

        service.page("cfg1", 1, 20, Map.of("age", "12"), null, null);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrue(sql.getValue().contains("= ?::int"), sql.getValue());
        assertEquals("12", args.getValue()[args.getValue().length - 3]);
    }

    @Test
    void 搜索_数值列非数字串退化为LIKE() {
        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding()
                .setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior("crud").setRowScope("self"));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1,
                        List.of(meta("age", "INT"))));
        stubPage();

        service.page("cfg1", 1, 20, Map.of("age", "abc"), null, null);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrue(sql.getValue().contains("LIKE ? ESCAPE '\\'"), sql.getValue());
        assertEquals("%abc%", args.getValue()[args.getValue().length - 3]);
    }

    @Test
    void 搜索_非法键下划线键与空白串忽略() {
        bind("crud");
        stubPage();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("unknown", "x");
        params.put("_skip", "y");
        params.put("name", "  ");

        service.page("cfg1", 1, 20, params, null, null);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sql.capture(), any(Object[].class));
        assertFalse(sql.getValue().contains("AND \"f_name\""), sql.getValue());
        assertFalse(sql.getValue().contains("LIKE"), sql.getValue());
    }

    // ==================== get：回显转换 ====================

    @Test
    void 回显_雪花主键转字符串防精度丢失() {
        bind("crud");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 9007199254740993L);
        row.put("f_name", "x");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(row));

        Map<String, Object> record = service.get("cfg1", "9007199254740993");

        assertEquals("9007199254740993", record.get("id"));
        assertEquals("x", record.get("name"));
    }
}