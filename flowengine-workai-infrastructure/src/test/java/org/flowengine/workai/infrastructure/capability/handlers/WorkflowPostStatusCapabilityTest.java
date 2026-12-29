package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Timestamp;
import java.util.ArrayList;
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
 * {@code workflow.post.status} 能力处理器输出结构测试（契约 §2.8）：
 * count/items/dataReady/notice?/sourceRefs；无记录 dataReady=false + 非空 notice。
 */
@Tag("local")
@Tag("dev")
class WorkflowPostStatusCapabilityTest {

    private FakeJdbc jdbc;
    private WorkflowPostStatusCapability capability;
    private CapabilityContext ctx;

    @BeforeEach
    void setUp() {
        jdbc = new FakeJdbc();
        capability = new WorkflowPostStatusCapability(new WorkflowPostApprovalService(jdbc));
        ctx = new CapabilityContext("000000", 1001L, null, false, "unit-test", null, null, null);
    }

    @Test
    void metadataMatchesContract() {
        assertEquals("workflow.post.status", capability.code());
        assertEquals("READ", capability.sideEffect());
        assertTrue(capability.parametersSchema().contains("instanceId"));
        assertTrue(capability.parametersSchema().contains("limit"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeReturnsContractItems() {
        jdbc.actionRows.add(actionRow());

        Map<String, Object> out = capability.execute(ctx, Map.of("instanceId", "INST-1", "limit", 10));

        for (String key : List.of("count", "items", "dataReady", "sourceRefs")) {
            assertTrue(out.containsKey(key), "缺少输出字段: " + key);
        }
        assertEquals(1, out.get("count"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, items.size());
        Map<String, Object> item = items.get(0);
        for (String key : List.of("instanceId", "actionType", "status", "retries",
                "detail", "idempotencyKey", "updatedAt")) {
            assertTrue(item.containsKey(key), "item 缺少字段: " + key);
        }
        assertEquals("INST-1", item.get("instanceId"));
        assertEquals("LEDGER_ENTRY", item.get("actionType"));
        assertEquals(2, item.get("retries"));
        assertNotNull(item.get("updatedAt"));
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
        assertEquals("/workflow/workflow/mine", refs.get(0).get("route"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeWithoutRecordsReturnsDataReadyFalseAndNotice() {
        Map<String, Object> out = capability.execute(ctx, Map.of());

        assertEquals(0, out.get("count"));
        assertEquals(List.of(), out.get("items"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNotNull(out.get("notice"));
        assertFalse(String.valueOf(out.get("notice")).isBlank());
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
    }

    @Test
    void blankOrNonNumericTenantFailsClosedWithoutAnySql() {
        // 缺失/空白租户：requireTenant 直接拒绝；非数字租户：禁止 tenantIdNumeric 兜底 -1 查询台账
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

        // fail-closed：只读能力也不得在租户校验失败后访问数据库，更不允许任何写入
        assertEquals(0, jdbc.queryCount, "租户校验失败前不得查询数据库");
        assertEquals(0, jdbc.updateCount, "租户校验失败前不得执行任何 UPDATE/INSERT");
    }

    private static Map<String, Object> actionRow() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", "INST-1");
        row.put("action_type", "LEDGER_ENTRY");
        row.put("status", "FAILED");
        row.put("retries", 2);
        row.put("detail", "执行失败后重试");
        row.put("idempotency_key", "post:INST-1:LEDGER_ENTRY:COMPLETED");
        row.put("update_time", Timestamp.valueOf("2026-12-29 10:05:00"));
        return row;
    }

    static final class FakeJdbc extends NamedParameterJdbcTemplate {
        final List<Map<String, Object>> actionRows = new ArrayList<>();
        int queryCount;
        int updateCount;

        FakeJdbc() {
            super(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p"));
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
            queryCount++;
            if (sql.contains("FROM fe_wf_post_action")) {
                return actionRows;
            }
            return List.of();
        }

        @Override
        public int update(String sql, SqlParameterSource paramSource) {
            updateCount++;
            throw new AssertionError("workflow.post.status 为只读能力，不允许写库: " + sql);
        }
    }
}
