package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 流程域只读能力：我发起的流程、流程详情与审批记录。
 *
 * <p>R3 个人视角口径修复（2026-12-30）：
 * <ul>
 *   <li>{@code workflow.initiated.list}：租户/身份非法时 fail-closed 直接返回空并给出 notice；
 *       租户谓词改 {@code IN (:tenantNum, 0)}；状态文案走 {@link OaCapabilitySupport#workflowStatusText}
 *       （补齐 4=已取消 / 9=已终止 / 99=孤儿标记，旧实现显示「其他(9)」）。</li>
 *   <li>{@code workflow.inst.detail}：参与人判定除「发起人 / 管理员 / 经 fe_wf_task 关联的办理人」外，
 *       新增签批桥直连 {@code fe_wf_step_sign_user.inst_id → :inst} 的参与人判定
 *       （{@link WorkflowRuntimeReadStore#isInstanceParticipant}），
 *       不再只依赖 fe_wf_task 是否仍有对应行（真实库 assignee 全 NULL，签批桥是唯一权威归属）；
 *       步骤表 tenant_id 列由单形态 {@code = :tenantText} 改为四形态 IN；状态文案补齐 4/9/99。</li>
 * </ul>
 * 所有查询统一走 {@code queryForList} + Java 侧映射，便于 SQL 路由式单测。
 */
@Configuration
public class OaWorkflowCapabilities {

    private static final String LIMIT_SCHEMA = "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\","
            + "\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler workflowInitiatedList(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("workflow.initiated.list", "我发起的流程",
                "查询当前员工发起的流程实例列表（流程名称、状态、当前步骤、发起时间）",
                "流程", "READ", LIMIT_SCHEMA, (ctx, args) -> {
                    int limit = OaCapabilitySupport.limit(args, 10);
                    long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
                    String uidText = ctx == null || ctx.userId() == null ? null : String.valueOf(ctx.userId());
                    Map<String, Object> sourceRef = OaCapabilitySupport.sourceRef("query",
                            "workflow.initiated.list", "我发起的流程", "/workflow/workflow/task", null);
                    if (!WorkflowRuntimeReadStore.tenantUsable(tenantNum) || uidText == null || uidText.isBlank()) {
                        // fail-closed：非法租户/身份不发起查询，避免 IN(-1,0) 泄漏默认租户数据。
                        return OaCapabilitySupport.queryResult("items", List.of(),
                                "租户上下文或当前员工身份非法，未查询我发起的流程（fail-closed，不跨租户、不猜人）。",
                                sourceRef);
                    }
                    List<Map<String, Object>> rows = jdbc.queryForList(
                            "SELECT inst_id, name, process_name, sn, status, current_step_name, "
                                    + "start_time, business_type, business_key FROM fe_wf_inst_info "
                                    + "WHERE starter = :uidText AND tenant_id IN (:tenantNum, 0) "
                                    + "AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0 "
                                    + "ORDER BY start_time DESC, id DESC LIMIT :lim",
                            new MapSqlParameterSource("uidText", uidText).addValue("tenantNum", tenantNum)
                                    .addValue("lim", limit));
                    List<Map<String, Object>> items = new ArrayList<>();
                    for (Map<String, Object> r : rows) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("instId", asString(r.get("inst_id")));
                        item.put("name", asString(r.get("name")));
                        item.put("processName", asString(r.get("process_name")));
                        item.put("sn", asString(r.get("sn")));
                        item.put("status", OaCapabilitySupport.workflowStatusText(asInt(r.get("status"))));
                        item.put("currentStepName", asString(r.get("current_step_name")));
                        item.put("businessType", asString(r.get("business_type")));
                        item.put("businessKey", asString(r.get("business_key")));
                        item.put("startTime", OaCapabilitySupport.fmtTimestamp(r.get("start_time")));
                        items.add(item);
                    }
                    // R3：count = 业务总数（不受 LIMIT 截断），returned = 本次返回条数；
                    // 旧实现 count=items.size() 把「本页 10 条」当成「共 10 条」，KPI/文案都会说少。
                    List<Map<String, Object>> cntRows = jdbc.queryForList(
                            "SELECT count(*) AS cnt FROM fe_wf_inst_info "
                                    + "WHERE starter = :uidText AND tenant_id IN (:tenantNum, 0) "
                                    + "AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0",
                            new MapSqlParameterSource("uidText", uidText).addValue("tenantNum", tenantNum));
                    long total = WorkflowTodoCapability.scalarCount(cntRows);
                    Map<String, Object> out = OaCapabilitySupport.queryResult("items", items, "暂无我发起的流程", sourceRef);
                    out.put("count", Math.toIntExact(total));
                    out.put("returned", items.size());
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler workflowInstDetail(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"instId\":{\"type\":\"string\","
                + "\"description\":\"流程实例ID\"}},\"required\":[\"instId\"],\"additionalProperties\":false}";
        WorkflowRuntimeReadStore reader = new WorkflowRuntimeReadStore(jdbc);
        return new SimpleCapability("workflow.inst.detail", "流程详情与审批记录",
                "按流程实例ID查询流程基本信息、步骤进度和审批意见（仅限本人发起或本人参与办理的流程）",
                "流程", "READ", schema, (ctx, args) -> {
                    String instId = OaCapabilitySupport.str(args, "instId", true, 64);
                    String uid = OaCapabilitySupport.userId(ctx);
                    long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
                    if (!WorkflowRuntimeReadStore.tenantUsable(tenantNum)) {
                        throw new IllegalArgumentException("租户上下文非法，无法查看流程详情：" + instId);
                    }
                    String tenantPadded = String.format("%06d", tenantNum);
                    MapSqlParameterSource headParams = new MapSqlParameterSource("inst", instId)
                            .addValue("tenantNum", tenantNum);
                    List<Map<String, Object>> heads = jdbc.queryForList(
                            "SELECT inst_id, name, process_name, sn, starter, status, current_step_name, "
                                    + "start_time, business_type, business_key FROM fe_wf_inst_info "
                                    + "WHERE inst_id = :inst AND tenant_id IN (:tenantNum, 0) "
                                    + "AND COALESCE(del_flag, 0) = 0 "
                                    + "AND COALESCE(delete_status, 0) = 0 LIMIT 1", headParams);
                    if (heads.isEmpty()) {
                        throw new IllegalArgumentException("流程实例不存在：" + instId);
                    }
                    Map<String, Object> hr = heads.get(0);
                    Map<String, Object> head = new LinkedHashMap<>();
                    head.put("instId", asString(hr.get("inst_id")));
                    head.put("name", asString(hr.get("name")));
                    head.put("processName", asString(hr.get("process_name")));
                    head.put("sn", asString(hr.get("sn")));
                    head.put("starter", asString(hr.get("starter")));
                    head.put("status", OaCapabilitySupport.workflowStatusText(asInt(hr.get("status"))));
                    head.put("currentStepName", asString(hr.get("current_step_name")));
                    head.put("businessType", asString(hr.get("business_type")));
                    head.put("businessKey", asString(hr.get("business_key")));
                    head.put("startTime", OaCapabilitySupport.fmtTimestamp(hr.get("start_time")));

                    boolean starter = uid.equals(asString(hr.get("starter")));
                    // R3：参与人判定统一走签批桥（用户是否在 fe_wf_step_sign_user 有该 inst 的行，含已办、未删除），
                    // 不再要求 fe_wf_task 必须仍有行/看 assignee（真实库 assignee 全 NULL）。
                    boolean participant = reader.isInstanceParticipant(tenantNum, instId, uid);
                    if (!ctx.admin() && !starter && !participant) {
                        // 兜底兼容：历史任务口径（assignee 或经 task 关联的桥表行 / 候选数字号）
                        List<Map<String, Object>> cntRows = jdbc.queryForList(
                                "SELECT count(*) AS cnt FROM fe_wf_task t "
                                        + "WHERE t.tenant_id IN (:tenantNum, 0) "
                                        + "AND COALESCE(t.del_flag, 0) = 0 "
                                        + "AND (t.assignee = :uidText "
                                        + "  OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s "
                                        + "              WHERE s.task_id = t.task_id AND s.user_id = :uidText "
                                        + "                AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                                        + "                AND COALESCE(s.del_flag, 0) = 0)) "
                                        + "AND (t.proc_inst_id = :inst OR t.process_instance_id = :inst "
                                        + "  OR EXISTS (SELECT 1 FROM fe_wf_inst_info i "
                                        + "             WHERE i.taskid = t.task_id AND i.inst_id = :inst "
                                        + "               AND i.tenant_id IN (:tenantNum, 0) AND COALESCE(i.del_flag, 0) = 0) "
                                        + "  OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s2 "
                                        + "             WHERE s2.task_id = t.task_id AND s2.inst_id = :inst "
                                        + "               AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s2.tenant_id", tenantNum) + " "
                                        + "               AND COALESCE(s2.del_flag, 0) = 0))",
                                new MapSqlParameterSource("inst", instId).addValue("uidText", uid)
                                        .addValue("tenantNum", tenantNum)
                                        .addValue("tenantText", Long.toString(tenantNum))
                                        .addValue("tenantPadded", tenantPadded));
                        if (WorkflowTodoCapability.scalarCount(cntRows) == 0L) {
                            throw new IllegalArgumentException("无权查看该流程实例：" + instId);
                        }
                    }
                    List<Map<String, Object>> stepRows = jdbc.queryForList(
                            "SELECT step_name, sort_no, receive_time, deal_time, deal_user FROM fe_wf_inst_step "
                                    + "WHERE inst_id = :inst AND tenant_id IN (:tenantText, :tenantPadded, '0', '000000') "
                                    + "AND del_flag = 0 ORDER BY sort_no ASC, id ASC LIMIT 50",
                            new MapSqlParameterSource("inst", instId)
                                    .addValue("tenantText", Long.toString(tenantNum))
                                    .addValue("tenantPadded", tenantPadded));
                    List<Map<String, Object>> steps = new ArrayList<>();
                    for (Map<String, Object> r : stepRows) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("stepName", asString(r.get("step_name")));
                        item.put("sortNo", asInt(r.get("sort_no")));
                        item.put("receiveTime", OaCapabilitySupport.fmtTimestamp(r.get("receive_time")));
                        item.put("dealTime", OaCapabilitySupport.fmtTimestamp(r.get("deal_time")));
                        item.put("dealUser", asString(r.get("deal_user")));
                        steps.add(item);
                    }
                    List<Map<String, Object>> opinionRows = jdbc.queryForList(
                            "SELECT user_name, step_name, content, approval_result, post_time FROM fe_wf_opinion "
                                    + "WHERE inst_id = :inst AND tenant_id IN (:tenantNum, 0) AND COALESCE(del_flag, 0) = 0 "
                                    + "ORDER BY post_time ASC, id ASC LIMIT 100",
                            new MapSqlParameterSource("inst", instId).addValue("tenantNum", tenantNum));
                    List<Map<String, Object>> opinions = new ArrayList<>();
                    for (Map<String, Object> r : opinionRows) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("userName", asString(r.get("user_name")));
                        item.put("stepName", asString(r.get("step_name")));
                        item.put("content", asString(r.get("content")));
                        item.put("approvalResult", resultText(r.get("approval_result")));
                        item.put("postTime", OaCapabilitySupport.fmtTimestamp(r.get("post_time")));
                        opinions.add(item);
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("instance", head);
                    out.put("steps", steps);
                    out.put("opinions", opinions);
                    out.put("dataReady", true);
                    out.put("sourceRefs", List.of(OaCapabilitySupport.sourceRef("D3WorkflowInstance",
                            String.valueOf(head.get("instId")), OaCapabilitySupport.objStr(head.get("name")),
                            "/workflow/workflow/task", null)));
                    return out;
                });
    }

    private static Integer asInt(Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        if (v != null && String.valueOf(v).matches("-?\\d+")) {
            return Integer.parseInt(String.valueOf(v));
        }
        return null;
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static Object resultText(Object v) {
        if (v == null) {
            return null;
        }
        int n = ((Number) v).intValue();
        return n == 1 ? "同意" : n == 2 ? "不同意" : String.valueOf(n);
    }
}