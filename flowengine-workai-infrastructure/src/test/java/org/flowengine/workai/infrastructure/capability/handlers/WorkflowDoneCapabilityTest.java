package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * R3「我的已办」口径单测：镜像经典 {@code StepSignUserMapper.selectDoneByUserId / countDoneByUserId}。
 *
 * <ul>
 *   <li>已办理分支：{@code deal_status = 1}（旧 SQL 用「任意桥表行 EXISTS」会把未办行当已办）、
 *       {@code (inst_id, step_id, user_id)} 去重、{@code (inst 缺失 OR delete_status=0)}；</li>
 *   <li>本人发起分支：{@code starter = :uidText} 且无本人已办签批行（admin 真实库 55 条，旧 SQL 全漏）；</li>
 *   <li>两段 UNION ALL + ORDER BY sort_time DESC NULLS LAST；count=两段总条数（admin 真实库 68），returned=本页条数；</li>
 *   <li>status 输出流程实例真实中文状态（3=已办结 / 2=执行中 / 9=已终止 / 4=已取消），不再按任务状态硬编码已同意/已驳回；</li>
 *   <li>instId 直接取桥表/实例行的 hex inst_id；历史 assignee 兼容行（真库 0 行）保留旧 status 文案与读层解析。</li>
 * </ul>
 */
@Tag("local")
@Tag("dev")
class WorkflowDoneCapabilityTest {

    private record CapturedQuery(String sql, SqlParameterSource params) {
    }

    private final List<CapturedQuery> queries = new ArrayList<>();
    private Function<String, List<Map<String, Object>>> router = sql -> List.of();
    private boolean forbidQueries;

    private WorkflowDoneCapability capability() {
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(
                new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:5432/fake", "u", "p")) {
            @Override
            public List<Map<String, Object>> queryForList(String sql, SqlParameterSource paramSource) {
                if (forbidQueries) {
                    throw new AssertionError("非法租户/身份上下文禁止发起任何查询: " + sql);
                }
                queries.add(new CapturedQuery(sql, paramSource));
                return router.apply(sql);
            }
        };
        return new WorkflowDoneCapability(jdbc);
    }

    private static CapabilityContext ctx(String tenantId, Long userId) {
        return new CapabilityContext(tenantId, userId, null, false, "127.0.0.1", null, null, null);
    }

    private static Map<String, Object> classicRow(String instId, String taskId, String sourceKind, int instStatus) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("inst_id", instId);
        row.put("step_id", "S1");
        row.put("user_id", "1");
        row.put("task_id", taskId);
        row.put("source_kind", sourceKind);
        row.put("sort_time", LocalDateTime.of(2026, 12, 29, 9, 15));
        row.put("sign_id", 99L);
        row.put("inst_name", "请假流程-" + instId);
        row.put("process_name", "请假审批流程");
        row.put("inst_status", instStatus);
        row.put("inst_taskid", taskId);
        row.put("task_name", "部门审批任务");
        row.put("proc_inst_id", "112525");
        row.put("business_type", "leave");
        row.put("business_key", "BK-1");
        return row;
    }

    private static Map<String, Object> legacyRow(String taskId, int taskStatus) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("task_id", taskId);
        row.put("task_name", "历史已办任务");
        row.put("proc_inst_id", "112526");
        row.put("process_instance_id", null);
        row.put("task_status", taskStatus);
        row.put("business_type", "leave");
        row.put("business_key", "BK-L");
        row.put("sort_time", LocalDateTime.of(2026, 12, 28, 18, 0));
        return row;
    }

    private static boolean isClassicList(String sql) {
        return sql.contains("UNION ALL") && sql.contains("ORDER BY t.sort_time DESC NULLS LAST") && sql.contains("LIMIT :lim");
    }

    private static boolean isLegacyList(String sql) {
        return sql.contains("FROM fe_wf_task t") && sql.contains("t.status IN (2, 3)") && sql.contains("LIMIT :lim");
    }

    private CapturedQuery classicQuery() {
        return queries.stream().filter(q -> isClassicList(q.sql())).findFirst()
                .orElseThrow(() -> new AssertionError("未发起 done.list 经典口径主查询"));
    }

    @Test
    void classicSqlMirrorsOfficialDoneQuery() {
        router = sql -> isClassicList(sql) ? List.of(classicRow("HEX-1", "T-1", "DEALT", 3)) : List.of();
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of("limit", 10));

        CapturedQuery main = classicQuery();
        String sql = main.sql();
        assertTrue(sql.contains("FROM fe_wf_step_sign_user s"), sql);
        assertTrue(sql.contains("s.deal_status = 1"), "只认已办理行（deal_status=1）: " + sql);
        assertTrue(sql.contains("PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id DESC"), sql);
        assertTrue(sql.contains("COALESCE(s.deal_time, s.create_time) AS sort_time"), sql);
        assertTrue(sql.contains("i.delete_status = 0 OR i.delete_status IS NULL"), sql);
        assertTrue(sql.contains("UNION ALL"), sql);
        assertTrue(sql.contains("i.starter = :uidText"), "必须包含本人发起分支（经典已办 68 = 13 已办 + 55 发起）: " + sql);
        assertTrue(sql.contains("NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s2"), sql);
        assertTrue(sql.contains("ORDER BY t.sort_time DESC NULLS LAST, t.sign_id DESC LIMIT :lim"), sql);
        assertTrue(sql.contains("s.tenant_id IN (:tenantText, :tenantPadded, '0', '000000')"), sql);
        assertTrue(sql.contains("i.tenant_id IN (:tenantNum, 0)"), sql);
        assertFalse(sql.contains("t.status IN (2, 3)"), "经典口径不再按 fe_wf_task.status 判已办: " + sql);

        Object uid = main.params().getValue("uidText");
        assertInstanceOf(String.class, uid);
        assertEquals("1", uid);
        assertEquals(0L, main.params().getValue("tenantNum"));
        assertEquals(10, main.params().getValue("lim"));

        assertEquals(1, out.get("count"));
        assertEquals(1, out.get("returned"));
    }

    @Test
    void dealtAndInitiatedRowsMapToRealStatusAndBridgeInstId() {
        router = sql -> isClassicList(sql)
                ? List.of(classicRow("HEX-D", "T-1", "DEALT", 3), classicRow("HEX-I", "T-2", "INITIATED", 2))
                : List.of();
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(2, items.size());
        Map<String, Object> dealt = items.get(0);
        assertEquals("HEX-D", dealt.get("instId"));
        assertEquals("T-1", dealt.get("taskId"));
        assertEquals("部门审批任务", dealt.get("taskName"));
        assertEquals("已办结", dealt.get("status"), "status 为流程实例真实状态中文（3=已办结），不是任务状态已同意");
        assertEquals("DEALT", dealt.get("source"));
        assertEquals("112525", dealt.get("processInstanceId"));
        assertEquals("2026-12-29 09:15", dealt.get("endTime"));
        Map<String, Object> initiated = items.get(1);
        assertEquals("HEX-I", initiated.get("instId"));
        assertEquals("执行中", initiated.get("status"));
        assertEquals("INITIATED", initiated.get("source"));
    }

    @Test
    void truncatedPageCountsBusinessTotalNotPageSize() {
        List<Map<String, Object>> tenRows = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tenRows.add(classicRow("HEX-" + i, "T-" + i, i % 2 == 0 ? "DEALT" : "INITIATED", i % 2 == 0 ? 3 : 1));
        }
        router = sql -> {
            if (isClassicList(sql)) {
                return tenRows;
            }
            if (isLegacyList(sql)) {
                return List.of();
            }
            if (sql.contains("SELECT count(*) FROM (") && sql.contains("s.deal_status = 1")) {
                return List.of(Map.of("count", 13L)); // admin 真库已办理 13
            }
            if (sql.contains("SELECT count(*) FROM fe_wf_inst_info i")) {
                return List.of(Map.of("count", 55L)); // admin 真库本人发起无已办行 55
            }
            if (sql.contains("SELECT count(*) AS cnt FROM fe_wf_task t")) {
                return List.of(Map.of("cnt", 0L));
            }
            return List.of();
        };
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of("limit", 10));

        assertEquals(68, out.get("count"), "count 必须是经典已办总数 68（13+55），不是本页 10 条或旧口径 13 条");
        assertEquals(10, out.get("returned"));
        assertEquals(10, ((List<?>) out.get("items")).size());
    }

    @Test
    void legacyAssigneeRowMapsOldStatusAndResolvesInstId() {
        router = sql -> isLegacyList(sql) ? List.of(legacyRow("T-OLD", 2)) : List.of();
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(1, items.size());
        assertEquals("T-OLD", items.get(0).get("taskId"));
        assertEquals("已同意", items.get(0).get("status"));
        assertEquals("LEGACY_ASSIGNEE", items.get(0).get("source"));
        assertNull(items.get(0).get("instId"), "统一读层查无 → null");
        CapturedQuery legacy = queries.stream().filter(q -> isLegacyList(q.sql())).findFirst().orElseThrow();
        assertTrue(legacy.sql().contains("NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s"), legacy.sql());
    }

    @Test
    void terminalAndCancelledStatusTextCovered() {
        router = sql -> isClassicList(sql)
                ? List.of(classicRow("HEX-9", "T-9", "INITIATED", 9), classicRow("HEX-4", "T-4", "INITIATED", 4))
                : List.of();
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals("已终止", items.get(0).get("status"), "9=已终止（旧实现输出 其他(9)）");
        assertEquals("已取消", items.get(1).get("status"), "4=已取消（旧实现输出 其他(4)）");
    }

    @Test
    void invalidTenantAndMissingUidFailClosedWithoutQuery() {
        forbidQueries = true;
        WorkflowDoneCapability cap = capability();

        Map<String, Object> badTenant = cap.execute(ctx("abc", 1L), Map.of());
        assertEquals(Boolean.FALSE, badTenant.get("dataReady"));
        assertEquals(List.of(), badTenant.get("items"));
        assertTrue(String.valueOf(badTenant.get("notice")).contains("租户"));

        Map<String, Object> noUid = cap.execute(ctx("000000", null), Map.of());
        assertEquals(Boolean.FALSE, noUid.get("dataReady"));
        assertTrue(String.valueOf(noUid.get("notice")).contains("员工身份"));
        assertTrue(queries.isEmpty());
    }

    @Test
    void emptyResultReturnsReadyFalseNotice() {
        router = sql -> List.of();
        WorkflowDoneCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 7L), Map.of("limit", 5));

        assertEquals(0, out.get("count"));
        assertEquals(0, out.get("returned"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("暂无已办任务", out.get("notice"));
    }

    @Test
    void nonZeroTenantDoesNotBundleDefaultTenantForms() {
        router = sql -> isClassicList(sql) ? List.of(classicRow("HEX-1", "T-1", "DEALT", 3)) : List.of();
        WorkflowDoneCapability cap = capability();

        cap.execute(ctx("5", 1L), Map.of());

        CapturedQuery main = classicQuery();
        assertEquals(5L, main.params().getValue("tenantNum"));
        assertEquals("5", main.params().getValue("tenantText"));
        assertEquals("000005", main.params().getValue("tenantPadded"));
        assertTrue(main.sql().contains("s.tenant_id IN (:tenantText, :tenantPadded)"), main.sql());
        assertFalse(main.sql().contains("'000000'"), main.sql());
    }
}