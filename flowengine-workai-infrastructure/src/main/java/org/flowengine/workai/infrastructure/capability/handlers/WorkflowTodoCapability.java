package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
 * 我的待办（workflow.todo.list，READ）。
 *
 * <p><b>R3 口径修复（2026-12-30，用户实测「AI 查询我的待办返回 0 条」）</b>：
 * 旧实现以 {@code fe_wf_task} 为驱动、只认 {@code t.assignee = :uidText} 或「任务表存在且 status IN (0,1) 的桥表行」。
 * 真实库 {@code fe_wf_task.assignee} 全 NULL，且存在 17 条「流程实例已终止(9)但任务表仍残留 status=0/1」的脏数据：
 * admin 经典页真实待办 41 条，旧 SQL 得 58 条（多 17 条已终止实例的残留待办），且 {@code count} 只等于本次 LIMIT 行数。
 *
 * <p>现口径以经典「我的待办」唯一权威 SQL（{@code StepSignUserMapper.selectTodoByUserIdPage / countTodoByUserId}，
 * 即用户页面上看到的列表）为镜像：
 * <ul>
 *   <li>驱动表 {@code fe_wf_step_sign_user s}：{@code s.user_id = :uidText}（varchar，与 user_id 字符串形态一致）、
 *       {@code s.deal_status = 0}、未删除；</li>
 *   <li>LEFT JOIN {@code fe_wf_inst_info i ON i.inst_id = s.inst_id}（JOIN 条件内带租户隔离，保证跨租户实例行
 *       不参与匹配；仍保留经典「实例行缺失不静默吞掉」的兜底）；</li>
 *   <li>过滤 {@code i.status NOT IN (0, 3, 9)}、未冻结({@code hold_up_status=0/NULL})、未删、未注销
 *       ——已撤回/已办结/已终止/冻结的流程不再出现在待办；</li>
 *   <li>同人主办+经办双写按 {@code (inst_id, step_id, user_id)} 用 ROW_NUMBER 去重，保留 id 最小行；</li>
 *   <li>排序 {@code s.create_time DESC, s.id DESC}。</li>
 * </ul>
 *
 * <p>兼容层：另有一条 {@code fe_wf_task.assignee = :uidText AND status IN (0,1)} 的历史任务口径
 * （仅当该任务没有当前用户的桥表行时生效）。真实库 assignee 全 NULL，不产生任何行，只服务合成数据/旧单测。
 *
 * <p>总数与分页：{@code count} = 满足条件的总条数（不受 LIMIT 截断，admin 真实库=41），
 * {@code returned} = 本次返回条数（默认 LIMIT 10）；首页未满 LIMIT 时总数即行数，不再额外 COUNT。
 *
 * <p>租户：{@code s.tenant_id}（varchar）用 {@link WorkflowRuntimeReadStore#varcharTenantPredicate}；
 * {@code fe_wf_inst_info/fe_wf_task.tenant_id}（bigint）用 {@code IN (:tenantNum, 0)}；非法租户/缺失身份
 * fail-closed 不发起任何查询。
 *
 * <p>{@code instId} 直接取桥表行的 {@code s.inst_id}（32 位 hex，与经典页同源）；仅当桥表行无 inst_id 时
 * 回退统一读层 {@link WorkflowRuntimeReadStore#findInstanceByTaskId}；仍无法关联则 null 并诚实 notice。
 * 旧字段 {@code processInstanceId} 语义不变，仍为 {@code fe_wf_task.proc_inst_id}（引擎数字号）。
 */
@Component
public class WorkflowTodoCapability implements WaCapabilityHandler {

    private static final Logger log = LoggerFactory.getLogger(WorkflowTodoCapability.class);

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final NamedParameterJdbcTemplate jdbc;
    private final WorkflowRuntimeReadStore reader;

    public WorkflowTodoCapability(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.reader = new WorkflowRuntimeReadStore(jdbc);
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
        return "查询当前员工在流程中心尚未办理的待办任务列表（与经典页「我的待办」同口径：签批桥未办、流程未结束/未撤回/未冻结）";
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
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        String uidText = ctx == null || ctx.userId() == null ? null : String.valueOf(ctx.userId());
        Map<String, Object> sourceRef = OaCapabilitySupport.sourceRef("query", "workflow.todo.list",
                "我的待办", "/workflow/workflow/task", null);
        if (!WorkflowRuntimeReadStore.tenantUsable(tenantNum) || uidText == null || uidText.isBlank()) {
            // fail-closed：非法租户/身份不发起任何查询，避免 IN(-1,0) 泄漏默认租户数据。
            return OaCapabilitySupport.queryResult("todos", List.of(),
                    "租户上下文或当前员工身份非法，未查询待办（fail-closed，不跨租户、不猜人）。",
                    sourceRef);
        }

        MapSqlParameterSource params = baseParams(uidText, tenantNum).addValue("lim", limit);

        // ① 经典权威口径：签批桥未办 + 实例仍生效 + 同人双写去重（与 StepSignUserMapper.selectTodoByUserIdPage 同构）。
        String classicSql = "SELECT * FROM ( "
                + "  SELECT s.id AS sign_id, s.task_id, s.inst_id, s.step_id, s.create_time AS reach_time, "
                + "         t.task_name, t.proc_inst_id, t.process_instance_id, "
                + "         COALESCE(t.business_type, i.business_type) AS business_type, "
                + "         COALESCE(t.business_key, i.business_key) AS business_key, "
                + "         i.name AS inst_name, i.process_name, i.current_step_name, "
                + "         ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id ASC) AS rn "
                + "  FROM fe_wf_step_sign_user s "
                + "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (:tenantNum, 0) "
                + "  LEFT JOIN fe_wf_task t ON t.task_id = s.task_id AND t.tenant_id IN (:tenantNum, 0) "
                + "  WHERE s.user_id = :uidText AND s.deal_status = 0 AND (s.del_flag = 0 OR s.del_flag IS NULL) "
                + "    AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "    AND (i.inst_id IS NULL OR ( "
                + "         (i.status IS NULL OR i.status NOT IN (0, 3, 9)) "
                + "         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL) "
                + "         AND (i.del_flag = 0 OR i.del_flag IS NULL) "
                + "         AND (i.delete_status = 0 OR i.delete_status IS NULL))) "
                + ") z WHERE z.rn = 1 "
                + "ORDER BY z.reach_time DESC NULLS LAST, z.sign_id DESC LIMIT :lim";
        List<Map<String, Object>> classicRows = jdbc.queryForList(classicSql, params);

        // ② 历史兼容：任务表 assignee = 当前用户且 status IN (0,1)，且该任务无当前用户的桥表行（真实库 0 行）。
        String legacySql = legacyWhere("SELECT t.task_id, t.task_name, t.proc_inst_id, t.process_instance_id, "
                + "t.business_type, t.business_key, t.create_time AS reach_time, "
                + "NULL AS inst_name, NULL AS process_name, NULL AS current_step_name ", tenantNum)
                + " ORDER BY t.create_time DESC LIMIT :lim";
        List<Map<String, Object>> legacyRows = jdbc.queryForList(legacySql, params);

        List<Map<String, Object>> merged = new ArrayList<>(classicRows);
        merged.addAll(legacyRows);
        // 按到达时间倒序（空值排后）；时间统一格式化为可比较字符串，再按 task 去重。
        merged.sort(Comparator.comparing(
                (Map<String, Object> r) -> OaCapabilitySupport.fmtTimestamp(r.get("reach_time")),
                Comparator.nullsLast(Comparator.reverseOrder())));

        Map<String, Map<String, Object>> dedup = new LinkedHashMap<>();
        for (Map<String, Object> row : merged) {
            String taskId = asString(row.get("task_id"));
            String instIdRaw = asString(row.get("inst_id"));
            String key = (taskId == null || taskId.isBlank())
                    ? "inst:" + instIdRaw + "#" + asString(row.get("step_id"))
                    : taskId;
            dedup.putIfAbsent(key, row);
        }
        boolean truncated = dedup.size() >= limit;
        List<Map<String, Object>> page = new ArrayList<>(dedup.values());
        if (page.size() > limit) {
            page = new ArrayList<>(page.subList(0, limit));
        }

        List<Map<String, Object>> todos = new ArrayList<>();
        int unresolvedInst = 0;
        for (Map<String, Object> row : page) {
            String taskId = asString(row.get("task_id"));
            String procInstId = asString(row.get("proc_inst_id"));
            String processInstanceId = asString(row.get("process_instance_id"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("taskId", taskId);
            item.put("taskName", firstNonBlank(asString(row.get("task_name")),
                    asString(row.get("inst_name")), asString(row.get("current_step_name"))));
            // 保留旧字段语义：引擎侧数字号 fe_wf_task.proc_inst_id（不等同 hex instId）。
            item.put("processInstanceId", procInstId);
            item.put("businessType", asString(row.get("business_type")));
            item.put("businessKey", asString(row.get("business_key")));
            // PG 驱动可能返回 java.sql.Timestamp，统一走支持类的时间格式化（兼容 LocalDateTime）。
            item.put("createTime", OaCapabilitySupport.fmtTimestamp(row.get("reach_time")));
            item.put("processName", asString(row.get("process_name")));
            item.put("currentStepName", asString(row.get("current_step_name")));

            // instId：优先取桥表行自带的 hex inst_id（与经典页同源，零额外查询）；
            // 桥表行缺 inst_id 时再回退统一读层（指针 → 桥 → 候选数字号）；查无一律 null，不编造。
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
                    log.debug("[WorkflowTodoCapability] 任务 {} 关联实例解析失败，instId 置 null: {}",
                            taskId, e.getMessage());
                }
            }
            item.put("instId", instId);
            if (instId == null || instId.isBlank()) {
                unresolvedInst++;
            }
            todos.add(item);
        }

        // 总数：未满 LIMIT 时总数即行数；满页时才 COUNT（经典口径 + 历史 assignee 口径），保证 count 是业务总数而非本页条数。
        long total = todos.size();
        if (truncated) {
            total = countClassic(tenantNum, uidText) + countLegacy(tenantNum, uidText);
        }

        Map<String, Object> out = OaCapabilitySupport.queryResult("todos", todos, "暂无待办任务", sourceRef);
        out.put("count", Math.toIntExact(total));
        out.put("returned", todos.size());
        if (!todos.isEmpty() && unresolvedInst > 0) {
            // 非空但部分行无法关联实例：诚实标注，避免调用方把 null instId 当可调用值。
            out.put("notice", "当前 " + todos.size() + " 条待办中有 " + unresolvedInst
                    + " 条未能经 fe_wf_inst_info.taskid 指针或 fe_wf_step_sign_user 桥表关联到流程实例"
                    + "（instId=null）；其 taskId 仍可用于 workflow.task.brief，但不能直接调用 "
                    + "workflow.inst.detail，请在经典流程页面核对。");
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

    /** 历史 assignee 兼容口径（仅真实库 assignee 非空且无桥表行时命中；真库 0 行）。 */
    private String legacyWhere(String selectHead, long tenantNum) {
        return selectHead
                + "FROM fe_wf_task t "
                + "WHERE t.status IN (0, 1) "
                + "AND (t.del_flag = 0 OR t.del_flag IS NULL) "
                + "AND t.tenant_id IN (:tenantNum, 0) "
                + "AND t.assignee = :uidText "
                + "AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s "
                + "  WHERE s.task_id = t.task_id AND s.user_id = :uidText "
                + "    AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "    AND COALESCE(s.del_flag, 0) = 0) ";
    }

    private long countClassic(long tenantNum, String uidText) {
        String sql = "SELECT count(*) FROM ( "
                + "  SELECT 1 FROM fe_wf_step_sign_user s "
                + "  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (:tenantNum, 0) "
                + "  WHERE s.user_id = :uidText AND s.deal_status = 0 AND (s.del_flag = 0 OR s.del_flag IS NULL) "
                + "    AND " + WorkflowRuntimeReadStore.varcharTenantPredicate("s.tenant_id", tenantNum) + " "
                + "    AND (i.inst_id IS NULL OR ( "
                + "         (i.status IS NULL OR i.status NOT IN (0, 3, 9)) "
                + "         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL) "
                + "         AND (i.del_flag = 0 OR i.del_flag IS NULL) "
                + "         AND (i.delete_status = 0 OR i.delete_status IS NULL))) "
                + "  GROUP BY s.inst_id, s.step_id, s.user_id "
                + ") z";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, baseParams(uidText, tenantNum));
        return scalarCount(rows);
    }

    private long countLegacy(long tenantNum, String uidText) {
        String sql = legacyWhere("SELECT count(*) AS cnt ", tenantNum);
        return scalarCount(jdbc.queryForList(sql, baseParams(uidText, tenantNum)));
    }

    /** COUNT 行（单列，列名由数据库生成）→ long；统一走 queryForList，便于 SQL 路由式单测与驱动兼容。 */
    static long scalarCount(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return 0L;
        }
        Object v = rows.get(0).values().iterator().next();
        if (v instanceof Number n) {
            return n.longValue();
        }
        return v == null ? 0L : Long.parseLong(String.valueOf(v));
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

    /** 供同包 NoticeListCapability 等复用的时间格式化（入参为 LocalDateTime）。 */
    static String fmt(LocalDateTime t) {
        return t == null ? null : FMT.format(t);
    }

    static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}