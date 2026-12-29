package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * W3 {@code workflow.autoapprove.rollback} 直通回滚能力（契约 §2.6，WRITE/L2，agent_allowed=false）。
 *
 * <p>诚实口径（契约 §0-3 / §2.6）：现有审批领域服务（{@code TaskApplicationService} /
 * {@code OaActionGateway}）只提供在途任务的撤回/驳回，<b>没有“撤销已办结自动审批任务”的能力</b>，
 * 因此本 Handler 不伪造撤销：校验通过后把记录标记为 {@code ROLLED_BACK_RECORDED}（T-07 起 DB 与
 * API 字面量统一；旧 {@code ROLLED_BACK} 仍兼容识别为已回滚）并写回滚原因，
 * 输出 {@code rolledBack=false, status=ROLLED_BACK_RECORDED}，附经典审批页
 * {@code fallbackRoute=/workflow/workflow/task} 供人工复核。
 *
 * <p>租户隔离：记录查询与更新均带 {@code tenant_id}；窗口默认 24h（可被策略表覆盖）。
 */
@Component
public class WorkflowAutoApproveRollbackCapability implements WaCapabilityHandler {

    public static final String CODE = "workflow.autoapprove.rollback";
    public static final String STATUS_ROLLED_BACK_RECORDED = "ROLLED_BACK_RECORDED";
    public static final String FALLBACK_ROUTE = WorkflowRouteEvaluateCapability.CLASSIC_TASK_ROUTE;

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"recordId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"直通记录ID（必填）\"},"
            + "\"reason\":{\"type\":\"string\",\"maxLength\":200,\"description\":\"回滚原因（必填，≤200字）\"}},"
            + "\"required\":[\"recordId\",\"reason\"],\"additionalProperties\":false}";

    private final NamedParameterJdbcTemplate jdbc;

    public WorkflowAutoApproveRollbackCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String code() {
        return "workflow.autoapprove.rollback";
    }

    @Override
    public String name() {
        return "低风险直通回滚登记";
    }

    @Override
    public String description() {
        return "校验直通记录租户/状态/回滚窗口后登记 ROLLED_BACK_RECORDED；无真实撤销领域能力时返回同名字面量并提示经典页人工复核";
    }

    @Override
    public String category() {
        return "流程";
    }

    @Override
    public String sideEffect() {
        return "WRITE";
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

        String recordId = OaCapabilitySupport.str(a, "recordId", true, 64);
        String reason = OaCapabilitySupport.str(a, "reason", true, 200);

        Map<String, Object> record = loadRecord(tenantNum, recordId);
        if (record == null) {
            return blocked(recordId, "", false, List.of("RECORD_NOT_FOUND"),
                    "直通记录不存在或不属于当前租户：" + recordId);
        }
        String taskId = str(record.get("task_id"));
        if (taskId == null) {
            taskId = "";
        }
        String status = str(record.get("status"));

        if (WorkflowAutoApproveCapability.isRolledBackStatus(status)) {
            // 幂等：新字面量 ROLLED_BACK_RECORDED 与旧版 ROLLED_BACK 均视为已登记回滚，拒绝重复写入。
            return blocked(recordId, taskId, true, List.of("RECORD_STATUS_INVALID"),
                    "该直通记录已回滚（" + status + "），请勿重复操作。");
        }
        if (!WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED.equals(status)) {
            return blocked(recordId, taskId, true, List.of("RECORD_STATUS_INVALID"),
                    "记录当前状态为 " + status + "，仅 AUTO_APPROVED 状态允许回滚登记。");
        }

        // 回滚窗口：策略（按记录 form_key 精确/通配）优先，缺省 24h
        String formKey = str(record.get("form_key"));
        WorkflowRouteEvaluateCapability.LoadedPolicy loaded =
                WorkflowRouteEvaluateCapability.loadPolicy(jdbc, tenantNum, formKey);
        int windowHours = loaded.policy().getRollbackWindowHours();
        LocalDateTime createdAt = toLocalDateTime(record.get("create_time"));
        if (createdAt != null && createdAt.plusHours(windowHours).isBefore(LocalDateTime.now())) {
            return blocked(recordId, taskId, true, List.of("ROLLBACK_WINDOW_EXPIRED"),
                    "已超过回滚窗口 " + windowHours + " 小时（记录创建于 " + createdAt + "），"
                            + "请在经典审批页按制度人工处理。");
        }

        // 条件更新，防止并发重复回滚；reason 列 varchar(500)，拼接后截断
        int updated = jdbc.update(
                "UPDATE fe_wf_auto_approve_record "
                        + "SET status = :rolledBackStatus, "
                        + "reason = LEFT(COALESCE(reason, '') || :suffix, 500), "
                        + "update_time = CURRENT_TIMESTAMP "
                        + "WHERE record_id = :recordId AND tenant_id = :tenantNum AND status = :autoStatus",
                new MapSqlParameterSource()
                        .addValue("rolledBackStatus", STATUS_ROLLED_BACK_RECORDED)
                        .addValue("suffix", " | ROLLBACK[" + reason + "]")
                        .addValue("recordId", recordId)
                        .addValue("tenantNum", tenantNum)
                        .addValue("autoStatus", WorkflowAutoApproveCapability.STATUS_AUTO_APPROVED));
        if (updated == 0) {
            Map<String, Object> latest = loadRecord(tenantNum, recordId);
            String latestStatus = latest == null ? "UNKNOWN" : str(latest.get("status"));
            return blocked(recordId, taskId, true, List.of("RECORD_STATUS_INVALID"),
                    "并发更新失败：记录状态已变为 " + latestStatus + "，请刷新后重试。");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", true);
        out.put("rolledBack", false);
        out.put("status", STATUS_ROLLED_BACK_RECORDED);
        out.put("recordId", recordId);
        out.put("taskId", taskId);
        out.put("blockReasons", List.of());
        out.put("notice", "已登记直通回滚（记录表状态 ROLLED_BACK_RECORDED，回滚原因已落库；旧版 ROLLED_BACK 字面量兼容识别）。"
                + "现有审批领域服务无法撤销已办结的自动审批任务，本次未伪造撤销结果；"
                + "请在经典审批页人工复核该任务及后续流程，并按制度处理。");
        out.put("fallbackRoute", FALLBACK_ROUTE);
        out.put("sourceRefs", List.of(
                OaCapabilitySupport.sourceRef("route", CODE, "直通回滚人工复核（经典审批页）",
                        FALLBACK_ROUTE, null),
                OaCapabilitySupport.sourceRef("table", "fe_wf_auto_approve_record",
                        "直通记录台账", null, "recordId")));
        return out;
    }

    private Map<String, Object> blocked(String recordId, String taskId, boolean dataReady,
                                        List<String> reasons, String notice) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", dataReady);
        out.put("rolledBack", false);
        out.put("status", "BLOCKED");
        out.put("recordId", recordId);
        out.put("taskId", taskId == null ? "" : taskId);
        out.put("blockReasons", reasons);
        out.put("notice", notice);
        out.put("fallbackRoute", FALLBACK_ROUTE);
        out.put("sourceRefs", List.of(
                OaCapabilitySupport.sourceRef("route", CODE, "直通回滚人工复核（经典审批页）",
                        FALLBACK_ROUTE, null)));
        return out;
    }

    private Map<String, Object> loadRecord(long tenantNum, String recordId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT record_id, tenant_id, task_id, instance_id, form_key, status, decision, "
                        + "policy_version, reason, create_time, update_time "
                        + "FROM fe_wf_auto_approve_record WHERE record_id = :recordId AND tenant_id = :tenantNum",
                new MapSqlParameterSource("recordId", recordId).addValue("tenantNum", tenantNum));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static LocalDateTime toLocalDateTime(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (v instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (v instanceof java.util.Date d) {
            return new Timestamp(d.getTime()).toLocalDateTime();
        }
        try {
            return LocalDateTime.parse(String.valueOf(v).replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
