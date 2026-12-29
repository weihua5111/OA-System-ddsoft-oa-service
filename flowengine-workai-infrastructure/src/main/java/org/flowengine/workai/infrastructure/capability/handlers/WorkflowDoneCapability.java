package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 我的已办（workflow.done.list，READ）。
 *
 * <p><b>R3 口径修复（2026-12-30，与 {@link WorkflowTodoCapability} 同批）</b>：
 * 旧 SQL 是 {@code fe_wf_task.status IN (2,3) AND EXISTS(任意桥表行)}：
 * <ul>
 *   <li>把「桥表行存在但本人尚未办理（deal_status=0）」的任务也当已办（真实库 test 账号经典已办 0 条、旧 SQL 1 条）；</li>
 *   <li>漏掉经典「我已办理」的另一半——本人发起但从未在签批表留已办行的流程
 *       （admin 经典 68 条 = 已办理 13 + 本人发起 55，旧 SQL 只有 13 条）；</li>
 *   <li>{@code status} 文案按任务状态硬编码「已同意/已驳回」，不是流程实例真实状态。</li>
 * </ul>
 *
 * <p>现口径镜像经典「我已办理」唯一权威 SQL（{@code StepSignUserMapper.selectDoneByUserId / countDoneByUserId}）：
 * <ol>
 *   <li><b>已办理</b>：{@code fe_wf_step_sign_user.deal_status = 1}、未删除、
 *       {@code (inst 缺失 OR delete_status=0)}，按 {@code (inst_id, step_id, user_id)} 取 id 最大行去重，
 *       排序时间 = {@code COALESCE(deal_time, create_time)}；</li>
 *   <li><b>本人发起</b>：{@code fe_wf_inst_info.starter = :uidText}、未注销、且该实例本人没有任何已办签批行，
 *       排序时间 = {@code inst_info.create_time}；</li>
 *   <li>两段 UNION ALL，按排序时间倒序取前 LIMIT 条；{@code count} = 两段总条数（不受 LIMIT 截断），
 *       {@code returned} = 本次返回条数。</li>
 * </ol>
 *
 * <p>租户：桥表 {@code s.tenant_id}（varchar）用 {@link WorkflowRuntimeReadStore#varcharTenantPredicate}，
 * 实例表 {@code i.tenant_id}（bigint）用 {@code IN (:tenantNum, 0)}；非法租户/缺失身份 fail-closed。
 *
 * <p>兼容层：{@code fe_wf_task.assignee = :uidText AND status IN (2,3)} 且无本人桥表行的历史任务口径
 * （真实库 assignee 全 NULL → 0 行；仅服务合成数据/旧单测/真库 IT）。
 *
 * <p>{@code instId} 直接取桥表/实例行的 hex {@code inst_id}（与经典页同源），仅历史兼容行才回退统一读层解析。
 * 旧字段 {@code processInstanceId} 保留引擎数字号语义。{@code status} 改为流程实例真实状态的中文文案
 * （见 {@link OaCapabilitySupport#workflowStatusText}）；额外输出 {@code source}（DEALT/INITIATED/LEGACY_ASSIGNEE）便于解释。
 */
@Component
public class WorkflowDoneCapability implements WaCapabilityHandler {

    private static final Logger log = LoggerFactory.getLogger(WorkflowDoneCapability.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final WorkflowRuntimeReadStore reader;

    public WorkflowDoneCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.reader = new WorkflowRuntimeReadStore(jdbc);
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
        return "查询当前员工已办理的审批及本人发起的流程列表（与经典页「我已办理」同口径：已办签批行 + 本人发起无已办行的流程）";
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
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        String uidText = ctx == null || ctx.userId() == null ? null : String.valueOf(ctx.userId());
        Map<String, Object> sourceRef = OaCapabilitySupport.sourceRef("query", "workflow.done.list",
                "我的已办", "/workflow/workflow/task", null);
        if (!WorkflowRuntimeReadStore.tenantUsable(tenantNum) || uidText == null || uidText.isBlank()) {
            return OaCapabilitySupport.queryResult("items", List.of(),
                    "租户上下文或当前员工身份非法，未查询已办（fail-closed，不跨租户、不猜人）。",
                    sourceRef);
        }

        MapSqlParameterSource params = baseParams(uidText, tenantNum).addValue("lim", limit);

        // ① 经典权威口径：已办理 ∪ 本人发起（无已办行）。
        String classicSql = "SELECT * FROM ( "
                + "  SELECT u.inst_id, u.step_id, u.user_id, u.task_id, u.source_kind, u.sort_time, u.sign_id, "
                + "         u.inst_name, u.process_name, u.inst_status, u.inst_taskid, "
                + "         u.task_name, u.proc_inst_id, u.business_type, u.business_key "
                + "  FROM ( "
                + "    SELECT s.inst_id, s.step_id, s.user_id, s.task_id, 'DEALT' AS source_kind, "
                + "           COALESCE(s.deal_time, s.create_time) AS sort_time, s.id AS sign_id, "
                + "           i.name AS inst_name, i.process_name, i.status AS inst_status, i.taskid AS inst_taskid, "
                + "           t.task_name, t.proc_inst_id, "
                + "           COALESCE(t.business_type, i.business_type) AS business_type, "
                + "           COALESCE(t.business_key, i.business_key) AS business_key, "
                + "           ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id DESC) AS rn "
                + "    FROM fe_wf_step_sign_user s "
                + "    LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (:tenantNum, 0) "
                + "    LEFT JOIN fe_wf_task t ON t.task_id = s.task_id AND t.tenant_id IN (:tenantNum, 0) "
                + "    WHERE s.user_id = :uidText AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL) "
                + "      AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "      AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL)) "
                + "  ) u WHERE u.rn = 1 "
                + "  UNION ALL "
                + "  SELECT i.inst_id, i.current_step_id AS step_id, i.starter AS user_id, i.taskid AS task_id, "
                + "         'INITIATED' AS source_kind, i.create_time AS sort_time, i.id AS sign_id, "
                + "         i.name AS inst_name, i.process_name, i.status AS inst_status, i.taskid AS inst_taskid, "
                + "         t2.task_name, t2.proc_inst_id, "
                + "         COALESCE(t2.business_type, i.business_type) AS business_type, "
                + "         COALESCE(t2.business_key, i.business_key) AS business_key "
                + "  FROM fe_wf_inst_info i "
                + "  LEFT JOIN fe_wf_task t2 ON t2.task_id = i.taskid AND t2.tenant_id IN (:tenantNum, 0) "
                + "  WHERE i.starter = :uidText AND i.tenant_id IN (:tenantNum, 0) "
                + "    AND (i.delete_status = 0 OR i.delete_status IS NULL) "
                + "    AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s2 "
                + "                    WHERE s2.inst_id = i.inst_id AND s2.user_id = :uidText "
                + "                      AND s2.deal_status = 1 AND (s2.del_flag = 0 OR s2.del_flag IS NULL)) "
                + ") t ORDER BY t.sort_time DESC NULLS LAST, t.sign_id DESC LIMIT :lim";
        List<Map<String, Object>> classicRows = jdbc.queryForList(classicSql, params);

        // ② 历史兼容：任务表 assignee = 当前用户且 status IN (2,3)、无本人桥表行（真实库 0 行）。
        String legacySql = legacyWhere("SELECT t.task_id, t.task_name, t.proc_inst_id, t.process_instance_id, "
                + "t.status AS task_status, t.business_type, t.business_key, t.end_time AS sort_time ", tenantNum)
                + " ORDER BY t.end_time DESC LIMIT :lim";
        List<Map<String, Object>> legacyRows = jdbc.queryForList(legacySql, params);

        List<Map<String, Object>> merged = new ArrayList<>(classicRows);
        merged.addAll(legacyRows);
        merged.sort(Comparator.comparing(
                (Map<String, Object> r) -> OaCapabilitySupport.fmtTimestamp(r.get("sort_time")),
                Comparator.nullsLast(Comparator.reverseOrder())));

        Map<String, Map<String, Object>> dedup = new LinkedHashMap<>();
        for (Map<String, Object> row : merged) {
            String taskId = asString(row.get("task_id"));
            String instId = asString(row.get("inst_id"));
            String key = (taskId == null || taskId.isBlank()) ? "inst:" + instId : taskId;
            dedup.putIfAbsent(key, row);
        }
        boolean truncated = dedup.size() >= limit;
        List<Map<String, Object>> page = new ArrayList<>(dedup.values());
        if (page.size() > limit) {
            page = new ArrayList<>(page.subList(0, limit));
        }

        List<Map<String, Object>> items = new ArrayList<>();
        int unresolvedInst = 0;
        for (Map<String, Object> row : page) {
            boolean legacy = row.containsKey("task_status");
            String taskId = firstNonBlank(asString(row.get("task_id")), asString(row.get("inst_taskid")));
            String procInstId = asString(row.get("proc_inst_id"));
            String processInstanceId = asString(row.get("process_instance_id"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("taskId", taskId);
            item.put("taskName", firstNonBlank(asString(row.get("task_name")),
                    asString(row.get("inst_name")), asString(row.get("process_name"))));
            item.put("processInstanceId", procInstId);
            if (legacy) {
                item.put("status", legacyStatusText(asInt(row.get("task_status"))));
                item.put("source", "LEGACY_ASSIGNEE");
            } else {
                item.put("status", OaCapabilitySupport.workflowStatusText(asInt(row.get("inst_status"))));
                item.put("source", asString(row.get("source_kind")));
            }
            item.put("businessType", asString(row.get("business_type")));
            item.put("businessKey", asString(row.get("business_key")));
            item.put("endTime", OaCapabilitySupport.fmtTimestamp(row.get("sort_time")));

            String instId = asString(row.get("inst_id"));
            if (instId == null || instId.isBlank()) {
                instId = null;
                try {
                    WorkflowRuntimeReadStore.RuntimeInstance inst =
                            reader.findInstanceByTaskId(tenantNum, taskId, procInstId, processInstanceId);
                    if (inst != null) {
                        instId = inst.instId();
                    }
                } catch (Exception e) {
                    log.debug("[WorkflowDoneCapability] 任务 {} 关联实例解析失败，instId 置 null: {}",
                            taskId, e.getMessage());
                }
            }
            item.put("instId", instId);
            if (instId == null || instId.isBlank()) {
                unresolvedInst++;
            }
            items.add(item);
        }

        long total = items.size();
        if (truncated) {
            total = countClassicDealt(tenantNum, uidText) + countClassicStarterOnly(tenantNum, uidText)
                    + countLegacy(tenantNum, uidText);
        }

        Map<String, Object> out = OaCapabilitySupport.queryResult("items", items, "暂无已办任务", sourceRef);
        out.put("count", Math.toIntExact(total));
        out.put("returned", items.size());
        if (!items.isEmpty() && unresolvedInst > 0) {
            out.put("notice", "当前 " + items.size() + " 条已办中有 " + unresolvedInst
                    + " 条未能关联到流程实例（instId=null）；taskId 仍可用于 workflow.task.brief。");
        }
        return out;
    }

    private MapSqlParameterSource baseParams(String uidText, long tenantNum) {
        return new MapSqlParameterSource()
                .addValue("uidText", uidText)
                .addValue("tenantNum", tenantNum)
                .addValue("tenantText", Long.toString(tenantNum))
                .addValue("tenantPadded", String.format("%06d", tenantNum));
    }

    /** 历史 assignee 兼容口径（真库 assignee 全 NULL → 0 行）。 */
    private String legacyWhere(String selectHead, long tenantNum) {
        return selectHead
                + "FROM fe_wf_task t "
                + "WHERE t.status IN (2, 3) "
                + "AND (t.del_flag = 0 OR t.del_flag IS NULL) "
                + "AND t.tenant_id IN (:tenantNum, 0) "
                + "AND t.assignee = :uidText "
                + "AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s "
                + "  WHERE s.task_id = t.task_id AND s.user_id = :uidText "
                + "    AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "    AND COALESCE(s.del_flag, 0) = 0) ";
    }

    private long countClassicDealt(long tenantNum, String uidText) {
        String sql = "SELECT count(*) FROM ( "
                + "  SELECT 1 FROM fe_wf_step_sign_user s "
                + "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (:tenantNum, 0) "
                + "  WHERE s.user_id = :uidText AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL) "
                + "    AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "    AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL)) "
                + "  GROUP BY s.inst_id, s.step_id, s.user_id "
                + ") z";
        return WorkflowTodoCapability.scalarCount(jdbc.queryForList(sql, baseParams(uidText, tenantNum)));
    }

    private long countClassicStarterOnly(long tenantNum, String uidText) {
        String sql = "SELECT count(*) FROM fe_wf_inst_info i "
                + "WHERE i.starter = :uidText AND i.tenant_id IN (:tenantNum, 0) "
                + "  AND (i.delete_status = 0 OR i.delete_status IS NULL) "
                + "  AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s2 "
                + "                  WHERE s2.inst_id = i.inst_id AND s2.user_id = :uidText "
                + "                    AND s2.deal_status = 1 AND (s2.del_flag = 0 OR s2.del_flag IS NULL))";
        return WorkflowTodoCapability.scalarCount(jdbc.queryForList(sql, baseParams(uidText, tenantNum)));
    }

    private long countLegacy(long tenantNum, String uidText) {
        String sql = legacyWhere("SELECT count(*) AS cnt ", tenantNum);
        return WorkflowTodoCapability.scalarCount(jdbc.queryForList(sql, baseParams(uidText, tenantNum)));
    }

    private static String legacyStatusText(Integer taskStatus) {
        if (taskStatus == null) {
            return "已处理";
        }
        return switch (taskStatus) {
            case 2 -> "已同意";
            case 3 -> "已驳回";
            default -> "已处理";
        };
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

    private static String firstNonBlank(String... values) {
        return WorkflowTodoCapability.firstNonBlank(values);
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}