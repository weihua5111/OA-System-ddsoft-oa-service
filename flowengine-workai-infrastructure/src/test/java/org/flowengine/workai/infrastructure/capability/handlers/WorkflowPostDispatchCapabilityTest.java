package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code workflow.post.dispatch} 能力处理器输出结构测试（契约 §2.7）：
 * dispatched/skipped/items/dataReady/notice?/sourceRefs 字段齐全，空数据给非空 notice。
 */
@Tag("local")
@Tag("dev")
class WorkflowPostDispatchCapabilityTest {

    private FakeJdbc jdbc;
    private WorkflowPostDispatchCapability capability;
    private CapabilityContext ctx;

    @BeforeEach
    void setUp() {
        jdbc = new FakeJdbc();
        capability = new WorkflowPostDispatchCapability(new WorkflowPostApprovalService(jdbc));
        ctx = new CapabilityContext("000000", 1001L, null, false, "unit-test", null, null, null);
    }

    @Test
    void metadataMatchesContract() {
        assertEquals("workflow.post.dispatch", capability.code());
        assertEquals("WRITE", capability.sideEffect());
        assertEquals("流程", capability.category());
        assertTrue(capability.parametersSchema().contains("instanceId"));
        assertTrue(capability.parametersSchema().contains("taskId"));
        assertTrue(capability.parametersSchema().contains("limit"));
        assertTrue(capability.parametersSchema().contains("\"maximum\":50"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeReturnsFullContractOutput() {
        jdbc.instances.add(instanceRow());
        Map<String, Object> out = capability.execute(ctx, Map.of("limit", 20));

        // §2.7 全部字段
        for (String key : List.of("dispatched", "skipped", "items", "dataReady", "sourceRefs")) {
            assertTrue(out.containsKey(key), "缺少输出字段: " + key);
        }
        assertEquals(3, out.get("dispatched"));
        assertEquals(0, out.get("skipped"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));

        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(3, items.size());
        for (Map<String, Object> item : items) {
            for (String key : List.of("instanceId", "actionType", "status", "idempotencyKey", "detail")) {
                assertTrue(item.containsKey(key), "item 缺少字段: " + key);
            }
        }
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
        assertEquals("/workflow/workflow/mine", refs.get(0).get("route"));
        assertNotNull(refs.get(0).get("id"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeEmptyScanReturnsDataReadyFalseAndNotice() {
        Map<String, Object> out = capability.execute(ctx, Map.of());

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNotNull(out.get("notice"));
        assertFalse(String.valueOf(out.get("notice")).isBlank());
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty(), "sourceRefs 至少 1 条");
        assertEquals("/workflow/workflow/mine", refs.get(0).get("route"));
    }

    @Test
    void invalidLimitIsClampedInsteadOfThrowing() {
        jdbc.instances.add(instanceRow());
        Map<String, Object> out = capability.execute(ctx, Map.of("limit", 9999));
        assertEquals(3, out.get("dispatched"));
    }

    @Test
    void blankOrNonNumericTenantFailsClosedWithoutAnySql() {
        // 缺失/空白租户：requireTenant 直接拒绝；非数字租户：禁止 tenantIdNumeric 兜底 -1 继续查询/写账
        List<CapabilityContext> badContexts = List.of(
                new CapabilityContext(null, 1001L, null, false, "unit-test", null, null, null),
                new CapabilityContext("   ", 1001L, null, false, "unit-test", null, null, null),
                new CapabilityContext("TENANT-X", 1001L, null, false, "unit-test", null, null, null));

        for (CapabilityContext bad : badContexts) {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> capability.execute(bad, Map.of()),
                    "租户上下文非法时必须抛 IllegalArgumentException: " + bad.tenantId());
            assertTrue(ex.getMessage().contains("租户"), ex.getMessage());
        }

        // fail-closed：任何 SQL（查询/写入）都不得执行，杜绝 tenant_id=-1 脏行
        assertEquals(0, jdbc.queryCount, "租户校验失败前不得查询数据库");
        assertEquals(0, jdbc.updateCount, "租户校验失败前不得写入 fe_wf_post_action");
    }

    private static Map<String, Object> instanceRow() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", "INST-CAP-1");
        row.put("definition_key", "purchase_apply");
        row.put("business_key", "BIZ-1");
        row.put("name", "采购合同申请");
        row.put("description", null);
        row.put("status", "COMPLETED");
        row.put("start_user_id", "1001");
        row.put("variables", "{\"amount\":1000}");
        row.put("cancel_reason", null);
        row.put("start_time", Timestamp.valueOf("2026-12-29 09:00:00"));
        row.put("end_time", Timestamp.valueOf("2026-12-29 10:00:00"));
        return row;
    }

    static final class FakeJdbc extends NamedParameterJdbcTemplate {
        final List<Map<String, Object>> instances = new java.util.ArrayList<>();
        int insertRows = 1;
        int queryCount;
        int updateCount;

        FakeJdbc() {
            super(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p"));
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
            queryCount++;
            if (sql.contains("FROM fe_wf_process_instance")) {
                return instances;
            }
            if (sql.contains("FROM fe_wf_task")) {
                return List.of();
            }
            return List.of();
        }

        @Override
        public int update(String sql, SqlParameterSource paramSource) {
            updateCount++;
            if (sql.contains("INSERT INTO fe_wf_post_action")) {
                return insertRows;
            }
            throw new AssertionError("unexpected update: " + sql);
        }
    }
}
