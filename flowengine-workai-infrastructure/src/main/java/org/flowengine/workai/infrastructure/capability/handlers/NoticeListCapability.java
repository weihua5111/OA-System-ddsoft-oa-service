package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class NoticeListCapability implements WaCapabilityHandler {

    private final NamedParameterJdbcTemplate jdbc;

    public NoticeListCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "notice.unread.list";
    }

    @Override
    public String name() {
        return "我的未读通知";
    }

    @Override
    public String description() {
        return "查询当前员工最近的未读站内通知（内容摘要、模块、时间）";
    }

    @Override
    public String category() {
        return "消息";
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
        var rows = jdbc.query("SELECT id, content, module_code, create_time FROM fe_oa_notice "
                        + "WHERE to_user_id = :uid AND (read_flag = '0' OR read_flag IS NULL) "
                        + "AND (del_flag = '0' OR del_flag IS NULL) ORDER BY create_time DESC LIMIT :lim",
                new MapSqlParameterSource("uid", String.valueOf(ctx.userId())).addValue("lim", limit), (rs, i) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("noticeId", String.valueOf(rs.getLong("id")));
                    item.put("content", AiRules.truncate(AiRules.maskSensitive(rs.getString("content")), 200));
                    item.put("module", rs.getString("module_code"));
                    item.put("createTime", WorkflowTodoCapability.fmt(rs.getObject("create_time", LocalDateTime.class)));
                    return item;
                });
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", rows.size());
        out.put("notices", new ArrayList<>(rows));
        return out;
    }
}