package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

/**
 * T-03 / 审计 S-04：{@link WorkflowPostApprovalService} 的 FAILED 账本必须在 REQUIRES_NEW
 * 独立事务中写入（外层 ActionGatewayActionService 类级事务在 DONE INSERT 失败后 PG 已 aborted），
 * 且 FAILED 也失败时不得掩盖原始异常。
 *
 * <p>手写 {@link PlatformTransactionManager} 捕获传播行为，不依赖 Spring 容器/真实 PG。
 */
@Tag("local")
@Tag("dev")
class WorkflowPostApprovalFailLedgerTest {

    private FailJdbc jdbc;
    private WorkflowPostApprovalService service;
    private CapturingTxManager txManager;

    @BeforeEach
    void setUp() {
        jdbc = new FailJdbc();
        service = new WorkflowPostApprovalService(jdbc);
        txManager = new CapturingTxManager();
        service.configureTransactionManager(txManager);
    }

    @Test
    void failedLedgerWrittenInRequiresNewTransactionAndReturnsFailedItem() {
        jdbc.instances.add(instanceMap("INST-F1"));
        jdbc.failDoneOnce = true;

        Map<String, Object> out = service.dispatch(0L, null, null, 20);

        // DONE 首次写入失败后，FAILED 账本在独立事务中成功落账，dispatch 不抛异常
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, items.size());
        assertEquals("FAILED", items.get(0).get("status"));
        assertTrue(String.valueOf(items.get(0).get("detail")).contains("执行失败"));

        // 关键断言：FAILED 写入使用 REQUIRES_NEW 传播级别
        assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW, txManager.lastDefinition.getPropagationBehavior(),
                "FAILED 账本必须在 REQUIRES_NEW 独立事务中写入");
        assertEquals(1, txManager.getTransactionCalls);
        // 两次 INSERT（DONE 失败 + FAILED 成功）都只写 fe_wf_post_action
        assertEquals(2, jdbc.updateCalls);
    }

    @Test
    void doubleFailureThrowsOriginalExceptionWithSuppressedSecond() {
        jdbc.instances.add(instanceMap("INST-F2"));
        jdbc.failAllInserts = true;

        DataAccessException thrown = assertThrows(DataAccessException.class,
                () -> service.dispatch(0L, null, null, 20));

        // 必须抛出首次 DONE 异常，而不是第二次 FAILED 异常（不掩盖根因）
        DataAccessException original = jdbc.firstFailure;
        assertSame(original, thrown);
        assertEquals(1, thrown.getSuppressed().length, "第二次 FAILED 异常应作为 suppressed 附加");
        assertTrue(thrown.getSuppressed()[0] instanceof DataAccessException);
        assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW, txManager.lastDefinition.getPropagationBehavior());
    }

    // ------------------------------------------------------------------
    // 夹具
    // ------------------------------------------------------------------

    private static Map<String, Object> instanceMap(String id) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", id);
        row.put("definition_key", "leave");
        row.put("business_key", "BIZ-1");
        row.put("name", "年假登记");
        row.put("description", "desc");
        row.put("status", "COMPLETED");
        row.put("start_user_id", "101");
        row.put("variables", "{}");
        row.put("cancel_reason", null);
        row.put("start_time", java.sql.Timestamp.valueOf("2026-12-29 09:00:00"));
        row.put("end_time", java.sql.Timestamp.valueOf("2026-12-29 10:00:00"));
        return row;
    }

    /** 按 status 参数决定 INSERT 成败；查询走 canonical 回退返回构造实例。 */
    static final class FailJdbc extends NamedParameterJdbcTemplate {
        final List<Map<String, Object>> instances = new ArrayList<>();
        int updateCalls;
        boolean failDoneOnce;
        boolean failAllInserts;
        DataAccessException firstFailure;

        FailJdbc() {
            super(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p"));
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
            if (sql.contains("FROM fe_wf_process_instance")) {
                return instances;
            }
            if (sql.contains("FROM fe_wf_task")) {
                return List.of();
            }
            if (sql.contains("idempotency_key = :idempotencyKey")) {
                return List.of();
            }
            if (sql.contains("FROM fe_wf_post_action")) {
                return List.of();
            }
            return List.of();
        }

        @Override
        public int update(String sql, SqlParameterSource paramSource) {
            updateCalls++;
            String status = paramSource instanceof MapSqlParameterSource ms
                    ? String.valueOf(ms.getValue("status")) : "DONE";
            if ("DONE".equals(status) && (failDoneOnce || failAllInserts)) {
                DataAccessException e = new DataIntegrityViolationException("simulated PG aborted tx on DONE");
                if (firstFailure == null) {
                    firstFailure = e;
                }
                throw e;
            }
            if ("FAILED".equals(status) && failAllInserts) {
                throw new DataIntegrityViolationException("simulated FAILED ledger insert failure");
            }
            if (sql.contains("INSERT INTO fe_wf_post_action")) {
                return 1;
            }
            throw new AssertionError("不允许写 fe_wf_post_action 以外的表: " + sql);
        }
    }

    /** 记录传播行为的最小事务管理器，不真正管理连接。 */
    static final class CapturingTxManager implements PlatformTransactionManager {
        TransactionDefinition lastDefinition;
        int getTransactionCalls;

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            getTransactionCalls++;
            this.lastDefinition = definition;
            return new org.springframework.transaction.support.SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            // no-op
        }

        @Override
        public void rollback(TransactionStatus status) {
            // no-op
        }
    }
}
