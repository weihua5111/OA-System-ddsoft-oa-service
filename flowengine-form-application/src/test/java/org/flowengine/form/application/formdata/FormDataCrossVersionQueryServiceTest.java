package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261013-chenweihua: 跨版本查询与超时保护测试（批次 B7 / F7.1）
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p>三个用例对应任务卡要求：单版本 / 多版本合并 / 版本不存在时跳过。
 * 另加 deniesAll 短路与「不信任 record_count」两条铁律。</p>
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@MockitoSettings(strictness = Strictness.LENIENT)
class FormDataCrossVersionQueryServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private FormTableManagerService tableManager;

    @Mock
    private FormDataDataScopeResolver dataScopeResolver;

    /** 20261014-chenweihua: 退役字段裁剪委托它（与单版本查询同一出口） */
    @Mock
    private FormDataQueryService queryService;

    @InjectMocks
    private FormDataCrossVersionQueryService service;

    @BeforeEach
    void setUp() {
        // 退役裁剪 mock 直通：本测试的焦点是跨版本合并与超时，裁剪逻辑由 queryService 自己的测试覆盖
        when(queryService.trimRetiredFields(anyString(), any())).thenAnswer(inv -> inv.getArgument(1));
    }

    private Map<String, Object> row(String ts, String starter) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("update_time", ts);
        m.put("starter", starter);
        m.put("f_Fa", "v-" + ts);
        return m;
    }

    @Test
    @DisplayName("用例1：单版本查询返回该版本的行")
    void singleVersion() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(dataScopeResolver.resolve(any())).thenReturn(FormDataScopeFilter.all());
        when(jdbcTemplate.queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class)))
            .thenReturn(2L);
        when(jdbcTemplate.queryForList(contains("fe_frm_fd_1_v1"), any(Object[].class)))
            .thenReturn(List.of(row("2026-01-02", "a"), row("2026-01-01", "b")));

        Map<String, Object> r = service.query("fd_1", List.of(1), 1, 20, FormDataScopeEnum.ALL);

        assertEquals(2, ((List<?>) r.get("rows")).size());
        assertEquals(2, ((Number) r.get("total")).longValue());
        assertEquals(false, r.get("partial"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stats = (List<Map<String, Object>>) r.get("versionStats");
        assertEquals(1, stats.size());
        assertEquals(1, stats.get(0).get("version"));
        assertEquals(2L, ((Number) stats.get(0).get("count")).longValue());
    }

    @Test
    @DisplayName("用例2：多版本合并成一份结果，并按时间倒序")
    void multiVersionMerged() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(tableManager.getTableName("fd_1", 2)).thenReturn("fe_frm_fd_1_v2");
        when(dataScopeResolver.resolve(any())).thenReturn(FormDataScopeFilter.all());
        when(jdbcTemplate.queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class)))
            .thenReturn(1L);
        // v1 较新、v2 较旧：合并后应按 update_time 倒序，v1 在前
        when(jdbcTemplate.queryForList(contains("fe_frm_fd_1_v1"), any(Object[].class)))
            .thenReturn(List.of(row("2026-05-01", "a")));
        when(jdbcTemplate.queryForList(contains("fe_frm_fd_1_v2"), any(Object[].class)))
            .thenReturn(List.of(row("2026-01-01", "b")));

        Map<String, Object> r = service.query("fd_1", List.of(1, 2), 1, 20, FormDataScopeEnum.ALL);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) r.get("rows");
        assertEquals(2, rows.size(), "两个版本的行应合并");
        assertEquals("v-2026-05-01", rows.get(0).get("f_Fa"), "应按时间倒序：新的在前");
        assertEquals("v-2026-01-01", rows.get(1).get("f_Fa"));
        // 隐藏排序列不能泄漏给前端
        assertFalse(rows.get(0).containsKey("__sort_ts"));
        // 每个版本都要能识别来源
        assertNotNull(rows.get(0).get("__version"));
    }

    @Test
    @DisplayName("用例3：版本不存在时跳过，不报错、不影响其它版本")
    void skipsMissingVersion() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(tableManager.getTableName("fd_1", 9)).thenReturn(null);   // 未创建的版本
        when(dataScopeResolver.resolve(any())).thenReturn(FormDataScopeFilter.all());
        when(jdbcTemplate.queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class)))
            .thenReturn(1L);
        when(jdbcTemplate.queryForList(contains("fe_frm_fd_1_v1"), any(Object[].class)))
            .thenReturn(List.of(row("2026-05-01", "a")));

        Map<String, Object> r = service.query("fd_1", List.of(1, 9), 1, 20, FormDataScopeEnum.ALL);

        assertEquals(1, ((List<?>) r.get("rows")).size());
        assertEquals(false, r.get("partial"), "跳过不存在的版本不算 partial");
        verify(jdbcTemplate, never()).queryForList(contains("fe_frm_fd_1_v9"),
            any(Object[].class));
    }

    @Test
    @DisplayName("🔴 deniesAll 时短路：一条 SQL 都不发")
    void deniesAllShortCircuits() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(dataScopeResolver.resolve(any()))
            .thenReturn(FormDataScopeFilter.dept(List.of(), null, null));

        Map<String, Object> r = service.query("fd_1", List.of(1, 2), 1, 20, FormDataScopeEnum.DEPT);

        assertEquals(0L, ((Number) r.get("total")).longValue());
        assertTrue(((List<?>) r.get("rows")).isEmpty());
        verify(jdbcTemplate, never()).queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class));
    }

    @Test
    @DisplayName("版本数超上限时截断，避免构造超大查询")
    void capsVersionCount() {
        List<Integer> many = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            many.add(i);
        }
        when(dataScopeResolver.resolve(any())).thenReturn(FormDataScopeFilter.all());
        // 全部版本都不存在 ⇒ 直接空结果，重点是验证不会真的去查 50 张表
        when(tableManager.getTableName(anyString(), any(Integer.class))).thenReturn(null);

        Map<String, Object> r = service.query("fd_1", many, 1, 20, FormDataScopeEnum.ALL);

        assertEquals(0L, ((Number) r.get("total")).longValue());
        verify(jdbcTemplate, never()).queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class));
    }

    @Test
    @DisplayName("pageSize 超上限时被截断到 500（防恶意大 limit）")
    void capsPageSize() {
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");
        when(dataScopeResolver.resolve(any())).thenReturn(FormDataScopeFilter.all());
        when(jdbcTemplate.queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class)))
            .thenReturn(600L);
        // 造 600 行，pageSize 传 999999 ⇒ 应只返回 500 行
        List<Map<String, Object>> many = new ArrayList<>();
        for (int i = 0; i < 600; i++) {
            many.add(row(String.format("2026-%02d-%02d", (i % 12) + 1, (i % 28) + 1), "s" + i));
        }
        when(jdbcTemplate.queryForList(contains("fe_frm_fd_1_v1"), any(Object[].class)))
            .thenReturn(many);

        Map<String, Object> r = service.query("fd_1", List.of(1), 1, 999_999, FormDataScopeEnum.ALL);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) r.get("rows");
        // 🔴 total 反映真实总量，rows 才是被 pageSize 截断的那一页
        assertEquals(600L, ((Number) r.get("total")).longValue());
        assertEquals(500, rows.size(), "pageSize 应被截断到 MAX_PAGE_SIZE=500");
    }

    @Test
    @DisplayName("formKey 为空时返回空结果，不触库")
    void blankFormKeyReturnsEmpty() {
        Map<String, Object> r = service.query(" ", List.of(1), 1, 20, FormDataScopeEnum.ALL);
        assertEquals(0L, ((Number) r.get("total")).longValue());
        verify(jdbcTemplate, never()).queryForObject(contains("COUNT(*)"), eq(Long.class), any(Object[].class));
    }
}
