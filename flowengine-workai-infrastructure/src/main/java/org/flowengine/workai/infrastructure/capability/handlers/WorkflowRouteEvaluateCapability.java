package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * W3 {@code workflow.route.evaluate} 风险动态路由能力（契约 §2.4，READ/L0）。
 *
 * <p>只做只读查询与确定性规则计算：策略表 {@code fe_wf_auto_approve_policy} 缺失（迁移未执行）
 * 或无记录时降级为内置默认策略，<b>不得因缺表异常中断</b>。输出契约 §2.4 全部字段，
 * 来源引用指向经典审批页 {@code /workflow/workflow/task}。
 */
@Component
public class WorkflowRouteEvaluateCapability implements WaCapabilityHandler {

    public static final String CODE = "workflow.route.evaluate";
    public static final String CLASSIC_TASK_ROUTE = "/workflow/workflow/task";

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"formKey\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"流程表单/定义Key，可空\"},"
            + "\"amount\":{\"type\":\"number\",\"minimum\":0,\"description\":\"单据金额，可空；缺失时金额分按0计且不满足直通\"},"
            + "\"riskScore\":{\"type\":\"number\",\"minimum\":0,\"maximum\":100,\"description\":\"预审风险分0..100，可空默认0\"},"
            + "\"historyRejectRate\":{\"type\":\"number\",\"minimum\":0,\"maximum\":1,\"description\":\"历史驳回率0..1，可空默认0\"},"
            + "\"crossOrg\":{\"type\":\"boolean\",\"description\":\"是否跨组织，默认false\"},"
            + "\"urgent\":{\"type\":\"boolean\",\"description\":\"是否紧急（SLA减半），默认false\"}},"
            + "\"additionalProperties\":false}";

    private final NamedParameterJdbcTemplate jdbc;

    public WorkflowRouteEvaluateCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "workflow.route.evaluate";
    }

    @Override
    public String name() {
        return "风险动态路由评估";
    }

    @Override
    public String description() {
        return "按金额/预审风险分/历史驳回率确定性打分，输出 LOW/MEDIUM/HIGH 审批路径、SLA 与低风险直通资格及拦截原因";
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
        return SCHEMA;
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        OaCapabilitySupport.requireTenant(ctx);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        Map<String, Object> a = args == null ? Map.of() : args;

        String formKey = OaCapabilitySupport.str(a, "formKey", false, 64);
        Double amount = nullableDouble(a, "amount");
        Double riskScore = nullableDouble(a, "riskScore");
        Double historyRejectRate = nullableDouble(a, "historyRejectRate");
        boolean crossOrg = boolArg(a, "crossOrg", false);
        boolean urgent = boolArg(a, "urgent", false);

        LoadedPolicy loaded = loadPolicy(jdbc, tenantNum, formKey);
        WorkflowRiskRoutingEngine.Policy policy = loaded.policy();
        WorkflowRiskRoutingEngine.Result result = WorkflowRiskRoutingEngine.evaluate(
                amount, riskScore, historyRejectRate, crossOrg, urgent, policy);

        List<String> notices = new ArrayList<>();
        if (!loaded.tableAvailable()) {
            notices.add("策略表 fe_wf_auto_approve_policy 不可用（可能未执行 V20270217_01 迁移），"
                    + "已降级为内置默认策略 " + WorkflowRiskRoutingEngine.POLICY_VERSION + "。");
        } else if (!loaded.recordFound()) {
            notices.add("当前租户/表单未配置直通策略，使用内置默认策略 "
                    + WorkflowRiskRoutingEngine.POLICY_VERSION + "。");
        }
        if (amount == null) {
            notices.add("未提供 amount：金额分按 0 计，且不满足自动直通资格（AMOUNT_MISSING）。");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", true);
        out.put("riskLevel", result.getRiskLevel());
        out.put("riskScore", result.getRiskScore());

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("amountScore", result.getAmountScore());
        breakdown.put("riskScore", result.getRiskComponent());
        breakdown.put("historyScore", result.getHistoryComponent());
        out.put("breakdown", breakdown);

        out.put("path", result.getPath());
        out.put("autoApproveEligible", result.isAutoApproveEligible());
        out.put("autoApproveBlockReasons", result.getBlockReasons());
        // 可解释明细（在契约字符串原因码之外补充 code/reason/ruleRef，不改变既有字段类型）
        out.put("blockReasonDetails", result.getBlockReasonDetails());
        out.put("policyVersion", policy.getPolicyVersion());
        if (!notices.isEmpty()) {
            out.put("notice", String.join(" ", notices));
        }
        out.put("sourceRefs", List.of(
                OaCapabilitySupport.sourceRef("route", CODE, "风险动态路由（经典审批页）",
                        CLASSIC_TASK_ROUTE, null),
                OaCapabilitySupport.sourceRef("policy", "fe_wf_auto_approve_policy",
                        "低风险直通策略表", null, "policyVersion")));
        return out;
    }

    // ==================== 策略加载（缺表/无记录容错，供 W3 三个 Handler 复用） ====================

    /** 策略加载结果：policy 永不为 null；tableAvailable=false 表示表缺失/查询异常；recordFound=false 表示无匹配行。 */
    static final class LoadedPolicy {
        private final WorkflowRiskRoutingEngine.Policy policy;
        private final boolean tableAvailable;
        private final boolean recordFound;

        LoadedPolicy(WorkflowRiskRoutingEngine.Policy policy, boolean tableAvailable, boolean recordFound) {
            this.policy = policy;
            this.tableAvailable = tableAvailable;
            this.recordFound = recordFound;
        }

        WorkflowRiskRoutingEngine.Policy policy() {
            return policy;
        }

        boolean tableAvailable() {
            return tableAvailable;
        }

        boolean recordFound() {
            return recordFound;
        }
    }

    /**
     * 只读加载策略：优先精确匹配 form_key，其次租户通配 {@code '*'}；任何数据访问异常
     * （含表不存在）都降级默认策略，不向上抛。
     */
    static LoadedPolicy loadPolicy(NamedParameterJdbcTemplate jdbc, long tenantNum, String formKey) {
        WorkflowRiskRoutingEngine.Policy fallback = WorkflowRiskRoutingEngine.Policy.defaults();
        if (jdbc == null) {
            return new LoadedPolicy(fallback, false, false);
        }
        String key = (formKey == null || formKey.isBlank()) ? "*" : formKey.trim();
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT form_key, enabled, amount_threshold, sampling_rate, rollback_window_hours, policy_version "
                            + "FROM fe_wf_auto_approve_policy "
                            + "WHERE tenant_id = :tenantNum AND form_key IN ('*', :formKey) "
                            + "ORDER BY CASE WHEN form_key = '*' THEN 1 ELSE 0 END, id DESC LIMIT 1",
                    new MapSqlParameterSource("tenantNum", tenantNum).addValue("formKey", key));
            if (rows == null || rows.isEmpty()) {
                return new LoadedPolicy(fallback, true, false);
            }
            Map<String, Object> row = rows.get(0);
            boolean enabled = !Boolean.FALSE.equals(row.get("enabled"));
            double threshold = asDouble(row.get("amount_threshold"),
                    WorkflowRiskRoutingEngine.DEFAULT_AMOUNT_THRESHOLD);
            double sampling = asDouble(row.get("sampling_rate"),
                    WorkflowRiskRoutingEngine.DEFAULT_SAMPLING_RATE);
            int window = asInt(row.get("rollback_window_hours"),
                    WorkflowRiskRoutingEngine.DEFAULT_ROLLBACK_WINDOW_HOURS);
            String version = row.get("policy_version") == null
                    ? WorkflowRiskRoutingEngine.POLICY_VERSION : String.valueOf(row.get("policy_version"));
            WorkflowRiskRoutingEngine.Policy policy = new WorkflowRiskRoutingEngine.Policy(
                    enabled, String.valueOf(row.get("form_key")), threshold, sampling, window, version);
            return new LoadedPolicy(policy, true, true);
        } catch (DataAccessException e) {
            // 表未创建（迁移未执行）/SQL 异常：降级默认策略，保证路由评估可用
            return new LoadedPolicy(fallback, false, false);
        }
    }

    static Double nullableDouble(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            return null;
        }
        if (v instanceof Number num) {
            return num.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " 必须是数字");
        }
    }

    static boolean boolArg(Map<String, Object> args, String key, boolean def) {
        Object v = args == null ? null : args.get(key);
        if (v == null) {
            return def;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) {
            return def;
        }
        return Boolean.parseBoolean(s);
    }

    static double asDouble(Object v, double def) {
        if (v == null) {
            return def;
        }
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static int asInt(Object v, int def) {
        if (v == null) {
            return def;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
