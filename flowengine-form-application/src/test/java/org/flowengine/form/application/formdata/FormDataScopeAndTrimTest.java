package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261013-chenweihua: 表单数据的数据权限与退役字段裁剪测试（批次 B7 / F7.2 F7.3）
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>这些用例守的是权限，不是业务逻辑</b>。四档 scope 每一档的行为差异，
 * 以及 deniesAll 短路，全部都是"能跑通但会泄露数据"的类型 ——
 * 单靠 code review 看不出来，必须有断言把语义钉死。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class FormDataScopeAndTrimTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private FormTableManagerService tableManager;

    @Mock
    private FormDataDataScopeResolver dataScopeResolver;

    @InjectMocks
    private FormDataQueryService queryService;

    // ===================== F7.3 四档 scope =====================

    @Test
    @DisplayName("scope=ALL: 只附加租户隔离条件，不附加业务范围条件")
    void scopeAllNoCondition() {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        queryService.appendScopeCondition(where, args, FormDataScopeFilter.all());

        // 🔴 ALL 若被附加业务条件，等于把"全公司可见"降级；租户隔离条件必须恒在
        assertEquals(List.of("tenant_id = ?"), where, "ALL 只应有租户隔离条件，实际=" + where);
        assertEquals(java.util.Arrays.asList(org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault()), args);
    }

    @Test
    @DisplayName("scope=DEPT: 租户隔离 + dept_id IN (可见部门白名单)")
    void scopeDeptFiltersByDept() {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        queryService.appendScopeCondition(where, args,
            FormDataScopeFilter.dept(List.of("100", "101"), 1L, "alice"));

        assertEquals(2, where.size());
        assertEquals("tenant_id = ?", where.get(0));
        assertTrue(where.get(1).startsWith("dept_id IN ("), "实际=" + where.get(1));
        // 占位符个数必须与部门数一致，少一个就少过滤一个部门
        assertEquals(2, where.get(1).split("\\?").length - 1);
        assertEquals(java.util.Arrays.asList(org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault(), "100", "101"), args);
    }

    @Test
    @DisplayName("scope=DEPT_AND_CHILD: 同样按部门白名单表达（子部门在 resolver 展开）")
    void scopeDeptAndChildFiltersByDept() {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        FormDataScopeFilter filter = new FormDataScopeFilter(
            FormDataScopeEnum.DEPT_AND_CHILD, List.of("100", "102", "103"), 1L, "alice");
        queryService.appendScopeCondition(where, args, filter);

        assertEquals(2, where.size());
        assertEquals("tenant_id = ?", where.get(0));
        assertTrue(where.get(1).startsWith("dept_id IN ("));
        assertEquals(4, args.size(), "租户 + 本部门 + 2 个下级");
    }

    @Test
    @DisplayName("scope=SELF: 租户隔离 + starter = 当前用户名")
    void scopeSelfFiltersByStarter() {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        queryService.appendScopeCondition(where, args,
            FormDataScopeFilter.self(1L, "alice"));

        assertEquals(2, where.size());
        assertEquals("tenant_id = ?", where.get(0));
        assertEquals("starter = ?", where.get(1));
        assertEquals(java.util.Arrays.asList(org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault(), "alice"), args);
    }

    @Test
    @DisplayName("🔴 deniesAll：四档中三档在拿不到身份时都必须 deniesAll")
    void deniesAllWhenIdentityMissing() {
        // 部门档位但账号未分配部门
        assertTrue(FormDataScopeFilter.dept(List.of(), 1L, "alice").deniesAll());
        // 本部门及下级同理
        assertTrue(new FormDataScopeFilter(FormDataScopeEnum.DEPT_AND_CHILD, List.of(), 1L, "alice")
            .deniesAll());
        // SELF 档位但既无 userId 也无用户名
        assertTrue(FormDataScopeFilter.self(null, null).deniesAll());
        assertTrue(FormDataScopeFilter.self(null, "  ").deniesAll());
        // ALL 永远不 deniesAll
        assertFalse(FormDataScopeFilter.all().deniesAll());
    }

    @Test
    @DisplayName("🔴 deniesAll 时触库前短路：一条 SQL 都不发")
    void deniesAllShortCircuitsBeforeDb() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(dataScopeResolver.resolve(FormDataScopeEnum.DEPT))
            .thenReturn(FormDataScopeFilter.dept(List.of(), null, null));

        Map<String, Object> result = queryService.pageQuery("fd_1", 1, 1, 20, FormDataScopeEnum.DEPT);

        assertEquals(0L, ((Number) result.get("total")).longValue());
        assertTrue(((List<?>) result.get("rows")).isEmpty());
        // 🔴 这是本用例的全部价值：空 IN() 被忽略 = 放全公司
        verify(jdbcTemplate, never()).queryForList(anyString(), any(Object[].class), anyInt(), anyInt());
        verify(jdbcTemplate, never()).queryForObject(anyString(), any(Class.class), any(Object[].class));
    }

    @Test
    @DisplayName("🔴 SELF 拿不到用户名时退化为 1=0 而不是不加条件")
    void selfWithoutUsernameFailsClosed() {
        List<String> where = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        // userId 有值但用户名取不到 ⇒ starter 无从匹配
        queryService.appendScopeCondition(where, args,
            new FormDataScopeFilter(FormDataScopeEnum.SELF, List.of(), 1L, null));

        assertEquals(List.of("tenant_id = ?", "1 = 0"), where,
            "🔴 不能因为匹配不上就放行：那等于把 SELF 档位变成全公司可见");
        assertEquals(1, args.size(), "只有租户参数，无业务参数");
    }

    @Test
    @DisplayName("scope 反解：未知/空值降级为 DEPT（更严一侧），不降级为 ALL")
    void scopeFromCodeFailsClosed() {
        assertEquals(FormDataScopeEnum.DEPT, FormDataScopeEnum.fromCode(null));
        assertEquals(FormDataScopeEnum.DEPT, FormDataScopeEnum.fromCode(""));
        assertEquals(FormDataScopeEnum.DEPT, FormDataScopeEnum.fromCode("BOGUS"));
        assertEquals(FormDataScopeEnum.DEPT, FormDataScopeEnum.fromCode("dept"));
        assertEquals(FormDataScopeEnum.SELF, FormDataScopeEnum.fromCode(" self "));
        assertEquals(FormDataScopeEnum.ALL, FormDataScopeEnum.fromCode("ALL"));
    }

    // ===================== F7.2 退役字段裁剪 =====================

    @Test
    @DisplayName("F7.2: 退役字段的列不出现在返回里")
    void trimRemovesRetiredColumns() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("fe_frm_fd_1_v1"), eq("RETIRED")))
            .thenReturn(List.of("f_FoldField"));

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("f_Fkeep", "保留值");
        row.put("f_FoldField", "历史值");
        row.put("starter", "alice");

        List<Map<String, Object>> trimmed =
            queryService.trimRetiredFields("fe_frm_fd_1_v1", List.of(row));

        Map<String, Object> out = trimmed.get(0);
        assertFalse(out.containsKey("f_FoldField"), "退役字段应被裁掉");
        assertEquals("保留值", out.get("f_Fkeep"));
        assertEquals("alice", out.get("starter"), "系统列不受影响");
        // 🔴 原 Map 不能被就地修改：调用方还可能拿它做别的事
        assertTrue(row.containsKey("f_FoldField"), "不应修改入参 Map");
    }

    @Test
    @DisplayName("F4.2: 无退役字段时仍剔 f_ext 兜底列，业务列原样保留")
    void trimRemovesFallbackColumnEvenWhenNoRetired() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), anyString(), eq("RETIRED")))
            .thenReturn(List.of());

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("f_Fa", "v");
        row.put("f_ext", null);
        List<Map<String, Object>> rows = List.of(row);

        List<Map<String, Object>> trimmed = queryService.trimRetiredFields("fe_frm_fd_1_v1", rows);

        Map<String, Object> out = trimmed.get(0);
        // 🔴 f_ext 以 f_ 开头，前端数据页按行 key 并集推导列，
        //    不排除就永远多一列 null（F4.2 注释要求的「显式排除」）
        assertFalse(out.containsKey("f_ext"), "f_ext 兜底列永远不返回");
        assertEquals("v", out.get("f_Fa"), "业务列不受影响");
        // 🔴 原 Map 不能被就地修改：调用方还可能拿它做别的事
        assertTrue(row.containsKey("f_ext"), "不应修改入参 Map");
    }

    @Test
    @DisplayName("F7.2: 查退役字段失败时降级为不裁剪退役字段（f_ext 仍剔，它与 lifecycle 无关）")
    void trimDegradesGracefully() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), anyString(), eq("RETIRED")))
            .thenThrow(new RuntimeException("lifecycle 列不存在"));

        Map<String, Object> row = new LinkedHashMap<>();
        row.put("f_Fa", "v");
        row.put("f_ext", null);
        List<Map<String, Object>> rows = List.of(row);

        List<Map<String, Object>> trimmed = queryService.trimRetiredFields("fe_frm_fd_1_v1", rows);

        Map<String, Object> out = trimmed.get(0);
        // 🔴 降级方向必须是"不裁剪活跃字段"：裁掉活跃字段才是数据丢失
        assertEquals("v", out.get("f_Fa"), "降级时活跃字段必须保留");
        assertFalse(out.containsKey("f_ext"), "f_ext 是已知系统列，与 lifecycle 查询成败无关");
    }

    @Test
    @DisplayName("F7.2: 查退役字段的 SQL 必须排除系统列（只筛 f_ 前缀）")
    void retiredQueryExcludesSystemColumns() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), anyString(), eq("RETIRED")))
            .thenReturn(List.of());
        queryService.queryRetiredDbColumns("fe_frm_fd_1_v1");

        org.mockito.ArgumentCaptor<String> sqlCap = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForList(sqlCap.capture(), eq(String.class), eq("fe_frm_fd_1_v1"), eq("RETIRED"));
        String sql = sqlCap.getValue();
        // 🔴 若漏了 f_ 前缀限定，生命周期误标会把 starter/data_status 也裁掉 ⇒ 整表读不出来
        assertTrue(sql.contains("db_column LIKE"), "必须限定 f_ 前缀，实际 SQL=" + sql);
        assertTrue(sql.contains("f\\_%"), "必须只匹配业务列，实际 SQL=" + sql);
    }

    // ===================== F7.5 实时行数 =====================

    @Test
    @DisplayName("F7.5: countRealRows 以实时 count(*) 为准，不读 record_count")
    void realCountUsesLiveCount() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(jdbcTemplate.queryForObject(
            contains("COUNT(*)"), eq(Long.class)))
            .thenReturn(31L);

        // 🔴 record_count 实测长期为 0 而真实有 31 行，绝不能拿它当判据
        assertEquals(31L, queryService.countRealRows("fd_1", 1));
    }

    @Test
    @DisplayName("F7.5: 物理表不存在时返回 0 而不是抛异常")
    void realCountHandlesMissingTable() {
        when(tableManager.getTableName("fd_99", 1)).thenReturn(null);
        assertEquals(0L, queryService.countRealRows("fd_99", 1));
    }

    @Test
    @DisplayName("F7.5: refreshRecordCount 把实时值回写到 record_count")
    void refreshCountWritesBack() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(jdbcTemplate.queryForObject(
            contains("COUNT(*)"), eq(Long.class))).thenReturn(31L);
        when(jdbcTemplate.update(
            contains("UPDATE fe_frm_physical_table"),
            eq(31L), eq("fe_frm_fd_1_v1"))).thenReturn(1);

        Map<String, Object> r = queryService.refreshRecordCount("fd_1", 1);

        assertEquals(true, r.get("success"));
        assertEquals(31L, r.get("recordCount"));
        verify(jdbcTemplate).update(
            contains("UPDATE fe_frm_physical_table"),
            eq(31L), eq("fe_frm_fd_1_v1"));
    }

    @Test
    @DisplayName("F7.5: 表不存在时返回失败信息而非抛异常")
    void refreshCountHandlesMissingTable() {
        when(tableManager.getTableName("fd_99", 1)).thenReturn(null);
        Map<String, Object> r = queryService.refreshRecordCount("fd_99", 1);
        assertEquals(false, r.get("success"));
        assertNotNull(r.get("message"));
    }
}
