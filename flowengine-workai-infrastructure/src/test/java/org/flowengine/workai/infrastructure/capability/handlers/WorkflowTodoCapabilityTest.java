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
 * R3「我的待办」口径单测：镜像经典 {@code StepSignUserMapper.selectTodoByUserIdPage / countTodoByUserId}。
 *
 * <ul>
 *   <li>驱动表必须是 {@code fe_wf_step_sign_user s}（真实库 assignee 全 NULL），
 *       {@code deal_status=0}、{@code (inst_id, step_id, user_id)} 去重、排除实例 status IN (0,3,9) / 冻结 / 删除 / 注销；</li>
 *   <li>user_id / tenant_id 均为 varchar：参数传 String；租户 0 兼容 '0'/'000000'，非 0 租户不夹带默认租户；</li>
 *   <li>instId 直接取桥表行 {@code s.inst_id}（hex，零额外查询）；缺 inst_id 才回退统一读层；查不到为 null + 诚实 notice；</li>
 *   <li>count=业务总数（分页时为 COUNT 查询结果，admin 真实库 41），returned=本页条数；</li>
 *   <li>历史 assignee 兼容口径仅在无桥表行时生效；非法租户/缺失身份 fail-closed 零查询。</li>
 * </ul>
 *
 * <p>不连真实数据库，按 SQL 片段路由构造行（与既有测试风格一致）。
 */
@Tag("local")
@Tag("dev")
class WorkflowTodoCapabilityTest {

    private record CapturedQuery(String sql, SqlParameterSource params) {
    }

    private final List<CapturedQuery> queries = new ArrayList<>();
    private Function<String, List<Map<String, Object>>> router = sql -> List.of();
    private boolean forbidQueries;

    private WorkflowTodoCapability capability() {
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
        return new WorkflowTodoCapability(jdbc);
    }

    private static CapabilityContext ctx(String tenantId, Long userId) {
        return new CapabilityContext(tenantId, userId, null, false, "127.0.0.1", null, null, null);
    }

    private static Map<String, Object> classicRow(String taskId, String instId, String signId) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("sign_id", signId);
        row.put("task_id", taskId);
        row.put("inst_id", instId);
        row.put("step_id", "S1");
        row.put("reach_time", LocalDateTime.of(2026, 12, 29, 10, 30));
        row.put("task_name", "请假审批");
        row.put("proc_inst_id", "112525");
        row.put("process_instance_id", null);
        row.put("business_type", "leave");
        row.put("business_key", "BK-1");
        row.put("inst_name", "请假流程");
        row.put("process_name", "请假审批流程");
        row.put("current_step_name", "部门审批");
        return row;
    }

    private static Map<String, Object> legacyRow(String taskId) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("task_id", taskId);
        row.put("task_name", "历史任务");
        row.put("proc_inst_id", "112526");
        row.put("process_instance_id", null);
        row.put("business_type", "leave");
        row.put("business_key", "BK-L");
        row.put("reach_time", LocalDateTime.of(2026, 12, 28, 9, 0));
        row.put("inst_name", null);
        row.put("process_name", null);
        row.put("current_step_name", null);
        return row;
    }

    private static boolean isClassicList(String sql) {
        return sql.contains("FROM fe_wf_step_sign_user s") && sql.contains("ROW_NUMBER() OVER")
                && sql.contains("WHERE z.rn = 1");
    }

    private static boolean isLegacyList(String sql) {
        return sql.contains("FROM fe_wf_task t") && sql.contains("t.assignee = :uidText")
                && sql.contains("LIMIT :lim");
    }

    private CapturedQuery classicQuery() {
        return queries.stream().filter(q -> isClassicList(q.sql())).findFirst()
                .orElseThrow(() -> new AssertionError("未发起 todo.list 经典口径主查询"));
    }

    @Test
    void classicSqlMirrorsOfficialTodoQuery() {
        router = sql -> isClassicList(sql) ? List.of(classicRow("T-1", "HEX-1", "11")) : List.of();
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of("limit", 10));

        CapturedQuery main = classicQuery();
        String sql = main.sql();
        assertTrue(sql.contains("FROM fe_wf_step_sign_user s"), sql);
        assertTrue(sql.contains("s.user_id = :uidText"), sql);
        assertTrue(sql.contains("s.deal_status = 0"), sql);
        assertTrue(sql.contains("i.status NOT IN (0, 3, 9)"), "必须排除已撤回/已办结/已终止实例（旧 SQL 多 17 条残留）: " + sql);
        assertTrue(sql.contains("i.hold_up_status = 0 OR i.hold_up_status IS NULL"), sql);
        assertTrue(sql.contains("i.delete_status = 0 OR i.delete_status IS NULL"), sql);
        assertTrue(sql.contains("PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id ASC"), sql);
        assertTrue(sql.contains("WHERE z.rn = 1"), sql);
        assertTrue(sql.contains("ORDER BY z.reach_time DESC NULLS LAST, z.sign_id DESC LIMIT :lim"), sql);
        // 桥表 varchar 租户四形态（租户 0）；实例表 bigint 双形态
        assertTrue(sql.contains("s.tenant_id IN (:tenantText, :tenantPadded, '0', '000000')"), sql);
        assertTrue(sql.contains("i.tenant_id IN (:tenantNum, 0)"), sql);
        assertFalse(sql.contains("t.status IN (0, 1)"), "经典口径不再以 fe_wf_task.status 为过滤条件: " + sql);

        Object uid = main.params().getValue("uidText");
        assertInstanceOf(String.class, uid, "user_id 列为 varchar，参数必须传字符串（即便库/上下文是数字）");
        assertEquals("1", uid);
        assertEquals(0L, main.params().getValue("tenantNum"));
        assertEquals("0", main.params().getValue("tenantText"));
        assertEquals("000000", main.params().getValue("tenantPadded"));
        assertEquals(10, main.params().getValue("lim"));

        assertEquals(1, out.get("count"));
        assertEquals(1, out.get("returned"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
    }

    @Test
    void itemMapsBridgeInstIdAndLegacyFields() {
        router = sql -> isClassicList(sql) ? List.of(classicRow("T-1", "HEX-INST-1", "11")) : List.of();
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todos = (List<Map<String, Object>>) out.get("todos");
        assertEquals(1, todos.size());
        Map<String, Object> item = todos.get(0);
        assertEquals("T-1", item.get("taskId"));
        assertEquals("请假审批", item.get("taskName"));
        assertEquals("HEX-INST-1", item.get("instId"), "instId 直接取桥表 s.inst_id（与经典页同源）");
        assertEquals("112525", item.get("processInstanceId"), "旧字段语义不变：引擎数字号 proc_inst_id");
        assertEquals("leave", item.get("businessType"));
        assertEquals("BK-1", item.get("businessKey"));
        assertEquals("2026-12-29 10:30", item.get("createTime"));
        assertEquals("请假审批流程", item.get("processName"));
        assertEquals("部门审批", item.get("currentStepName"));
        // 桥表行自带 hex inst_id 时应零额外查询（旧实现每行 3 次关联查询）：仅剩经典主查询 + 历史兼容查询（返回空）。
        assertEquals(2, queries.size(), "只应发起经典主查询与历史兼容查询，不应逐行解析实例");
        assertTrue(queries.stream().noneMatch(q -> q.sql().contains("taskid = :taskId")
                || q.sql().contains("WHERE task_id = :taskId")), "不得再按行回查实例/任务");
    }

    @Test
    void truncatedPageCountsBusinessTotalNotPageSize() {
        List<Map<String, Object>> tenRows = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tenRows.add(classicRow("T-" + i, "HEX-" + i, String.valueOf(100 + i)));
        }
        router = sql -> {
            if (isClassicList(sql)) {
                return tenRows;
            }
            if (sql.contains("FROM fe_wf_task t") && isLegacyList(sql)) {
                return List.of();
            }
            if (sql.contains("SELECT count(*) FROM (") && sql.contains("s.deal_status = 0")) {
                return List.of(Map.of("count", 41L)); // admin 真库经典待办总数
            }
            if (sql.contains("SELECT count(*) AS cnt FROM fe_wf_task t")) {
                return List.of(Map.of("cnt", 0L));
            }
            return List.of();
        };
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of("limit", 10));

        assertEquals(41, out.get("count"), "count 必须是业务总数 41，不是本页 10 条");
        assertEquals(10, out.get("returned"));
        assertEquals(10, ((List<?>) out.get("todos")).size());
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        // 未满页时不应发起 COUNT 查询
        queries.clear();
        router = sql -> isClassicList(sql) ? List.of(classicRow("T-1", "HEX-1", "11")) : List.of();
        Map<String, Object> small = cap.execute(ctx("000000", 1L), Map.of("limit", 10));
        assertEquals(1, small.get("count"));
        assertTrue(queries.stream().noneMatch(q -> q.sql().contains("SELECT count(*)")), "未满 LIMIT 不应额外 COUNT");
    }

    @Test
    void missingInstIdFallsBackToReadStoreThenHonestNullNotice() {
        Map<String, Object> row = classicRow("T-9", null, "12");
        router = sql -> isClassicList(sql) ? List.of(row) : List.of();
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todos = (List<Map<String, Object>>) out.get("todos");
        assertEquals(1, todos.size());
        assertNull(todos.get(0).get("instId"), "桥表无 inst_id 且统一读层查无 → null，不编造");
        assertEquals("112525", todos.get(0).get("processInstanceId"));
        assertEquals(Boolean.TRUE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("instId"));
    }

    @Test
    void legacyAssigneeRowOnlyWhenNoBridgeRow() {
        router = sql -> {
            if (isLegacyList(sql)) {
                return List.of(legacyRow("T-LEGACY"));
            }
            return List.of();
        };
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> todos = (List<Map<String, Object>>) out.get("todos");
        assertEquals(1, todos.size());
        assertEquals("T-LEGACY", todos.get(0).get("taskId"));
        assertEquals(1, out.get("count"));
        CapturedQuery legacy = queries.stream().filter(q -> isLegacyList(q.sql())).findFirst().orElseThrow();
        assertTrue(legacy.sql().contains("t.status IN (0, 1)"), legacy.sql());
        assertTrue(legacy.sql().contains("NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s"), legacy.sql());
        assertTrue(legacy.sql().contains("t.tenant_id IN (:tenantNum, 0)"), legacy.sql());
    }

    @Test
    void deduplicatesByTaskIdAcrossClassicAndLegacy() {
        Map<String, Object> dup = classicRow("T-1", "HEX-1", "11");
        router = sql -> isClassicList(sql) ? List.of(dup, classicRow("T-1", "HEX-1", "12"))
                : isLegacyList(sql) ? List.of(legacyRow("T-1")) : List.of();
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 1L), Map.of());

        assertEquals(1, ((List<?>) out.get("todos")).size(), "同一 taskId 跨口径必须去重");
        assertEquals(1, out.get("count"));
    }

    @Test
    void emptyResultReturnsReadyFalseNoticeAndSingleSourceRef() {
        router = sql -> List.of();
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", 7L), Map.of("limit", 5));

        assertEquals(0, out.get("count"));
        assertEquals(0, out.get("returned"));
        assertEquals(List.of(), out.get("todos"));
        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals("暂无待办任务", out.get("notice"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> refs = (List<Map<String, Object>>) out.get("sourceRefs");
        assertEquals(1, refs.size());
        assertEquals("workflow.todo.list", refs.get(0).get("id"));
    }

    @Test
    void invalidTenantFailsClosedWithoutAnyQuery() {
        forbidQueries = true;
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("abc", 1L), Map.of());

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertEquals(List.of(), out.get("todos"));
        assertTrue(String.valueOf(out.get("notice")).contains("租户"));
        assertTrue(queries.isEmpty(), "非法租户不得发起任何 SQL（防止 IN(-1,0) 泄漏）");
    }

    @Test
    void missingUserIdFailsClosedWithoutQuery() {
        forbidQueries = true;
        WorkflowTodoCapability cap = capability();

        Map<String, Object> out = cap.execute(ctx("000000", null), Map.of());

        assertEquals(Boolean.FALSE, out.get("dataReady"));
        assertTrue(String.valueOf(out.get("notice")).contains("员工身份"));
        assertTrue(queries.isEmpty());
    }

    @Test
    void largeStringUserIdAndNonZeroTenantPredicates() {
        router = sql -> isClassicList(sql) ? List.of(classicRow("T-1", "HEX-1", "11")) : List.of();
        WorkflowTodoCapability cap = capability();

        cap.execute(ctx("1", 2126550245974179842L), Map.of());

        CapturedQuery main = classicQuery();
        assertEquals("2126550245974179842", main.params().getValue("uidText"), "大整数 user_id 按字符串传入（不丢精度）");
        assertEquals(1L, main.params().getValue("tenantNum"));
        assertEquals("1", main.params().getValue("tenantText"));
        assertEquals("000001", main.params().getValue("tenantPadded"));
        assertTrue(main.sql().contains("s.tenant_id IN (:tenantText, :tenantPadded)"), main.sql());
        assertFalse(main.sql().contains("'000000'"), "非 0 租户不得夹带默认租户 '0'/'000000': " + main.sql());
        assertTrue(main.sql().contains("i.tenant_id IN (:tenantNum, 0)"));
    }
}