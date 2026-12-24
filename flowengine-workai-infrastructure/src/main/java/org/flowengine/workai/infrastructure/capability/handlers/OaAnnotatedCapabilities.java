package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.AiCapability;
import org.flowengine.workai.domain.service.AiCapabilityParam;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** 注解式能力示例：按员工ID查询人员详情，验证 @AiCapability 启动扫描与参数绑定。 */
@Component
public class OaAnnotatedCapabilities {

    private final NamedParameterJdbcTemplate jdbc;

    public OaAnnotatedCapabilities(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @AiCapability(code = "org.user.detail", name = "员工详情", category = "组织", sideEffect = "READ",
            description = "按员工ID查询当前租户内的员工详情（姓名、账号、部门、岗位、手机脱敏、状态）",
            parametersSchema = "{\"type\":\"object\",\"properties\":{\"userId\":{\"type\":\"string\","
                    + "\"description\":\"员工ID\"}},\"required\":[\"userId\"],\"additionalProperties\":false}")
    public Map<String, Object> userDetail(CapabilityContext ctx, @AiCapabilityParam("userId") Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        MapSqlParameterSource p = new MapSqlParameterSource("uid", userId)
                .addValue("t", ctx.tenantId());
        List<Map<String, Object>> rows = jdbc.query("SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, "
                        + "d.dept_name, u.phonenumber, u.status FROM sys_user u "
                        + "LEFT JOIN sys_dept d ON d.dept_id = u.dept_id WHERE u.user_id = :uid "
                        + "AND u.del_flag = '0' AND u.tenant_id = :t LIMIT 1",
                p, (rs, i) -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("userId", String.valueOf(rs.getLong("user_id")));
                    item.put("userName", rs.getString("user_name"));
                    item.put("nickName", rs.getString("nick_name"));
                    Object deptId = rs.getObject("dept_id");
                    item.put("deptId", deptId == null ? null : String.valueOf(deptId));
                    item.put("deptName", rs.getString("dept_name"));
                    item.put("phone", org.flowengine.workai.domain.service.AiRules.maskSensitive(
                            rs.getString("phonenumber")));
                    item.put("status", rs.getString("status"));
                    return item;
                });
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("员工不存在或不属于当前租户：" + userId);
        }
        return rows.get(0);
    }
}