package org.flowengine.workai.infrastructure.capability.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * R3 个人视角单测：workflow.initiated.list / workflow.inst.detail（OaWorkflowCapabilities）。
 *
 * <ul>
 *   <li>initiated.list：非法租户/缺失 uid fail-closed 零查询；租户 {@code IN (:tenantNum,0)}；状态补齐 4/9/99 中文；</li>
 *   <li>inst.detail：非管理员办理人凭签批桥 {@code fe_wf_step_sign_user.inst_id} 放行（assignee 全 NULL 真实库形态），
 *       不再要求 fe_wf_task 有行；既非发起人也非参与人且任务兜底为 0 → 拒绝；</li>
 *   <li>inst.detail：步骤表租户四形态 IN（不再单形态 = :tenantText）；实例状态真实中文。</li>
 * </ul>
 */
@Tag("local")
@Tag("dev")
class OaWorkflowCapabilitiesPersonalScopeTest {

    private record CapturedQuery(String sql, SqlParameterSource params) {
    }

    private final List<CapturedQuery> queries = new ArrayList<>();
    private Function<String, List<Map<String, Object>>> router = sql -> List.of();
    private boolean forbidQueries;

    private NamedParameterJdbcTemplate jdbc() {
        return new NamedParameterJdbcTemplate(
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
    }

    private static CapabilityContext ctx(String tenantId, Long userId, boolean admin) {
        return new CapabilityContext(tenantId, userId, null, admin, "127.0.0.1", null, null, null);
    }

    private static Map<String, Object> instRow(String instId, String starter, int status) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("inst_id", instId);
        r.put("name", "请假流程-" + instId);
        r.put("process_name", "请假审批流程");
        r.put("sn", "SN-1");
        r.put("starter", starter);
        r.put("status", status);
        r.put("current_step_name", "部门审批");
        r.put("start_time", LocalDateTime.of(2026, 12, 29, 8, 0));
        r.put("business_type", "leave");
        r.put("business_key", "BK-1");
        return r;
    }

    private static boolean isBridgeByInst(String sql) {
        return sql.contains("FROM fe_wf_step_sign_user s WHERE s.inst_id = :inst AND s.user_id = :uidText");
    }

    @Test
    void initiatedListFailsClosedOnBadTenantOrMissingUid() {
        forbidQueries = true;
        WaCapabilityHandler cap = new OaWorkflowCapabilities().workflowInitiatedList(jdbc());

        Map<String, Object> badTenant = cap.execute(ctx("abc", 1L, false), Map.of());
        assertEquals(Boolean.FALSE, badTenant.get("dataReady"));
        assertEquals(List.of(), badTenant.get("items"));
        assertTrue(String.valueOf(badTenant.get("notice")).contains("租户"));

        Map<String, Object> noUid = cap.execute(ctx("000000", null, false), Map.of());
        assertEquals(Boolean.FALSE, noUid.get("dataReady"));
        assertTrue(String.valueOf(noUid.get("notice")).contains("员工身份"));
        assertTrue(queries.isEmpty());
    }

    @Test
    void initiatedListUsesStringUidDualTenantAndRealStatusText() {
        router = sql -> {
            if (sql.contains("count(*)")) {
                return List.of(Map.of("cnt", 65L)); // 业务总数 65 > 本页 2：count 必须是 65 而非 2
            }
            return sql.contains("FROM fe_wf_inst_info") && sql.contains("starter = :uidText")
                    ? List.of(instRow("HEX-1", "1", 9), instRow("HEX-2", "1", 4))
                    : List.of();
        };
        WaCapabilityHandler cap = new OaWorkflowCapabilities().workflowInitiatedList(jdbc());

        Map<String, Object> out = cap.execute(ctx("000000", 1L, false), Map.of("limit", 10));

        CapturedQuery q = queries.get(0);
        assertTrue(q.sql().contains("starter = :uidText AND tenant_id IN (:tenantNum, 0)"), q.sql());
        Object uid = q.params().getValue("uidText");
        assertInstanceOf(String.class, uid);
        assertEquals("1", uid);
        assertEquals(0L, q.params().getValue("tenantNum"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) out.get("items");
        assertEquals(2, items.size());
        assertEquals("已终止", items.get(0).get("status"), "9=已终止");
        assertEquals("已取消", items.get(1).get("status"), "4=已取消");
        assertEquals("HEX-1", items.get(0).get("instId"));
        assertEquals(65, out.get("count"), "count 必须是业务总数 65（不受 limit 截断）");
        assertEquals(2, out.get("returned"), "returned 才是本页条数");
    }

    @Test
    void instDetailAllowsNonAdminBridgeParticipantWithoutTaskRow() {
        router = sql -> {
            if (sql.contains("FROM fe_wf_task t")) {
                return List.of(Map.of("cnt", 0L));
            }
            if (sql.contains("FROM fe_wf_inst_info WHERE inst_id = :inst")) {
                return List.of(instRow("HEX-1", "8888", 2)); // 发起人不是当前用户，assignee 不支持
            }
            if (isBridgeByInst(sql)) {
                return List.of(Map.of("?column?", 1)); // 签批桥：当前用户是该实例办理人/参与人
            }
            if (sql.contains("FROM fe_wf_inst_step")) {
                return List.of(Map.of("step_name", "部门审批", "sort_no", 1, "receive_time", LocalDateTime.of(2026, 12, 29, 9, 0),
                        "deal_time", LocalDateTime.of(2026, 12, 29, 9, 30), "deal_user", "陈小俊"));
            }
            return List.of();
        };
        WaCapabilityHandler cap = new OaWorkflowCapabilities().workflowInstDetail(jdbc());

        Map<String, Object> out = cap.execute(ctx("000000", 2126550245974179842L, false), Map.of("instId", "HEX-1"));

        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        Map<String, Object> inst = (Map<String, Object>) out.get("instance");
        assertEquals("执行中", inst.get("status"));
        assertEquals(1, ((List<?>) out.get("steps")).size());
        assertTrue(queries.stream().anyMatch(q -> isBridgeByInst(q.sql())
                && "2126550245974179842".equals(q.params().getValue("uidText"))
                && "HEX-1".equals(q.params().getValue("inst"))), "必须经签批桥 inst_id 判定参与人");
        assertTrue(queries.stream().noneMatch(q -> q.sql().contains("FROM fe_wf_task t")),
                "签批桥已放行后不应再走 fe_wf_task 兜底（assignee 全 NULL）");
    }

    @Test
    void instDetailRejectsStrangerWhenBridgeEmptyAndTaskFallbackZero() {
        router = sql -> {
            if (sql.contains("FROM fe_wf_task t")) {
                return List.of(Map.of("cnt", 0L));
            }
            if (sql.contains("FROM fe_wf_inst_info WHERE inst_id = :inst")) {
                return List.of(instRow("HEX-1", "8888", 2));
            }
            return List.of();
        };
        WaCapabilityHandler cap = new OaWorkflowCapabilities().workflowInstDetail(jdbc());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> cap.execute(ctx("000000", 1001L, false), Map.of("instId", "HEX-1")));
        assertEquals("无权查看该流程实例：HEX-1", ex.getMessage());
    }

    @Test
    void instDetailAdminSkipsFallbackAndStepsUseMultiFormTenantPredicate() {
        router = sql -> {
            if (sql.contains("FROM fe_wf_task t")) {
                return List.of(Map.of("cnt", 9L));
            }
            if (sql.contains("FROM fe_wf_inst_info WHERE inst_id = :inst")) {
                return List.of(instRow("HEX-1", "8888", 3));
            }
            if (sql.contains("FROM fe_wf_inst_step")) {
                return List.of(Map.of("step_name", "发起", "sort_no", 1, "receive_time", LocalDateTime.of(2026, 12, 29, 8, 0),
                        "deal_user", "管理员"));
            }
            return List.of();
        };
        WaCapabilityHandler cap = new OaWorkflowCapabilities().workflowInstDetail(jdbc());

        Map<String, Object> out = cap.execute(ctx("000000", 1L, true), Map.of("instId", "HEX-1"));

        assertEquals(Boolean.TRUE, out.get("dataReady"));
        @SuppressWarnings("unchecked")
        Map<String, Object> inst = (Map<String, Object>) out.get("instance");
        assertEquals("已办结", inst.get("status"));
        assertTrue(queries.stream().noneMatch(q -> q.sql().contains("FROM fe_wf_task t")), "管理员不应发起兜底校验查询");
        CapturedQuery steps = queries.stream().filter(q -> q.sql().contains("FROM fe_wf_inst_step")).findFirst().orElseThrow();
        assertTrue(steps.sql().contains("tenant_id IN (:tenantText, :tenantPadded, '0', '000000')"), steps.sql());
        assertEquals("0", steps.params().getValue("tenantText"));
        assertEquals("000000", steps.params().getValue("tenantPadded"));
        assertFalse(steps.sql().contains("tenant_id = :tenantText"), "旧的单形态租户等式已移除: " + steps.sql());
    }
}