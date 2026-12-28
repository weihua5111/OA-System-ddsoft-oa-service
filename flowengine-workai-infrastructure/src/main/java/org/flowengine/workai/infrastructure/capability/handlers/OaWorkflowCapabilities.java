package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** 流程域只读能力：我发起的流程、流程详情与审批记录。 */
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
                    var rows = jdbc.query("SELECT inst_id, name, process_name, sn, status, current_step_name, "
                                    + "start_time, business_type, business_key FROM fe_wf_inst_info "
                                    + "WHERE starter = :uidText AND tenant_id = :tenantNum "
                                    + "AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0 "
                                    + "ORDER BY start_time DESC, id DESC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("lim", limit)
                                    .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), (rs, i) -> {
                                Map<String, Object> item = new LinkedHashMap<>();
                                item.put("instId", rs.getString("inst_id"));
                                item.put("name", rs.getString("name"));
                                item.put("processName", rs.getString("process_name"));
                                item.put("sn", rs.getString("sn"));
                                item.put("status", statusText(rs.getInt("status")));
                                item.put("currentStepName", rs.getString("current_step_name"));
                                item.put("businessType", rs.getString("business_type"));
                                item.put("businessKey", rs.getString("business_key"));
                                item.put("startTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_time")));
                                return item;
                            });
                    return OaCapabilitySupport.queryResult("items", rows, "暂无我发起的流程",
                            OaCapabilitySupport.sourceRef("query", "workflow.initiated.list",
                                    "我发起的流程", "/workflow/workflow/task", null));
                });
    }

    @Bean
    WaCapabilityHandler workflowInstDetail(NamedParameterJdbcTemplate jdbc) {
        String schema = "{\"type\":\"object\",\"properties\":{\"instId\":{\"type\":\"string\","
                + "\"description\":\"流程实例ID\"}},\"required\":[\"instId\"],\"additionalProperties\":false}";
        return new SimpleCapability("workflow.inst.detail", "流程详情与审批记录",
                "按流程实例ID查询流程基本信息、步骤进度和审批意见（仅限本人发起或本人参与办理的流程）",
                "流程", "READ", schema, (ctx, args) -> {
                    String instId = OaCapabilitySupport.str(args, "instId", true, 64);
                    String uid = OaCapabilitySupport.userId(ctx);
                    List<Map<String, Object>> heads = jdbc.query(
                            "SELECT inst_id, name, process_name, sn, starter, status, current_step_name, "
                                    + "start_time, business_type, business_key FROM fe_wf_inst_info "
                                    + "WHERE inst_id = :inst AND tenant_id = :tenantNum "
                                    + "AND COALESCE(del_flag, 0) = 0 "
                                    + "AND COALESCE(delete_status, 0) = 0 LIMIT 1",
                            new org.springframework.jdbc.core.namedparam.MapSqlParameterSource("inst", instId)
                                    .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), (rs, i) -> {
                                Map<String, Object> item = new LinkedHashMap<>();
                                item.put("instId", rs.getString("inst_id"));
                                item.put("name", rs.getString("name"));
                                item.put("processName", rs.getString("process_name"));
                                item.put("sn", rs.getString("sn"));
                                item.put("starter", rs.getString("starter"));
                                item.put("status", statusText(rs.getInt("status")));
                                item.put("currentStepName", rs.getString("current_step_name"));
                                item.put("businessType", rs.getString("business_type"));
                                item.put("businessKey", rs.getString("business_key"));
                                item.put("startTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("start_time")));
                                return item;
                            });
                    if (heads.isEmpty()) {
                        throw new IllegalArgumentException("流程实例不存在：" + instId);
                    }
                    Map<String, Object> head = heads.get(0);
                    boolean starter = uid.equals(String.valueOf(head.get("starter")));
                    Long taskCount = jdbc.queryForObject("SELECT count(*) FROM fe_wf_task WHERE proc_inst_id = :inst "
                                    + "AND assignee = :uidText AND tenant_id = :tenantNum "
                                    + "AND (del_flag = 0 OR del_flag IS NULL)",
                            new org.springframework.jdbc.core.namedparam.MapSqlParameterSource("inst", instId)
                                    .addValue("uidText", uid)
                                    .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), Long.class);
                    if (!ctx.admin() && !starter && (taskCount == null || taskCount == 0)) {
                        throw new IllegalArgumentException("无权查看该流程实例：" + instId);
                    }
                    List<Map<String, Object>> steps = jdbc.query(
                            "SELECT step_name, sort_no, receive_time, deal_time, deal_user FROM fe_wf_inst_step "
                                    + "WHERE inst_id = :inst AND tenant_id = :tenantText AND del_flag = 0 "
                                    + "ORDER BY sort_no ASC, id ASC LIMIT 50",
                            new org.springframework.jdbc.core.namedparam.MapSqlParameterSource("inst", instId)
                                    .addValue("tenantText", ctx.tenantId() == null ? "" : ctx.tenantId()), (rs, i) -> {
                                Map<String, Object> item = new LinkedHashMap<>();
                                item.put("stepName", rs.getString("step_name"));
                                item.put("sortNo", rs.getInt("sort_no"));
                                item.put("receiveTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("receive_time")));
                                item.put("dealTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("deal_time")));
                                item.put("dealUser", rs.getString("deal_user"));
                                return item;
                            });
                    List<Map<String, Object>> opinions = jdbc.query(
                            "SELECT user_name, step_name, content, approval_result, post_time FROM fe_wf_opinion "
                                    + "WHERE inst_id = :inst AND tenant_id = :tenantNum AND COALESCE(del_flag, 0) = 0 "
                                    + "ORDER BY post_time ASC, id ASC LIMIT 100",
                            new org.springframework.jdbc.core.namedparam.MapSqlParameterSource("inst", instId)
                                    .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), (rs, i) -> {
                                Map<String, Object> item = new LinkedHashMap<>();
                                item.put("userName", rs.getString("user_name"));
                                item.put("stepName", rs.getString("step_name"));
                                item.put("content", rs.getString("content"));
                                item.put("approvalResult", resultText(rs.getObject("approval_result")));
                                item.put("postTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("post_time")));
                                return item;
                            });
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("instance", head);
                    out.put("steps", new ArrayList<>(steps));
                    out.put("opinions", new ArrayList<>(opinions));
                    out.put("dataReady", true);
                    out.put("sourceRefs", List.of(OaCapabilitySupport.sourceRef("D3WorkflowInstance",
                            String.valueOf(head.get("instId")), OaCapabilitySupport.objStr(head.get("name")),
                            "/workflow/workflow/task", null)));
                    return out;
                });
    }

    private static String statusText(int status) {
        return switch (status) {
            case 1 -> "申请中";
            case 2 -> "执行中";
            case 3 -> "已办结";
            case 5 -> "退回中";
            default -> "其他(" + status + ")";
        };
    }

    private static Object resultText(Object v) {
        if (v == null) {
            return null;
        }
        int n = ((Number) v).intValue();
        return n == 1 ? "同意" : n == 2 ? "不同意" : String.valueOf(n);
    }
}