package org.flowengine.form.application.formdata;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 20261129 P0-4 回归测试：动态表所有 JdbcTemplate 直连路径必须带租户谓词。
 *
 * <p>fe_frm_* 数据表豁免 MyBatis-Plus 租户拦截器，若仓储层再漏一次，
 * 就会出现跨租户读取/删除。这里捕获真实下发的 SQL，防止以后改回去。
 */
@Tag("dev")
@Tag("local")
class FormDataRepositoryTenantTest {

    /** 捕获 SQL 的假 JdbcTemplate：避免 Mockito 对 varargs 的匹配歧义。 */
    static class CapturingJdbcTemplate extends JdbcTemplate {
        String lastSql;

        @Override
        @SuppressWarnings("unchecked")
        public List<Map<String, Object>> queryForList(String sql, Object... args) {
            lastSql = sql;
            return Collections.emptyList();
        }

        @Override
        public int update(String sql, Object... args) {
            lastSql = sql;
            return 1;
        }
    }

    @Test
    void findByBizKey_should_include_tenant_predicate() {
        CapturingJdbcTemplate jdbc = new CapturingJdbcTemplate();
        FormTableManagerService tableManager = mock(FormTableManagerService.class);
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");

        new FormDataRepository(jdbc, tableManager, new ObjectMapper())
                .findByBizKey("fd_1", 1, "biz-1");

        assertTrue(jdbc.lastSql.contains("tenant_id = ?"),
                "findByBizKey 必须带租户谓词，实际 SQL: " + jdbc.lastSql);
    }

    @Test
    void softDelete_should_include_tenant_predicate() {
        CapturingJdbcTemplate jdbc = new CapturingJdbcTemplate();
        FormTableManagerService tableManager = mock(FormTableManagerService.class);
        when(tableManager.getTableName("fd_1", 1)).thenReturn("fe_frm_fd_1_v1");

        new FormDataRepository(jdbc, tableManager, new ObjectMapper())
                .softDelete("fd_1", 1, "inst-1");

        assertTrue(jdbc.lastSql.contains("tenant_id = ?"),
                "softDelete 必须带租户谓词，实际 SQL: " + jdbc.lastSql);
    }
}
