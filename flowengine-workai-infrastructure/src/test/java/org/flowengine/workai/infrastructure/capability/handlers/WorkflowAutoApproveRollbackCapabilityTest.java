package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * W3 rollback 处理器单测：记录缺失/状态非法/超窗 BLOCKED 零写入；
 * 合法记录只登记 ROLLED_BACK_RECORDED（不伪造撤销），并给 fallbackRoute。
 */
@Tag("dev")
@Tag("local")
class WorkflowAutoApproveRollbackCapabilityTest {

    private NamedParameterJdbcTemplate jdbc;
    private WorkflowAutoApproveRollbackCapability handler;
    private final List<Map<String, Object>> recordRows = new ArrayList<>();

    private static CapabilityContext ctx() {
        return new CapabilityContext("000000", 7L, null, false, "test", null, null, null);
    }

    @BeforeEach
    void setUp() {
        jdbc = mock(NamedParameterJdbcTemplate.class);
        handler = new WorkflowAutoApproveRollbackCapability(jdbc);
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class))).thenAnswer(inv -> {
            String sql = inv.getArgument(0);
            if (sql.contains("FROM fe_wf_auto_approve_record")) {
                return new ArrayList<>(recordRows);
            }
            // 策略表无记录 → 默认 24h
            return List.of();
        });
        when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(1);
    }

    @Test
    void missingRecordBlocked() {
        Map<String, Object> out = handler.execute(ctx(),
                Map.of("recordId", "NOPE", "reason", "测试回滚"));

        assertEquals("BLOCKED", out.get("status"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("", out.get("taskId"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("RECORD_NOT_FOUND"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void nonApprovedStatusBlocked() {
        recordRows.add(recordRow("R1", WorkflowAutoApproveCapability.STATUS_ROLLED_BACK, LocalDateTime.now()));
        Map<String, Object> out = handler.execute(ctx(),
                Map.of("recordId", "R1", "reason", "重复回滚"));

        assertEquals("BLOCKED", out.get("status"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("RECORD_STATUS_INVALID"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void alreadyRecordedStatusBlockedIdempotently() {
        // T-07：新字面量 ROLLED_BACK_RECORDED 重复回滚同样拦截，且不允许再次 UPDATE
        recordRows.add(recordRow("R1B",
                WorkflowAutoApproveCapability.STATUS_ROLLED_BACK_RECORDED, LocalDateTime.now()));
        Map<String, Object> out = handler.execute(ctx(),
                Map.of("recordId", "R1B", "reason", "再次回滚"));

        assertEquals("BLOCKED", out.get("status"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("RECORD_STATUS_INVALID"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void expiredWindowBlocked() {
        recordRows.add(recordRow("R2", WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED,
                LocalDateTime.now().minusHours(25)));
        Map<String, Object> out = handler.execute(ctx(),
                Map.of("recordId", "R2", "reason", "超窗回滚"));

        assertEquals("BLOCKED", out.get("status"));
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) out.get("blockReasons");
        assertTrue(reasons.contains("ROLLBACK_WINDOW_EXPIRED"));
        verify(jdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void validRecordMarkedRecordedWithoutFakeRevocation() {
        recordRows.add(recordRow("R3", WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED, LocalDateTime.now()));
        Map<String, Object> out = handler.execute(ctx(),
                Map.of("recordId", "R3", "reason", "误批，需人工复核"));

        assertEquals(Boolean.FALSE, out.get("rolledBack"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertEquals("ROLLED_BACK_RECORDED", out.get("status"));
        assertEquals("R3", out.get("recordId"));
        assertEquals("T1", out.get("taskId"));
        assertEquals("/workflow/workflow/task", out.get("fallbackRoute"));
        assertTrue(String.valueOf(out.get("notice")).contains("人工复核"));
        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(jdbc).update(anyString(), params.capture());
        // T-07：DB 写入状态与 API 输出统一为 ROLLED_BACK_RECORDED（不再写旧 ROLLED_BACK）
        assertEquals("ROLLED_BACK_RECORDED", params.getValue().getValue("rolledBackStatus"));
    }

    private static Map<String, Object> recordRow(String recordId, String status, LocalDateTime created) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("record_id", recordId);
        row.put("tenant_id", 0L);
        row.put("task_id", "T1");
        row.put("instance_id", "I1");
        row.put("form_key", "leave");
        row.put("status", status);
        row.put("decision", status);
        row.put("policy_version", "smart-route-v1");
        row.put("reason", "原始直通原因");
        row.put("create_time", Timestamp.valueOf(created));
        row.put("update_time", Timestamp.valueOf(created));
        return row;
    }
}
