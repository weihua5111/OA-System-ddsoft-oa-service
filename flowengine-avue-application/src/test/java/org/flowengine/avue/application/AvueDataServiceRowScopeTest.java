package org.flowengine.avue.application;

import org.flowengine.avue.application.support.AvueInstanceColumnService;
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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * E2 数据级权限的越权收口测试（计划 7/E2，F4 用例 4 的写侧延伸）。
 * <p>
 * 意图：page 早就按 row_scope 过滤了，但 get/edit/delete 没带——知道别人行 ID 就能
 * 直读直改直删，三档形同虚设。这里钉死单行读、单行改、批量删都必须拼同一个
 * appendRowScope 谓词（self→create_by、dept→dept_id、all→不加），
 * 越权行命中 0 行时与"不存在"同口径报错，不泄露"存在但无权"的信息。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AvueDataServiceRowScopeTest {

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
        // 20261129 P0-4 后租户谓词无条件收口，租户值取自 TenantHelper 上下文（不再用方法参数）
        tenantHelper = mockStatic(TenantHelper.class);
        tenantHelper.when(TenantHelper::getTenantIdOrDefault).thenReturn("123");
        // 默认无公式配置；lenient：提前抛错的用例不走公式链路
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

    private void bind(String rowScope) {
        when(bindingService.resolve("cfg1")).thenReturn(new FeAvueBinding()
                .setConfigId("cfg1").setBindType("form")
                .setFormKey("fd_1").setFormVersion(1).setAddBehavior("crud").setRowScope(rowScope));
        when(tableMetaService.resolve("fd_1", 1)).thenReturn(
                new AvueTableMetaService.TableMeta("fe_frm_fd_1_v1", "fd_1", 1,
                        List.of(meta("name", "VARCHAR"))));
    }

    // ===================== get：单行读必须带范围谓词 =====================

    @Test
    void get_selfScope_filtersByCreateBy() {
        bind("self");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.get("cfg1", "123"));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrueContains(sql.getValue(), "AND create_by = ?");
        assertTrueContains(sql.getValue(), "AND tenant_id = ?");
        // 参数序：主键 → 租户 → 范围值；主键转 long 后仍按参数绑定，不拼进 SQL
        assertEquals(123L, args.getValue()[0]);
        assertEquals("123", args.getValue()[1]);
        assertEquals("U1", args.getValue()[2]);
    }

    @Test
    void get_deptScope_filtersByDeptId() {
        bind("dept");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.get("cfg1", "123"));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrueContains(sql.getValue(), "AND dept_id = ?");
        assertTrueContains(sql.getValue(), "AND tenant_id = ?");
        assertEquals("123", args.getValue()[1]);
        assertEquals("10", args.getValue()[2]);
    }

    /** all 档不加创建人/部门谓词，但 P0-4 后仍带租户谓词（列清单里的 create_by/dept_id 是展示列，不是过滤） */
    @Test
    void get_allScope_noRowFilter() {
        bind("all");
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThrows(ServiceException.class, () -> service.get("cfg1", "123"));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).queryForList(sql.capture(), args.capture());
        assertTrueContains(sql.getValue(), "WHERE id = ? AND del_flag = 0");
        assertTrueContains(sql.getValue(), "AND tenant_id = ?");
        assertFalse(sql.getValue().contains("AND create_by = ?"), sql.getValue());
        assertFalse(sql.getValue().contains("AND dept_id = ?"), sql.getValue());
        assertEquals(2, args.getValue().length, "all 档只绑主键与租户两个参数（P0-4 租户谓词无条件收口）");
    }

    // ===================== edit：单行改必须把范围并进 UPDATE 谓词 =====================

    @Test
    void edit_selfScope_appendsScopeToWhere() {
        bind("self");
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);

        assertThrows(ServiceException.class, () -> service.edit("cfg1", "123", Map.of("name", "x")));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(sql.capture(), args.capture());
        assertTrueContains(sql.getValue(), "WHERE id = ? AND del_flag = 0");
        assertTrueContains(sql.getValue(), "AND create_by = ?");
        assertTrueContains(sql.getValue(), "AND tenant_id = ?");
        // 参数尾序钉死：… → id → 租户 → 范围值，防止把范围值绑到主键位上
        Object[] tail = args.getValue();
        assertEquals(123L, tail[tail.length - 3]);
        assertEquals("123", tail[tail.length - 2]);
        assertEquals("U1", tail[tail.length - 1]);
    }

    /** 越权行 UPDATE 命中 0 行，与不存在同口径报错 */
    @Test
    void edit_foreignRow_reportsNotFound() {
        bind("self");
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.edit("cfg1", "123", Map.of("name", "x")));
        assertEquals("数据不存在或已被删除", ex.getMessage());
    }

    // ===================== delete：批量删必须把范围并进 IN 谓词 =====================

    @Test
    void delete_selfScope_appendsScopeToWhere() {
        bind("self");
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0);

        assertEquals(0, service.delete("cfg1", List.of("1", "2")));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).update(sql.capture(), args.capture());
        assertTrueContains(sql.getValue(), "id IN (?,?)");
        assertTrueContains(sql.getValue(), "AND create_by = ?");
        assertTrueContains(sql.getValue(), "AND tenant_id = ?");
        assertEquals("123", args.getValue()[args.getValue().length - 2]);
        assertEquals("U1", args.getValue()[args.getValue().length - 1]);
    }

    @Test
    void delete_allScope_noRowFilter() {
        bind("all");
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(2);

        assertEquals(2, service.delete("cfg1", List.of("1", "2")));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sql.capture(), any(Object[].class));
        assertFalse(sql.getValue().contains("create_by"), sql.getValue());
        assertFalse(sql.getValue().contains("dept_id"), sql.getValue());
    }

    private static void assertTrueContains(String actual, String expected) {
        if (!actual.contains(expected)) {
            throw new AssertionError("SQL 应包含 [" + expected + "]，实际：" + actual);
        }
    }
}
