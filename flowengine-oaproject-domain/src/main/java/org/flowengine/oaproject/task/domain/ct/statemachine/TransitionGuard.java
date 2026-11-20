package org.flowengine.oaproject.task.domain.ct.statemachine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * 20261116-chenweihua：转换守卫（ct 重构 T0-04）
 *
 * <p>guard_json 契约：{"roles":["OWNER","PM"],"requiredFields":["description"],
 * "acceptanceRequired":true,"progressReviewedRequired":true,"remark":"..."}。
 * 缺省守卫=放行（转换存在即合法）；守卫解析失败=拒绝（fail-closed，配置错误不放行）。
 */
public final class TransitionGuard {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TransitionGuard() {
    }

    /**
     * 评估守卫，返回拒绝原因列表（空=通过）。
     */
    public static List<String> evaluate(String guardJson, GuardContext ctx) {
        List<String> violations = new ArrayList<>();
        if (guardJson == null || guardJson.isBlank()) {
            return violations;
        }
        JsonNode guard;
        try {
            guard = MAPPER.readTree(guardJson);
        } catch (Exception e) {
            violations.add("守卫配置解析失败，禁止流转");
            return violations;
        }
        JsonNode roles = guard.get("roles");
        if (roles != null && roles.isArray() && !roles.isEmpty()) {
            boolean hit = false;
            for (JsonNode r : roles) {
                if (ctx.operatorRoles() != null && ctx.operatorRoles().contains(r.asText())) {
                    hit = true;
                    break;
                }
            }
            if (!hit) {
                violations.add("当前角色无权执行此流转");
            }
        }
        JsonNode required = guard.get("requiredFields");
        if (required != null && required.isArray()) {
            for (JsonNode f : required) {
                Object v = ctx.fieldValues() == null ? null : ctx.fieldValues().get(f.asText());
                if (v == null || (v instanceof String s && s.isBlank())) {
                    violations.add("必填字段未完成: " + f.asText());
                }
            }
        }
        if (guard.path("acceptanceRequired").asBoolean(false) && !ctx.acceptancePassed()) {
            violations.add("验收未通过，不能完成");
        }
        if (guard.path("progressReviewedRequired").asBoolean(false) && !ctx.progressReviewed()) {
            violations.add("参与人进展未全部评价，不能结项");
        }
        return violations;
    }
}