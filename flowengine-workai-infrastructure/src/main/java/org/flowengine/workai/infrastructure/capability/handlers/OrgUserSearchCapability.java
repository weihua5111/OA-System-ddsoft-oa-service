package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrgUserSearchCapability implements WaCapabilityHandler {

    private final NamedParameterJdbcTemplate jdbc;

    public OrgUserSearchCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "org.user.search";
    }

    @Override
    public String name() {
        return "查询员工";
    }

    @Override
    public String description() {
        return "按姓名、账号或手机号在通讯录中查找员工（返回用户ID、姓名、部门与脱敏手机号）";
    }

    @Override
    public String category() {
        return "组织";
    }

    @Override
    public String sideEffect() {
        return "READ";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{\"keyword\":{\"type\":\"string\",\"description\":\"姓名/账号/手机号关键词\"}},"
                + "\"required\":[\"keyword\"],\"additionalProperties\":false}";
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        String keyword = String.valueOf(args.getOrDefault("keyword", "")).trim();
        if (keyword.isEmpty()) {
            throw new IllegalArgumentException("keyword 不能为空");
        }
        List<Map<String, Object>> users = jdbc.query(
                "SELECT user_id, user_name, nick_name, dept_id, phonenumber FROM sys_user "
                        + "WHERE del_flag = '0' AND tenant_id = :t AND (nick_name ILIKE :kw OR user_name ILIKE :kw "
                        + "OR phonenumber ILIKE :kw) ORDER BY user_id ASC LIMIT 10",
                new MapSqlParameterSource("t", ctx.tenantId()).addValue("kw", "%" + keyword + "%"), (rs, i) -> {
                    Map<String, Object> u = new LinkedHashMap<>();
                    u.put("userId", String.valueOf(rs.getLong("user_id")));
                    u.put("userName", rs.getString("user_name"));
                    u.put("nickName", rs.getString("nick_name"));
                    u.put("deptId", rs.getObject("dept_id") == null ? null : String.valueOf(rs.getLong("dept_id")));
                    u.put("phone", AiRules.maskSensitive(rs.getString("phonenumber")));
                    return u;
                });
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", users.size());
        out.put("users", new ArrayList<>(users));
        return out;
    }
}