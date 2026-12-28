package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class WorkflowTodoCapability implements WaCapabilityHandler {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NamedParameterJdbcTemplate jdbc;

    public WorkflowTodoCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "workflow.todo.list";
    }

    @Override
    public String name() {
        return "我的待办";
    }

    @Override
    public String description() {
        return "查询当前员工在流程中心尚未办理的待办任务列表（任务名、流程实例、业务类型、到达时间）";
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
        int limit = intArg(args, "limit", 10, 1, 30);
        var rows = jdbc.query("SELECT task_id, task_name, proc_inst_id, business_type, business_key, create_time "
                        + "FROM fe_wf_task WHERE assignee = :uid AND tenant_id = :tenantNum AND status IN (0, 1) "
                        + "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT :lim",
                new MapSqlParameterSource("uid", String.valueOf(ctx.userId())).addValue("lim", limit)
                        .addValue("tenantNum", OaCapabilitySupport.tenantIdNumeric(ctx)), (rs, i) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("taskId", rs.getString("task_id"));
                    item.put("taskName", rs.getString("task_name"));
                    item.put("processInstanceId", rs.getString("proc_inst_id"));
                    item.put("businessType", rs.getString("business_type"));
                    item.put("businessKey", rs.getString("business_key"));
                    item.put("createTime", fmt(rs.getObject("create_time", LocalDateTime.class)));
                    return item;
                });
        return OaCapabilitySupport.queryResult("todos", rows, "暂无待办任务",
                OaCapabilitySupport.sourceRef("query", "workflow.todo.list",
                        "我的待办", "/workflow/workflow/task", null));
    }

    static int intArg(Map<String, Object> args, String key, int def, int min, int max) {
        Object v = args == null ? null : args.get(key);
        int n = def;
        if (v instanceof Number num) {
            n = num.intValue();
        } else if (v != null && String.valueOf(v).matches("-?\\d+")) {
            n = Integer.parseInt(String.valueOf(v));
        }
        return Math.max(min, Math.min(max, n));
    }

    static String fmt(LocalDateTime t) {
        return t == null ? null : FMT.format(t);
    }
}