package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class WorkflowDoneCapability implements WaCapabilityHandler {

    private final NamedParameterJdbcTemplate jdbc;

    public WorkflowDoneCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "workflow.done.list";
    }

    @Override
    public String name() {
        return "我的已办";
    }

    @Override
    public String description() {
        return "查询当前员工最近已处理的流程任务（已完成/已驳回）";
    }

    @Override
    public String category() {
        return "流程";
    }

    @Override
    public String sideEffect() {
        return "READ";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{\"limit\":{\"type\":\"integer\",\"description\":\"最多返回条数，默认10，最大30\",\"minimum\":1,\"maximum\":30}},\"additionalProperties\":false}";
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        int limit = WorkflowTodoCapability.intArg(args, "limit", 10, 1, 30);
        var rows = jdbc.query("SELECT task_id, task_name, proc_inst_id, status, end_time FROM fe_wf_task "
                        + "WHERE assignee = :uid AND tenant_id = :tenantNum AND status IN (2, 3) "
                        + "AND (del_flag = 0 OR del_flag IS NULL) "
                        + "ORDER BY end_time DESC NULLS LAST, create_time DESC LIMIT :lim",
                new MapSqlParameterSource("uid", String.valueOf(ctx.userId())).addValue("lim", limit)
                        .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), (rs, i) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("taskId", rs.getString("task_id"));
                    item.put("taskName", rs.getString("task_name"));
                    item.put("processInstanceId", rs.getString("proc_inst_id"));
                    item.put("status", rs.getInt("status") == 2 ? "已完成" : "已驳回");
                    item.put("endTime", WorkflowTodoCapability.fmt(rs.getObject("end_time", LocalDateTime.class)));
                    return item;
                });
        return OaCapabilitySupport.queryResult("items", rows, "暂无已办任务",
                OaCapabilitySupport.sourceRef("query", "workflow.done.list",
                        "我的已办", "/workflow/workflow/task", null));
    }
}