package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPostApprovalService.Category;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPostApprovalService.InstanceRow;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPostApprovalService.PostActionDraft;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowPostApprovalService.TaskRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * W4 审批后执行消费者核心规则与幂等落账测试。
 *
 * <p>本模块测试 classpath 无 Mockito（见 AiKernelCapabilitiesTest 说明），
 * 故规则派生走纯函数断言，落账计数用手写 {@link NamedParameterJdbcTemplate} 子类 Fake。
 * 不连接真实数据库。
 */
@Tag("local")
@Tag("dev")
class WorkflowPostApprovalServiceTest {

    private FakeJdbc jdbc;
    private WorkflowPostApprovalService service;

    @BeforeEach
    void setUp() {
        jdbc = new FakeJdbc();
        service = new WorkflowPostApprovalService(jdbc);
    }

    // ======================================================================
    // 状态归一化（依据：DDL 注释 + WorkflowStatusEnum + ProcessInstanceStatusEnum）
    // ======================================================================

    @Test
    void classifyStatusMapsVerifiedRealValues() {
        assertEquals(Category.PASSED, WorkflowPostApprovalService.classifyStatus("COMPLETED"));
        assertEquals(Category.PASSED, WorkflowPostApprovalService.classifyStatus("3"));
        assertEquals(Category.PASSED, WorkflowPostApprovalService.classifyStatus("completed"));

        assertEquals(Category.REJECTED, WorkflowPostApprovalService.classifyStatus("REJECTED"));
        assertEquals(Category.REJECTED, WorkflowPostApprovalService.classifyStatus("RETURNED"));
        assertEquals(Category.REJECTED, WorkflowPostApprovalService.classifyStatus("5"));

        assertEquals(Category.ABORTED, WorkflowPostApprovalService.classifyStatus("TERMINATED"));
        assertEquals(Category.ABORTED, WorkflowPostApprovalService.classifyStatus("CANCELLED"));
        assertEquals(Category.ABORTED, WorkflowPostApprovalService.classifyStatus("9"));
        assertEquals(Category.ABORTED, WorkflowPostApprovalService.classifyStatus("4"));

        // 运行中/挂起/孤儿标记不消费
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("RUNNING"));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("SUSPENDED"));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("1"));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("2"));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("99"));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus(null));
        assertEquals(Category.UNKNOWN, WorkflowPostApprovalService.classifyStatus("  "));
    }

    // ======================================================================
    // 规则派生：通过
    // ======================================================================

    @Test
    void passedInstanceWithAmountAndContractKeywordDerivesThreeActions() {
        InstanceRow inst = instance("INST-1", "purchase_apply", "采购合同申请", "COMPLETED",
                "101", "{\"amount\":80000}", null);

        List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(inst, List.of());

        assertEquals(3, drafts.size());
        assertEquals(List.of("LEDGER_ENTRY", "CONTRACT_DRAFT", "NOTIFICATION"),
                drafts.stream().map(PostActionDraft::actionType).toList());

        PostActionDraft ledger = drafts.get(0);
        assertTrue(ledger.detail().contains("80000"));
        assertTrue(ledger.detail().contains("仅登记"));
        assertTrue(ledger.detail().contains("fe_wf_post_action"));

        PostActionDraft contract = drafts.get(1);
        assertTrue(contract.detail().contains("草稿"));
        assertTrue(contract.detail().contains("尚未签署"));
        assertFalse(contract.detail().contains("已签署"), "不得声称合同已签署");
        assertFalse(contract.detail().contains("已外发"), "不得声称合同已外发");
        assertTrue(contract.detail().contains("采购"));

        PostActionDraft notify = drafts.get(2);
        assertTrue(notify.detail().contains("待投递"));
        assertTrue(notify.detail().contains("站内通知记录"));
        assertTrue(notify.detail().contains("未对接外部通道"));
        assertFalse(notify.detail().contains("已送达"), "不得声称通知已送达");
        assertTrue(notify.detail().contains("INST-1"));
    }

    @Test
    void passedInstanceWithoutContractKeywordOnlyNotifies() {
        // 契约口径：仅 采购/合同/协议（及 purchase/contract/agreement 等对应英文词）派生 CONTRACT_DRAFT。
        // “年假申请单”虽含“申请”，但“申请”已从关键词移除，不得再派生合同草稿。
        InstanceRow leaveApply = instance("INST-2", "annual_leave", "年假申请单", "COMPLETED",
                "102", "{}", null);
        List<PostActionDraft> leaveDrafts = WorkflowPostApprovalService.derive(leaveApply, List.of());
        assertEquals(1, leaveDrafts.size());
        assertEquals("NOTIFICATION", leaveDrafts.get(0).actionType());
        assertFalse(leaveDrafts.stream().anyMatch(d -> "CONTRACT_DRAFT".equals(d.actionType())),
                "不含契约关键词的“年假申请单”不得派生 CONTRACT_DRAFT");

        // 普通登记标题同样仅通知
        InstanceRow plain = instance("INST-2B", "annual_leave", "年假登记", "COMPLETED",
                "102", "{}", null);
        List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(plain, List.of());
        assertEquals(1, drafts.size());
        assertEquals("NOTIFICATION", drafts.get(0).actionType());
    }

    @Test
    void passedInstanceWithGenericApplyEnglishKeyDoesNotDeriveContract() {
        // 英文 apply/application 同样移除：leave_apply / expense_apply 等泛化申请定义键不得命中合同草稿
        InstanceRow leave = instance("INST-2C", "leave_apply", "请假申请", "COMPLETED",
                "102", "{}", null);
        List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(leave, List.of());
        assertEquals(1, drafts.size());
        assertEquals("NOTIFICATION", drafts.get(0).actionType());
    }

    @Test
    void passedNumericStatusThreeAlsoDerivesActions() {
        InstanceRow inst = instance("INST-3", "leave", "请假登记", "3", "103", "{}", null);
        List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(inst, List.of());
        assertEquals(1, drafts.size());
        assertEquals("NOTIFICATION", drafts.get(0).actionType());
        assertEquals("3", drafts.get(0).statusToken());
    }

    // ======================================================================
    // 规则派生：驳回 / 中止
    // ======================================================================

    @Test
    void rejectedInstanceDerivesReturnNoteWithTaskRemark() {
        InstanceRow inst = instance("INST-4", "purchase", "采购申请", "REJECTED",
                "104", "{}", null);
        TaskRow rejectedTask = new TaskRow("TASK-9", "INST-4", null, 3, "材料不全，请补充报价单", null);

        List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(inst, List.of(rejectedTask));

        assertEquals(1, drafts.size());
        PostActionDraft note = drafts.get(0);
        assertEquals("RETURN_NOTE", note.actionType());
        assertEquals("TASK-9", note.taskId());
        assertTrue(note.detail().contains("材料不全，请补充报价单"));
        assertTrue(note.detail().contains("驳回"));
        assertTrue(note.detail().contains("INST-4"));
    }

    @Test
    void abortedInstancesDeriveReturnNoteWithCancelReason() {
        for (String status : List.of("TERMINATED", "CANCELLED", "9", "4")) {
            InstanceRow inst = instance("INST-5-" + status, "purchase", "采购申请", status,
                    "105", "{}", "管理员中止：预算调整");
            List<PostActionDraft> drafts = WorkflowPostApprovalService.derive(inst, List.of());
            assertEquals(1, drafts.size(), status);
            assertEquals("RETURN_NOTE", drafts.get(0).actionType(), status);
            assertTrue(drafts.get(0).detail().contains("中止") || drafts.get(0).detail().contains("取消"),
                    status);
            assertTrue(drafts.get(0).detail().contains("预算调整"), status);
        }
    }

    @Test
    void runningAndSuspendedDeriveNothing() {
        for (String status : List.of("RUNNING", "SUSPENDED", "1", "2", "99")) {
            InstanceRow inst = instance("INST-R-" + status, "leave", "请假", status,
                    "106", "{}", null);
            assertTrue(WorkflowPostApprovalService.derive(inst, List.of()).isEmpty(), status);
        }
    }

    // ======================================================================
    // 金额抽取
    // ======================================================================

    @Test
    void extractAmountFromVariablesAndText() {
        assertEquals(new BigDecimal("80000"),
                WorkflowPostApprovalService.extractAmount("{\"amount\":80000}").amount());
        assertEquals(new BigDecimal("1200.50"),
                WorkflowPostApprovalService.extractAmount("{\"totalAmount\":\"1,200.50\"}").amount());
        assertEquals(new BigDecimal("50000"),
                WorkflowPostApprovalService.extractAmount(null, "预算 5万元").amount());
        assertEquals(new BigDecimal("1200.00"),
                WorkflowPostApprovalService.extractAmount("{}", "合同金额 ¥1,200.00").amount());
        assertNull(WorkflowPostApprovalService.extractAmount("{}", "无金额文本"));
        assertNull(WorkflowPostApprovalService.extractAmount(null));
    }

    // ======================================================================
    // 幂等键
    // ======================================================================

    @Test
    void idempotencyKeyIsStableBoundedAndDistinct() {
        String k1 = WorkflowPostApprovalService.idempotencyKey("INST-1", "NOTIFICATION", "COMPLETED");
        String k2 = WorkflowPostApprovalService.idempotencyKey("INST-1", "NOTIFICATION", "COMPLETED");
        assertEquals("post:INST-1:NOTIFICATION:COMPLETED", k1);
        assertEquals(k1, k2);
        assertTrue(k1.length() <= 160);

        String ledger = WorkflowPostApprovalService.idempotencyKey("INST-1", "LEDGER_ENTRY", "COMPLETED");
        assertFalse(k1.equals(ledger));

        String longId = "I".repeat(200);
        String longKey = WorkflowPostApprovalService.idempotencyKey(longId, "LEDGER_ENTRY", "COMPLETED");
        assertTrue(longKey.length() <= 160, "超长 instanceId 必须收敛到 160 以内");
        assertEquals(longKey,
                WorkflowPostApprovalService.idempotencyKey(longId, "LEDGER_ENTRY", "COMPLETED"));
    }

    // ======================================================================
    // 落账计数：插入 / 冲突跳过 / 空扫描
    // ======================================================================

    @Test
    void dispatchInsertsAllActionsAndCountsDispatched() {
        jdbc.instances.add(instanceMap("INST-1", "purchase_apply", "采购合同申请", "COMPLETED",
                "101", "{\"amount\":80000}", null));
        jdbc.insertRows = 1;

        Map<String, Object> out = service.dispatch(0L, null, null, 20);

        assertEquals(3, out.get("dispatched"));
        assertEquals(0, out.get("skipped"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(3, items.size());
        for (Map<String, Object> item : items) {
            assertEquals("DONE", item.get("status"));
            assertNotNull(item.get("idempotencyKey"));
            assertEquals(5, item.keySet().size(), "§2.7 item 仅五个字段");
        }
        // 红线：只允许写 fe_wf_post_action，且幂等冲突子句存在
        assertFalse(jdbc.updateSqls.isEmpty());
        for (String sql : jdbc.updateSqls) {
            assertTrue(sql.contains("INSERT INTO fe_wf_post_action"));
            assertTrue(sql.contains("ON CONFLICT (tenant_id, idempotency_key) DO NOTHING"));
            assertFalse(sql.contains("UPDATE fe_wf_task"));
            assertFalse(sql.contains("UPDATE fe_wf_process_instance"));
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
        assertEquals("/workflow/workflow/mine", refs.get(0).get("route"));
    }

    @Test
    void dispatchConflictCountsSkippedAndReadsExistingRow() {
        jdbc.instances.add(instanceMap("INST-1", "leave", "年假登记", "COMPLETED",
                "101", "{}", null));
        jdbc.insertRows = 0;
        jdbc.existingRows.add(existingActionRow("DONE", "此前已登记的待投递通知"));

        Map<String, Object> out = service.dispatch(0L, null, null, 20);

        assertEquals(0, out.get("dispatched"));
        assertEquals(1, out.get("skipped"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, items.size());
        assertEquals("DONE", items.get(0).get("status"));
        assertEquals("此前已登记的待投递通知", items.get(0).get("detail"));
        assertEquals(1, jdbc.updateSqls.size());
    }

    @Test
    void dispatchEmptyScanReturnsDataReadyFalseWithNoticeAndRefs() {
        Map<String, Object> out = service.dispatch(0L, null, null, 20);

        assertEquals(0, out.get("dispatched"));
        assertEquals(0, out.get("skipped"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertNotNull(out.get("notice"));
        assertFalse(String.valueOf(out.get("notice")).isBlank());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertFalse(refs.isEmpty());
        assertEquals("/workflow/workflow/mine", refs.get(0).get("route"));
    }

    @Test
    void dispatchExplicitUnknownStatusProducesNoticeWithoutItems() {
        jdbc.instances.add(instanceMap("INST-X", "leave", "年假", "RUNNING", "101", "{}", null));
        Map<String, Object> out = service.dispatch(0L, "INST-X", null, 20);

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertTrue(((List<?>) out.get("items")).isEmpty());
        assertNotNull(out.get("notice"));
        assertTrue(String.valueOf(out.get("notice")).contains("RUNNING"));
    }

    // ======================================================================
    // 台账查询
    // ======================================================================

    @Test
    void statusQueryMapsRowsAndEmptyNotice() {
        jdbc.actionRows.add(actionRow("INST-1", "NOTIFICATION", "DONE", 0,
                "消息已登记为待投递", "post:INST-1:NOTIFICATION:COMPLETED"));

        Map<String, Object> out = service.status(0L, null, 20);
        assertEquals(1, out.get("count"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        Map<String, Object> item = items.get(0);
        assertEquals("INST-1", item.get("instanceId"));
        assertEquals("NOTIFICATION", item.get("actionType"));
        assertEquals("DONE", item.get("status"));
        assertEquals(0, item.get("retries"));
        assertEquals("post:INST-1:NOTIFICATION:COMPLETED", item.get("idempotencyKey"));
        assertNotNull(item.get("updatedAt"));
        assertFalse(((List<?>) out.get("sourceRefs")).isEmpty());

        jdbc.actionRows.clear();
        Map<String, Object> empty = service.status(0L, "INST-1", 20);
        assertEquals(0, empty.get("count"));
        assertEquals(Boolean.FALSE, empty.get("dataReady"));
        assertNotNull(empty.get("notice"));
    }

    // ======================================================================
    // 测试夹具
    // ======================================================================

    private static InstanceRow instance(String id, String defKey, String name, String status,
                                        String startUser, String variables, String cancelReason) {
        return new InstanceRow(id, defKey, "BIZ-1", name, "desc", status, startUser,
                variables, cancelReason, LocalDateTime.now().minusHours(1), LocalDateTime.now());
    }

    private static Map<String, Object> instanceMap(String id, String defKey, String name, String status,
                                                   String startUser, String variables,
                                                   String cancelReason) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", id);
        row.put("definition_key", defKey);
        row.put("business_key", "BIZ-1");
        row.put("name", name);
        row.put("description", "desc");
        row.put("status", status);
        row.put("start_user_id", startUser);
        row.put("variables", variables);
        row.put("cancel_reason", cancelReason);
        row.put("start_time", Timestamp.valueOf("2026-12-29 09:00:00"));
        row.put("end_time", Timestamp.valueOf("2026-12-29 10:00:00"));
        return row;
    }

    private static Map<String, Object> existingActionRow(String status, String detail) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("status", status);
        row.put("retries", 0);
        row.put("detail", detail);
        return row;
    }

    private static Map<String, Object> actionRow(String instanceId, String actionType, String status,
                                                 int retries, String detail, String key) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", instanceId);
        row.put("action_type", actionType);
        row.put("status", status);
        row.put("retries", retries);
        row.put("detail", detail);
        row.put("idempotency_key", key);
        row.put("update_time", Timestamp.valueOf("2026-12-29 10:05:00"));
        return row;
    }

    /** 手写 Fake：按 SQL 片段路由，不连库；update 仅允许 INSERT fe_wf_post_action。 */
    static final class FakeJdbc extends NamedParameterJdbcTemplate {

        final List<Map<String, Object>> instances = new ArrayList<>();
        final List<Map<String, Object>> tasks = new ArrayList<>();
        final List<Map<String, Object>> actionRows = new ArrayList<>();
        final List<Map<String, Object>> existingRows = new ArrayList<>();
        final List<String> updateSqls = new ArrayList<>();
        int insertRows = 1;

        FakeJdbc() {
            super(new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p"));
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
            if (sql.contains("FROM fe_wf_process_instance")) {
                return instances;
            }
            if (sql.contains("FROM fe_wf_task")) {
                return tasks;
            }
            if (sql.contains("idempotency_key = :idempotencyKey")) {
                return existingRows;
            }
            if (sql.contains("FROM fe_wf_post_action")) {
                return actionRows;
            }
            return List.of();
        }

        @Override
        public int update(String sql, SqlParameterSource paramSource) {
            updateSqls.add(sql);
            if (sql.contains("INSERT INTO fe_wf_post_action")) {
                return insertRows;
            }
            throw new AssertionError("W4 不允许写 fe_wf_post_action 以外的表: " + sql);
        }
    }
}
