package org.flowengine.workai.infrastructure.capability.handlers;

import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 流程运行时统一只读层（T-02，2026-12-29 真实库核验后建立）。
 *
 * <p><b>为什么需要本类</b>：上一轮 AI 原生能力直接查新表 {@code fe_wf_process_instance}
 * （实测 0 行），而运行时真实写入的是旧 OA 流程表，导致 prefill/precheck/brief/post 全部读空、
 * 只能诚实降级。本类是 capability/handlers 包内<b>唯一</b>的流程实例/任务/变量/定义读源，
 * 其它能力禁止再散写 {@code FROM fe_wf_process_instance}。
 *
 * <p><b>只读调查结论</b>（证据：{@code evidence/.WORKFLOW-AI-NATIVE-ADVANCED/A_01..A_14_*.log}，
 * 全部为 SELECT，未写任何业务表）：
 * <ol>
 *   <li>真实表与行数：{@code fe_wf_inst_info}=54、{@code fe_wf_task}=75、
 *       {@code fe_wf_inst_step}=69、{@code fe_wf_step_sign_user}=121、
 *       {@code fe_wf_submit_snapshot}=19；{@code fe_wf_process_instance}=0。</li>
 *   <li>任务↔实例真实归属：
 *     <ul>
 *       <li>主路径：{@code fe_wf_inst_info.taskid = fe_wf_task.task_id}（当前任务指针，实测 53 行可 join）；</li>
 *       <li>历史/会签桥：{@code fe_wf_step_sign_user(task_id, inst_id)}（一个任务可有多条签批人记录，join 有 fan-out，需去重）；</li>
 *       <li>{@code fe_wf_task.process_instance_id/proc_inst_id} 是另一套数字号（如 '110057'），
 *           与 {@code fe_wf_inst_info.inst_id}(32hex)、{@code id}(雪花)、{@code num}、
 *           {@code fe_wf_inst_step.step_instance_id} 均 join 不上，<b>不得</b>作为实例关联键。</li>
 *     </ul>
 *   </li>
 *   <li>表单变量载体：旧表无 {@code variables} 列；{@code fe_wf_inst_info.step_form_info}
 *       实测全部为空；{@code fe_wf_submit_snapshot.after_json} 经
 *       {@code SubmitSnapshotService} 确认是 {@code inst_step.count} 之类的诊断计数 Map，
 *       <b>不是</b>业务表单变量，本类只单独透出为 {@code submitSnapshotJson}，不并入 variables；
 *       真实业务表单数据在按表单分表的 {@code fe_frm_fd_<formId>_v1}（物理列 {@code f_*}，
 *       部分含 {@code f_ext} JSON），仅旧草稿实例有数据，当前 54 个在途实例无表单行。
 *       无任何载体时 {@code variables=null}，由调用方诚实降级，禁止编造金额。</li>
 *   <li>租户：{@code fe_wf_inst_info/fe_wf_task/fe_wf_model/fe_wf_instance_draft} 等为 bigint，
 *       默认租户存 {@code 0}；{@code fe_wf_step_sign_user/fe_wf_submit_snapshot/fe_wf_proc_info}
 *       为 varchar，默认租户存 {@code '000000'}（6 位补零）。两类列分别用
 *       {@code tenant_id IN (:tenantNum,0)} 与
 *       {@code tenant_id IN (:tenantText,:tenantPadded,'0','000000')} 限定；
 *       非法/缺失数字租户（-1）fail-closed 直接返回空，绝不把 -1 放进 IN 列表造成 0 租户泄漏。</li>
 *   <li>状态：{@code fe_wf_inst_info.status} int，以
 *       {@code org.flowengine.workflow.domain.model.instance.ProcessInstanceStatusEnum}
 *       与 DDL 注释为准：0=撤回、1=申请(在途)、2=执行中、3=已办结、4=已取消、5=退回中、
 *       9=已终止、99=孤儿标记；未知值归一为 {@code UNKNOWN}，不得视为完成。</li>
 * </ol>
 *
 * <p><b>读源顺序</b>：真实旧表优先；仅当真实表查询为空时回退 canonical 新表
 * {@code fe_wf_process_instance}/{@code fe_wf_process_definition}（保留兼容读，当前 0 行）。
 *
 * <p>本类只执行 SELECT；写 {@code fe_wf_post_action} 的逻辑仍在
 * {@link WorkflowPostApprovalService}。
 */
class WorkflowRuntimeReadStore {

    private static final Logger log = LoggerFactory.getLogger(WorkflowRuntimeReadStore.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 数字租户列统一谓词（:tenantNum 由调用方在 tenantNum>=0 时加入参数）。 */
    static final String NUM_TENANT_PREDICATE = "tenant_id IN (:tenantNum, 0)";
    /** varchar 租户列统一谓词：兼容 '0' 与 '000000' 两种 legacy 存储。 */
    static final String VARCHAR_TENANT_PREDICATE =
            "tenant_id IN (:tenantText, :tenantPadded, '0', '000000')";

    private final NamedParameterJdbcTemplate jdbc;

    /** 动态表单分表发现结果（缓存，只读元数据）。 */
    private volatile List<FdTable> fdTables = List.of();
    private volatile boolean fdDiscovered;

    WorkflowRuntimeReadStore(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ==================================================================================
    // 对外记录类型
    // ==================================================================================

    /** fe_wf_task 一行（只保留能力层使用的字段，raw 保留原行便于追溯）。 */
    record RuntimeTask(String taskId, String taskName, String assignee, Integer status,
                       String definitionKey, String procDefKey, String businessType,
                       String procInstId, String processInstanceId, LocalDateTime createTime,
                       String remark, Map<String, Object> raw) {
    }

    /** 流程实例统一视图（真实表 + canonical 回退映射后的归一结构）。 */
    record RuntimeInstance(String instId, String definitionKey, String name, String description,
                          String businessKey, String statusToken, String statusRaw,
                          String starterUserId, String formId, String currentTaskId,
                          String stepFormInfo, Map<String, Object> variables, String variablesJson,
                          String submitSnapshotJson, LocalDateTime startTime, LocalDateTime endTime,
                          String sourceTable, Map<String, Object> raw) {
    }

    /** 历史实例行（precheck 拆分/重复、brief 相似统计共用）。 */
    record HistoryRow(String instanceId, String name, String statusToken, String variablesJson,
                      LocalDateTime startTime, String starterUserId) {
    }

    /** 相似实例统计（近 30 天，近似口径，非审批结论）。 */
    record SimilarStats(int total, int abnormal, List<HistoryRow> samples) {
        double abnormalRatio() {
            return total == 0 ? 0d : (double) abnormal / total;
        }
    }

    /** formKey → definition_key 归一结果。 */
    record FormKeyResolution(String input, String definitionKey, boolean resolved,
                             String source, String notice) {
        static FormKeyResolution unresolved(String input, String notice) {
            return new FormKeyResolution(input, null, false, null, notice);
        }
    }

    // ==================================================================================
    // 租户参数
    // ==================================================================================

    /** 数字租户上下文是否可查；非法（<0）时调用方必须直接返回空，禁止 IN(-1,0) 泄漏。 */
    static boolean tenantUsable(long tenantNum) {
        return tenantNum >= 0L;
    }

    private static MapSqlParameterSource numParams(long tenantNum) {
        return new MapSqlParameterSource("tenantNum", tenantNum);
    }

    private static MapSqlParameterSource varcharParams(long tenantNum) {
        return new MapSqlParameterSource()
                .addValue("tenantText", Long.toString(tenantNum))
                .addValue("tenantPadded", String.format("%06d", tenantNum));
    }

    /**
     * varchar 租户列谓词（个人视角读 SQL 统一使用）：租户 0 时兼容 '0' 与 '000000' 两种 legacy 存储，
     * 且 :tenantText/:tenantPadded 恰为 '0'/'000000'；非 0 租户只匹配本租户的裸串与补零串，
     * 不夹带默认租户 '0'/'000000'，避免跨租户泄漏默认租户的历史签批行。
     */
    static String varcharTenantPredicate(String column, long tenantNum) {
        return tenantNum == 0L
                ? column + " IN (:tenantText, :tenantPadded, '0', '000000')"
                : column + " IN (:tenantText, :tenantPadded)";
    }

    // ==================================================================================
    // 状态映射（唯一权威映射，注释见类头）
    // ==================================================================================

    /** fe_wf_inst_info.status int → 统一状态 token；未知值一律 UNKNOWN，不得视为完成。 */
    static String mapStatusInt(Integer code) {
        if (code == null) {
            return "UNKNOWN";
        }
        return switch (code) {
            case 0 -> "WITHDRAWN";
            case 1 -> "APPLY";
            case 2 -> "RUNNING";
            case 3 -> "COMPLETED";
            case 4 -> "CANCELLED";
            case 5 -> "RETURNED";
            case 9 -> "TERMINATED";
            case 99 -> "ORPHAN";
            default -> "UNKNOWN";
        };
    }

    /** canonical varchar 状态（可能是英文枚举或历史数字串）→ 统一 token。 */
    static String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return "UNKNOWN";
        }
        String s = raw.trim();
        try {
            return mapStatusInt(Integer.parseInt(s));
        } catch (NumberFormatException ignore) {
            return s.toUpperCase();
        }
    }

    /** 面向展示的中文状态（brief what/样本结果用），保留原始码避免误读。 */
    static String statusLabel(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String token = normalizeStatus(status);
        return switch (token) {
            case "WITHDRAWN" -> "已撤回(WITHDRAWN)";
            case "APPLY" -> "申请中(APPLY/1)";
            case "RUNNING" -> "进行中(RUNNING/2)";
            case "COMPLETED" -> "已办结(COMPLETED/3)";
            case "CANCELLED" -> "已取消/撤销(CANCELLED/4)";
            case "RETURNED" -> "已退回(RETURNED/5)";
            case "TERMINATED" -> "已终止(TERMINATED/9)";
            case "ORPHAN" -> "孤儿标记(ORPHAN/99)";
            case "UNKNOWN" -> "未知状态(" + status + ")";
            default -> "未知状态(" + status + ")";
        };
    }

    // ==================================================================================
    // 任务读取
    // ==================================================================================

    private static final String TASK_COLUMNS =
            "task_id, task_name, name AS name_col, proc_inst_id, process_instance_id, assignee, status, "
                    + "business_type, definition_key, proc_def_key, create_time, end_time, remark, tenant_id";

    /** 按 task_id 读真实任务表（租户隔离 + 未删除）；查无返回 null。 */
    RuntimeTask findTask(long tenantNum, String taskId) {
        if (!tenantUsable(tenantNum) || taskId == null || taskId.isBlank()) {
            return null;
        }
        String sql = "SELECT " + TASK_COLUMNS + " FROM fe_wf_task "
                + "WHERE task_id = :taskId AND " + NUM_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0 LIMIT 1";
        List<Map<String, Object>> rows = jdbc.queryForList(sql,
                numParams(tenantNum).addValue("taskId", taskId.trim()));
        return rows.isEmpty() ? null : mapTask(rows.get(0));
    }

    /** 审批后二次核验任务状态（AutoApprove 会签假成功防护用）；查无返回 null。 */
    Integer findTaskStatus(long tenantNum, String taskId) {
        RuntimeTask task = findTask(tenantNum, taskId);
        return task == null ? null : task.status();
    }

    /**
     * 当前用户是否为任务办理人（个人视角鉴权统一口径）。
     *
     * <p>真实库 {@code fe_wf_task.assignee} 全为 NULL，办理人归属在签批桥
     * {@code fe_wf_step_sign_user(task_id, user_id varchar, tenant_id varchar)}；
     * 这里只读桥表（含已办，del_flag=0），租户用 varchar 谓词（兼容 '0'/'000000' 与 user_id 字符串形态）。
     */
    boolean isTaskHandler(long tenantNum, String taskId, String uid) {
        if (!tenantUsable(tenantNum) || taskId == null || taskId.isBlank() || uid == null || uid.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM fe_wf_step_sign_user s WHERE s.task_id = :taskId AND s.user_id = :uidText "
                + "AND " + varcharTenantPredicate("s.tenant_id", tenantNum)
                + " AND COALESCE(s.del_flag, 0) = 0 LIMIT 1";
        return !jdbc.queryForList(sql, varcharParams(tenantNum)
                .addValue("taskId", taskId.trim()).addValue("uidText", uid.trim())).isEmpty();
    }

    /**
     * 当前用户是否为流程实例参与人（签批桥直连 {@code inst_id}，含已办；不依赖 fe_wf_task 是否仍有行）。
     * 与 {@link #isTaskHandler} 一起构成 inst.detail / task.brief 的「参与人」判定，不再只看 assignee。
     */
    boolean isInstanceParticipant(long tenantNum, String instId, String uid) {
        if (!tenantUsable(tenantNum) || instId == null || instId.isBlank() || uid == null || uid.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM fe_wf_step_sign_user s WHERE s.inst_id = :inst AND s.user_id = :uidText "
                + "AND " + varcharTenantPredicate("s.tenant_id", tenantNum)
                + " AND COALESCE(s.del_flag, 0) = 0 LIMIT 1";
        return !jdbc.queryForList(sql, varcharParams(tenantNum)
                .addValue("inst", instId.trim()).addValue("uidText", uid.trim())).isEmpty();
    }

    private RuntimeTask mapTask(Map<String, Object> row) {
        return new RuntimeTask(
                asString(row.get("task_id")),
                firstNonBlank(asString(row.get("task_name")), asString(row.get("name_col"))),
                asString(row.get("assignee")),
                row.get("status") instanceof Number n ? n.intValue() : null,
                asString(row.get("definition_key")),
                asString(row.get("proc_def_key")),
                asString(row.get("business_type")),
                asString(row.get("proc_inst_id")),
                asString(row.get("process_instance_id")),
                toLdt(row.get("create_time")),
                asString(row.get("remark")),
                row);
    }

    // ==================================================================================
    // 实例读取（真实表优先，canonical 回退）
    // ==================================================================================

    /** 按实例ID读实例：先 fe_wf_inst_info，空则回退 fe_wf_process_instance。 */
    RuntimeInstance findInstance(long tenantNum, String instId) {
        if (!tenantUsable(tenantNum) || instId == null || instId.isBlank()) {
            return null;
        }
        String id = instId.trim();
        RuntimeInstance real = findRealInstance(tenantNum, id);
        if (real != null) {
            return real;
        }
        return findCanonicalInstance(tenantNum, id);
    }

    private RuntimeInstance findRealInstance(long tenantNum, String instId) {
        String sql = "SELECT inst_id, id, name, process_name, proc_key, proc_id, taskid, status, starter, "
                + "business_key, business_type, form_id, step_form_info, start_time, update_time "
                + "FROM fe_wf_inst_info WHERE inst_id = :instId AND " + NUM_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0 LIMIT 1";
        List<Map<String, Object>> rows = jdbc.queryForList(sql,
                numParams(tenantNum).addValue("instId", instId));
        return rows.isEmpty() ? null : mapRealInstance(tenantNum, rows.get(0));
    }

    private RuntimeInstance findCanonicalInstance(long tenantNum, String instId) {
        String sql = "SELECT instance_id, definition_key, business_key, name, description, status, "
                + "start_user_id, variables, cancel_reason, start_time, end_time, tenant_id "
                + "FROM fe_wf_process_instance WHERE instance_id = :instId AND " + NUM_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0 LIMIT 1";
        List<Map<String, Object>> rows = jdbc.queryForList(sql,
                numParams(tenantNum).addValue("instId", instId));
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        String variablesJson = asString(row.get("variables"));
        return new RuntimeInstance(
                asString(row.get("instance_id")),
                asString(row.get("definition_key")),
                asString(row.get("name")),
                asString(row.get("description")),
                asString(row.get("business_key")),
                normalizeStatus(asString(row.get("status"))),
                asString(row.get("status")),
                asString(row.get("start_user_id")),
                null, null, null,
                parseJsonObject(variablesJson), variablesJson, null,
                toLdt(row.get("start_time")), toLdt(row.get("end_time")),
                "fe_wf_process_instance", row);
    }

    private RuntimeInstance mapRealInstance(long tenantNum, Map<String, Object> row) {
        String instId = asString(row.get("inst_id"));
        String stepFormInfo = asString(row.get("step_form_info"));
        Map<String, Object> variables = loadFormVariables(tenantNum, instId, stepFormInfo);
        String variablesJson = variables == null ? null : writeJson(variables);
        String snapshotJson = latestSnapshotAfterJson(tenantNum, instId);
        Integer statusCode = row.get("status") instanceof Number n ? n.intValue() : null;
        return new RuntimeInstance(
                instId,
                firstNonBlank(asString(row.get("proc_key")), asString(row.get("proc_id"))),
                firstNonBlank(asString(row.get("name")), asString(row.get("process_name"))),
                null,
                asString(row.get("business_key")),
                mapStatusInt(statusCode),
                statusCode == null ? null : String.valueOf(statusCode),
                asString(row.get("starter")),
                asString(row.get("form_id")),
                asString(row.get("taskid")),
                stepFormInfo,
                variables, variablesJson, snapshotJson,
                toLdt(row.get("start_time")), toLdt(row.get("update_time")),
                "fe_wf_inst_info", row);
    }

    /**
     * 按任务反查所属实例（T-02 关键关联规则）：
     * 1) fe_wf_inst_info.taskid 当前指针；2) fe_wf_step_sign_user 桥表；
     * 3) 任务上的 proc_inst_id/process_instance_id 候选直接查（兼容 canonical 回退）。
     * 注意：任务表 process_instance_id 数字号在真实库为孤儿号，最后一步查不到属正常，不得编造关联。
     */
    RuntimeInstance findInstanceByTask(long tenantNum, RuntimeTask task) {
        if (!tenantUsable(tenantNum) || task == null || task.taskId() == null) {
            return null;
        }
        return findInstanceByTaskId(tenantNum, task.taskId(), task.procInstId(), task.processInstanceId());
    }

    /**
     * T-09 性能：调用方已通过自己的 SELECT 持有 fe_wf_task 行时，直接传入 taskId 与候选实例号，
     * 避免“先 {@link #findTask} 查一次任务、再按任务反查实例”的重复任务查询。
     * 关联规则与 {@link #findInstanceByTask} 完全一致（指针 → 签批桥 → 任务候选号）。
     */
    RuntimeInstance findInstanceByTaskId(long tenantNum, String taskId,
                                         String procInstId, String processInstanceId) {
        if (!tenantUsable(tenantNum) || taskId == null || taskId.isBlank()) {
            return null;
        }
        String normalizedTaskId = taskId.trim();
        // 1) 当前任务指针
        String pointerSql = "SELECT inst_id FROM fe_wf_inst_info WHERE taskid = :taskId AND "
                + NUM_TENANT_PREDICATE + " AND COALESCE(del_flag, 0) = 0 LIMIT 1";
        List<Map<String, Object>> pointerRows = jdbc.queryForList(pointerSql,
                numParams(tenantNum).addValue("taskId", normalizedTaskId));
        if (!pointerRows.isEmpty()) {
            RuntimeInstance inst = findInstance(tenantNum, asString(pointerRows.get(0).get("inst_id")));
            if (inst != null) {
                return inst;
            }
        }
        // 2) 签批人桥表（历史任务也能归属；可能多行，去重后逐个尝试）
        String bridgeSql = "SELECT DISTINCT inst_id FROM fe_wf_step_sign_user "
                + "WHERE task_id = :taskId AND " + VARCHAR_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0";
        List<Map<String, Object>> bridgeRows = jdbc.queryForList(bridgeSql,
                varcharParams(tenantNum).addValue("taskId", normalizedTaskId));
        for (Map<String, Object> bridge : bridgeRows) {
            RuntimeInstance inst = findInstance(tenantNum, asString(bridge.get("inst_id")));
            if (inst != null) {
                return inst;
            }
        }
        // 3) 任务自带实例号候选（真实库多为孤儿数字号，查不到即返回 null）
        for (String candidate : new String[] {procInstId, processInstanceId}) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            RuntimeInstance inst = findInstance(tenantNum, candidate.trim());
            if (inst != null) {
                return inst;
            }
        }
        return null;
    }

    /** 扫描当前租户可消费的终态实例（post.dispatch）；instanceId/taskId 显式定位优先。 */
    List<RuntimeInstance> listTerminalInstances(long tenantNum, String instanceId, String taskId, int limit) {
        if (!tenantUsable(tenantNum)) {
            return List.of();
        }
        if (instanceId != null && !instanceId.isBlank()) {
            RuntimeInstance inst = findInstance(tenantNum, instanceId.trim());
            return inst == null ? List.of() : List.of(inst);
        }
        if (taskId != null && !taskId.isBlank()) {
            RuntimeTask task = findTask(tenantNum, taskId.trim());
            RuntimeInstance inst = task == null ? null : findInstanceByTask(tenantNum, task);
            return inst == null ? List.of() : List.of(inst);
        }
        // 真实表：3=办结、4=取消、5=退回、9=终止（0 撤回/1 申请/2 运行/99 孤儿不消费）
        String realSql = "SELECT inst_id, id, name, process_name, proc_key, proc_id, taskid, status, starter, "
                + "business_key, business_type, form_id, step_form_info, start_time, update_time "
                + "FROM fe_wf_inst_info WHERE " + NUM_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0 "
                + "AND status IN (3, 4, 5, 9) "
                + "ORDER BY COALESCE(update_time, start_time) DESC NULLS LAST, id DESC LIMIT :lim";
        List<Map<String, Object>> rows = jdbc.queryForList(realSql,
                numParams(tenantNum).addValue("lim", limit));
        if (!rows.isEmpty()) {
            return rows.stream().map(r -> mapRealInstance(tenantNum, r)).toList();
        }
        // canonical 回退（当前 0 行；保留兼容）
        String canonicalSql = "SELECT instance_id, definition_key, business_key, name, description, status, "
                + "start_user_id, variables, cancel_reason, start_time, end_time, tenant_id "
                + "FROM fe_wf_process_instance WHERE " + NUM_TENANT_PREDICATE + " "
                + "AND COALESCE(del_flag, 0) = 0 AND status IN (:terminalStatuses) "
                + "ORDER BY COALESCE(end_time, start_time) DESC NULLS LAST, id DESC LIMIT :lim";
        List<Map<String, Object>> canonicalRows = jdbc.queryForList(canonicalSql,
                numParams(tenantNum)
                        .addValue("terminalStatuses",
                                List.of("COMPLETED", "CANCELLED", "TERMINATED", "REJECTED", "RETURNED",
                                        "3", "4", "5", "9"))
                        .addValue("lim", limit));
        return canonicalRows.stream().map(this::mapCanonicalRow).toList();
    }

    private RuntimeInstance mapCanonicalRow(Map<String, Object> row) {
        String variablesJson = asString(row.get("variables"));
        return new RuntimeInstance(
                asString(row.get("instance_id")),
                asString(row.get("definition_key")),
                asString(row.get("name")),
                asString(row.get("description")),
                asString(row.get("business_key")),
                normalizeStatus(asString(row.get("status"))),
                asString(row.get("status")),
                asString(row.get("start_user_id")),
                null, null, null,
                parseJsonObject(variablesJson), variablesJson, null,
                toLdt(row.get("start_time")), toLdt(row.get("end_time")),
                "fe_wf_process_instance", row);
    }

    /** 按实例查关联任务：当前指针 + 签批桥表（去重），供 post 退回说明取驳回备注。 */
    List<RuntimeTask> findTasksByInstance(long tenantNum, String instId) {
        if (!tenantUsable(tenantNum) || instId == null || instId.isBlank()) {
            return List.of();
        }
        Map<String, RuntimeTask> dedup = new LinkedHashMap<>();
        String bridgeSql = "SELECT " + TASK_COLUMNS + " FROM fe_wf_task t "
                + "JOIN fe_wf_step_sign_user s ON s.task_id = t.task_id "
                + "WHERE s.inst_id = :instId AND "
                + "s.tenant_id IN (:tenantText, :tenantPadded, '0', '000000') "
                + "AND t.tenant_id IN (:tenantNum, 0) "
                + "AND COALESCE(t.del_flag, 0) = 0 AND COALESCE(s.del_flag, 0) = 0 "
                + "ORDER BY t.create_time DESC, t.id DESC";
        for (Map<String, Object> row : jdbc.queryForList(bridgeSql,
                varcharParams(tenantNum).addValue("tenantNum", tenantNum).addValue("instId", instId))) {
            RuntimeTask task = mapTask(row);
            dedup.putIfAbsent(task.taskId(), task);
        }
        String pointerSql = "SELECT " + TASK_COLUMNS + " FROM fe_wf_task t "
                + "JOIN fe_wf_inst_info i ON i.taskid = t.task_id "
                + "WHERE i.inst_id = :instId AND i.tenant_id IN (:tenantNum, 0) "
                + "AND t.tenant_id IN (:tenantNum, 0) AND COALESCE(t.del_flag, 0) = 0";
        for (Map<String, Object> row : jdbc.queryForList(pointerSql,
                numParams(tenantNum).addValue("instId", instId))) {
            RuntimeTask task = mapTask(row);
            dedup.putIfAbsent(task.taskId(), task);
        }
        return new ArrayList<>(dedup.values());
    }

    // ==================================================================================
    // 历史查询（precheck / brief）
    // ==================================================================================

    /** 近 days 天同申请人+同流程定义（proc_key/definition_key）实例；真实表优先，canonical 回退。 */
    List<HistoryRow> findSplitHistory(long tenantNum, String uid, String definitionKey,
                                      int days, String excludeInstanceId, int limit) {
        if (!tenantUsable(tenantNum) || uid == null || uid.isBlank()
                || definitionKey == null || definitionKey.isBlank()) {
            return List.of();
        }
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        String realSql = "SELECT inst_id AS instance_id, name, status, step_form_info AS variables, "
                + "start_time, starter AS start_user_id FROM fe_wf_inst_info "
                + "WHERE tenant_id IN (:tenantNum, 0) AND COALESCE(del_flag, 0) = 0 "
                + "AND starter = :uid AND proc_key = :definitionKey AND create_time >= :since "
                + "AND (:excludeId IS NULL OR inst_id <> :excludeId) "
                + "ORDER BY create_time DESC LIMIT :lim";
        MapSqlParameterSource p = numParams(tenantNum)
                .addValue("uid", uid)
                .addValue("definitionKey", definitionKey)
                .addValue("since", java.sql.Timestamp.valueOf(since))
                .addValue("excludeId", excludeInstanceId, Types.VARCHAR)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.queryForList(realSql, p);
        if (!rows.isEmpty()) {
            return rows.stream().map(this::mapHistoryRow).toList();
        }
        return queryCanonicalHistory(tenantNum, uid, definitionKey, null, since, excludeInstanceId, limit);
    }

    /** 近 days 天同申请人+同标题实例（重复申请）；真实表优先，canonical 回退。 */
    List<HistoryRow> findDuplicateHistory(long tenantNum, String uid, String title,
                                         int days, String excludeInstanceId, int limit) {
        if (!tenantUsable(tenantNum) || uid == null || uid.isBlank() || title == null || title.isBlank()) {
            return List.of();
        }
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        String realSql = "SELECT inst_id AS instance_id, name, status, step_form_info AS variables, "
                + "start_time, starter AS start_user_id FROM fe_wf_inst_info "
                + "WHERE tenant_id IN (:tenantNum, 0) AND COALESCE(del_flag, 0) = 0 "
                + "AND starter = :uid AND name = :title AND create_time >= :since "
                + "AND (:excludeId IS NULL OR inst_id <> :excludeId) "
                + "ORDER BY create_time DESC LIMIT :lim";
        MapSqlParameterSource p = numParams(tenantNum)
                .addValue("uid", uid)
                .addValue("title", title)
                .addValue("since", java.sql.Timestamp.valueOf(since))
                .addValue("excludeId", excludeInstanceId, Types.VARCHAR)
                .addValue("lim", limit);
        List<Map<String, Object>> rows = jdbc.queryForList(realSql, p);
        if (!rows.isEmpty()) {
            return rows.stream().map(this::mapHistoryRow).toList();
        }
        return queryCanonicalHistory(tenantNum, uid, null, title, since, excludeInstanceId, limit);
    }

    private List<HistoryRow> queryCanonicalHistory(long tenantNum, String uid, String definitionKey,
                                                  String exactTitle, LocalDateTime since,
                                                  String excludeInstanceId, int limit) {
        StringBuilder sql = new StringBuilder()
                .append("SELECT instance_id, name, status, variables, start_time, start_user_id ")
                .append("FROM fe_wf_process_instance WHERE tenant_id IN (:tenantNum, 0) ")
                .append("AND COALESCE(del_flag, 0) = 0 AND start_user_id = :uid AND start_time >= :since ");
        MapSqlParameterSource p = numParams(tenantNum)
                .addValue("uid", uid)
                .addValue("since", java.sql.Timestamp.valueOf(since))
                .addValue("excludeId", excludeInstanceId, Types.VARCHAR)
                .addValue("lim", limit);
        if (definitionKey != null && !definitionKey.isBlank()) {
            sql.append("AND definition_key = :definitionKey ");
            p.addValue("definitionKey", definitionKey);
        }
        if (exactTitle != null && !exactTitle.isBlank()) {
            sql.append("AND name = :title ");
            p.addValue("title", exactTitle);
        }
        sql.append("AND (:excludeId IS NULL OR instance_id <> :excludeId) ORDER BY start_time DESC LIMIT :lim");
        return jdbc.queryForList(sql.toString(), p).stream().map(this::mapHistoryRow).toList();
    }

    private HistoryRow mapHistoryRow(Map<String, Object> row) {
        Object status = row.get("status");
        String token = status instanceof Number n ? mapStatusInt(n.intValue()) : normalizeStatus(asString(status));
        return new HistoryRow(
                asString(row.get("instance_id")),
                asString(row.get("name")),
                token,
                asString(row.get("variables")),
                toLdt(row.get("start_time")),
                asString(row.get("start_user_id")));
    }

    /** 近 30 天相似实例：同流程定义或标题模糊，含异常状态计数与样本（近似统计）。 */
    SimilarStats findSimilar(long tenantNum, String definitionKey, String title,
                             String excludeInstanceId, int sampleLimit) {
        if (!tenantUsable(tenantNum) || (definitionKey == null && title == null)) {
            return new SimilarStats(0, 0, List.of());
        }
        String titlePattern = title == null ? null : likePattern(title);
        LocalDateTime since = LocalDateTime.now().minusDays(WorkflowPrecheckRules.DUPLICATE_WINDOW_DAYS);

        SimilarStats real = querySimilarReal(tenantNum, definitionKey, titlePattern, since,
                excludeInstanceId, sampleLimit);
        if (real.total() > 0) {
            return real;
        }
        return querySimilarCanonical(tenantNum, definitionKey, titlePattern, since,
                excludeInstanceId, sampleLimit);
    }

    private SimilarStats querySimilarReal(long tenantNum, String definitionKey, String titlePattern,
                                          LocalDateTime since, String excludeId, int sampleLimit) {
        String where = " FROM fe_wf_inst_info WHERE tenant_id IN (:tenantNum, 0) "
                + "AND COALESCE(del_flag, 0) = 0 AND create_time >= :since "
                + "AND (:excludeId IS NULL OR inst_id <> :excludeId) "
                + "AND ( (:defKey <> '' AND proc_key = :defKey) "
                + "OR (:titlePattern IS NOT NULL AND name ILIKE :titlePattern ESCAPE '\\') ) ";
        MapSqlParameterSource p = similarParams(tenantNum, definitionKey, titlePattern, since, excludeId);
        // T-09：count 与异常状态计数合并为一次聚合扫描（原实现先 count(*) 再 GROUP BY status 两次往返）。
        int total = 0;
        int abnormal = 0;
        List<Map<String, Object>> aggRows = jdbc.queryForList(
                "SELECT count(*) AS cnt, "
                        + "COALESCE(sum(CASE WHEN status IN (4, 5, 9) THEN 1 ELSE 0 END), 0) AS abnormal"
                        + where, p);
        if (!aggRows.isEmpty()) {
            Map<String, Object> agg = aggRows.get(0);
            if (agg.get("cnt") instanceof Number n) {
                total = n.intValue();
            }
            if (agg.get("abnormal") instanceof Number n) {
                abnormal = n.intValue();
            }
        }
        List<HistoryRow> samples = jdbc.queryForList(
                "SELECT inst_id AS instance_id, name, status, step_form_info AS variables, start_time, "
                        + "starter AS start_user_id" + where
                        + " ORDER BY create_time DESC LIMIT :lim",
                similarParams(tenantNum, definitionKey, titlePattern, since, excludeId)
                        .addValue("lim", sampleLimit))
                .stream().map(this::mapHistoryRow).toList();
        return new SimilarStats(total, abnormal, samples);
    }

    private SimilarStats querySimilarCanonical(long tenantNum, String definitionKey, String titlePattern,
                                               LocalDateTime since, String excludeId, int sampleLimit) {
        String where = " FROM fe_wf_process_instance WHERE tenant_id IN (:tenantNum, 0) "
                + "AND COALESCE(del_flag, 0) = 0 AND start_time >= :since "
                + "AND (:excludeId IS NULL OR instance_id <> :excludeId) "
                + "AND ( (:defKey <> '' AND definition_key = :defKey) "
                + "OR (:titlePattern IS NOT NULL AND name ILIKE :titlePattern ESCAPE '\\') ) ";
        MapSqlParameterSource p = similarParams(tenantNum, definitionKey, titlePattern, since, excludeId);
        // T-09：与真实表口径一致，count + 异常状态计数合并为一次聚合（varchar 状态用 LOWER 兼容大小写与数字串）。
        int total = 0;
        int abnormal = 0;
        List<Map<String, Object>> aggRows = jdbc.queryForList(
                "SELECT count(*) AS cnt, "
                        + "COALESCE(sum(CASE WHEN LOWER(status) IN "
                        + "('4', '5', '9', 'cancelled', 'rejected', 'terminated') THEN 1 ELSE 0 END), 0) AS abnormal"
                        + where, p);
        if (!aggRows.isEmpty()) {
            Map<String, Object> agg = aggRows.get(0);
            if (agg.get("cnt") instanceof Number n) {
                total = n.intValue();
            }
            if (agg.get("abnormal") instanceof Number n) {
                abnormal = n.intValue();
            }
        }
        List<HistoryRow> samples = jdbc.queryForList(
                "SELECT instance_id, name, status, variables, start_time, start_user_id" + where
                        + " ORDER BY start_time DESC LIMIT :lim",
                similarParams(tenantNum, definitionKey, titlePattern, since, excludeId)
                        .addValue("lim", sampleLimit))
                .stream().map(this::mapHistoryRow).toList();
        return new SimilarStats(total, abnormal, samples);
    }

    private MapSqlParameterSource similarParams(long tenantNum, String definitionKey,
                                                 String titlePattern, LocalDateTime since,
                                                 String excludeId) {
        return numParams(tenantNum)
                .addValue("since", java.sql.Timestamp.valueOf(since))
                .addValue("excludeId", excludeId, Types.VARCHAR)
                .addValue("defKey", definitionKey == null ? "" : definitionKey)
                .addValue("titlePattern", titlePattern, Types.VARCHAR);
    }

    // ==================================================================================
    // formKey → definition_key 归一（T-04）
    // ==================================================================================

    /**
     * 把入参 formKey（表单 key，可能是 {@code fd_2}、form_design 主键或自定义表单标识）
     * 归一到流程定义 key（{@code model_xxx} / canonical definition_key）。
     * 无法解析时返回 resolved=false + 可读中文 notice，调用方不得把历史检查伪装成 PASS。
     */
    FormKeyResolution resolveFormKey(long tenantNum, String formKey) {
        if (formKey == null || formKey.isBlank()) {
            return FormKeyResolution.unresolved(null, "未提供 formKey，无法按表单维度检索拆分历史。");
        }
        String key = formKey.trim();
        if (!tenantUsable(tenantNum)) {
            return FormKeyResolution.unresolved(key,
                    "租户上下文非法（tenantId 非数字），formKey=\"" + key
                            + "\" 未做映射，表单维度历史未执行（UNAVAILABLE），不得视为无拆分/重复风险。");
        }
        // 0) 入参本身就是真实定义 key（model_xxx / proc_id / canonical definition_key）
        String direct = resolveDirectDefinitionKey(tenantNum, key);
        if (direct != null) {
            return new FormKeyResolution(key, direct, true, "definition-key-direct", null);
        }
        // 1) 已发布流程定义 fe_wf_proc_info（真实表，varchar 租户）
        String procInfo = querySingleString(
                "SELECT key FROM fe_wf_proc_info WHERE " + VARCHAR_TENANT_PREDICATE
                        + " AND COALESCE(del_flag, 0) = 0 AND (key = :k OR proc_id = :k OR formid = :k) "
                        + "LIMIT 1",
                varcharParams(tenantNum).addValue("k", key), "key");
        if (procInfo != null) {
            return new FormKeyResolution(key, procInfo, true, "fe_wf_proc_info.key", null);
        }
        // 2) 模型 fe_wf_model
        String modelKey = querySingleString(
                "SELECT model_key FROM fe_wf_model WHERE " + NUM_TENANT_PREDICATE
                        + " AND COALESCE(del_flag, 0) = 0 AND model_key = :k LIMIT 1",
                numParams(tenantNum).addValue("k", key), "model_key");
        if (modelKey != null) {
            return new FormKeyResolution(key, modelKey, true, "fe_wf_model.model_key", null);
        }
        // 3) 实例表上的 proc_key / form_id（历史实例反查）
        String instKey = querySingleString(
                "SELECT proc_key FROM fe_wf_inst_info WHERE " + NUM_TENANT_PREDICATE
                        + " AND COALESCE(del_flag, 0) = 0 AND (proc_key = :k OR form_id = :k) LIMIT 1",
                numParams(tenantNum).addValue("k", key), "proc_key");
        if (instKey != null) {
            return new FormKeyResolution(key, instKey, true, "fe_wf_inst_info.proc_key", null);
        }
        // 4) 草稿表 definition_key=formKey → business_key=inst_id → 实例 proc_key
        String draftInstId = querySingleString(
                "SELECT business_key FROM fe_wf_instance_draft WHERE " + NUM_TENANT_PREDICATE
                        + " AND definition_key = :k ORDER BY id DESC LIMIT 1",
                numParams(tenantNum).addValue("k", key), "business_key");
        if (draftInstId != null) {
            String viaDraft = querySingleString(
                    "SELECT proc_key FROM fe_wf_inst_info WHERE inst_id = :instId AND "
                            + NUM_TENANT_PREDICATE + " LIMIT 1",
                    numParams(tenantNum).addValue("instId", draftInstId), "proc_key");
            if (viaDraft != null) {
                return new FormKeyResolution(key, viaDraft, true,
                        "fe_wf_instance_draft→fe_wf_inst_info", null);
            }
        }
        // 5) 动态表单分表 fe_frm_fd_*_v1：form_key → proc_key（或经 inst_id 反查）
        String viaFd = resolveViaFdTable(tenantNum, key);
        if (viaFd != null) {
            return new FormKeyResolution(key, viaFd, true, "fe_frm_fd_*_v1", null);
        }
        // 6) canonical 定义表（当前 0 行，保留兼容）
        String canonical = querySingleString(
                "SELECT definition_key FROM fe_wf_process_definition WHERE " + NUM_TENANT_PREDICATE
                        + " AND COALESCE(del_flag, 0) = 0 "
                        + "AND (definition_key = :k OR form_key = :k OR model_key = :k OR definition_id = :k) "
                        + "LIMIT 1",
                numParams(tenantNum).addValue("k", key), "definition_key");
        if (canonical != null) {
            return new FormKeyResolution(key, canonical, true, "fe_wf_process_definition", null);
        }
        return FormKeyResolution.unresolved(key,
                "入参 formKey=\"" + key + "\" 是表单 key（如 fd_2/自定义表单标识），未能在当前租户流程定义"
                        + "（fe_wf_proc_info / fe_wf_model / fe_wf_process_definition）中映射到 "
                        + "definition_key（model_xxx）；拆分嫌疑历史未按表单维度执行（UNAVAILABLE），"
                        + "不得据此判定无拆分/重复风险，请改用流程定义 key 或在经典流程页核对表单绑定。");
    }

    private String resolveDirectDefinitionKey(long tenantNum, String key) {
        // 入参形如 model_xxx 时直接在已发布定义中确认，避免把它误当表单 key 走完整映射链
        if (!key.startsWith("model_") && !key.contains(":")) {
            return null;
        }
        String procInfo = querySingleString(
                "SELECT key FROM fe_wf_proc_info WHERE " + VARCHAR_TENANT_PREDICATE
                        + " AND COALESCE(del_flag, 0) = 0 AND key = :k LIMIT 1",
                varcharParams(tenantNum).addValue("k", key), "key");
        if (procInfo != null) {
            return procInfo;
        }
        return querySingleString(
                "SELECT definition_key FROM fe_wf_process_definition WHERE " + NUM_TENANT_PREDICATE
                        + " AND definition_key = :k LIMIT 1",
                numParams(tenantNum).addValue("k", key), "definition_key");
    }

    private String resolveViaFdTable(long tenantNum, String formKey) {
        for (FdTable table : discoverFdTables()) {
            try {
                MapSqlParameterSource p = new MapSqlParameterSource("k", formKey);
                String tenantClause = "";
                if (table.hasTenant()) {
                    tenantClause = " AND " + VARCHAR_TENANT_PREDICATE;
                    p.addValue("tenantText", Long.toString(tenantNum))
                            .addValue("tenantPadded", String.format("%06d", tenantNum));
                }
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT proc_key, inst_id FROM \"" + table.name() + "\" "
                                + "WHERE form_key = :k" + tenantClause + " LIMIT 1", p);
                if (rows.isEmpty()) {
                    continue;
                }
                String procKey = asString(rows.get(0).get("proc_key"));
                if (procKey != null && !procKey.isBlank()) {
                    return procKey;
                }
                String instId = asString(rows.get(0).get("inst_id"));
                if (instId != null) {
                    String viaInst = querySingleString(
                            "SELECT proc_key FROM fe_wf_inst_info WHERE inst_id = :instId AND "
                                    + NUM_TENANT_PREDICATE + " LIMIT 1",
                            numParams(tenantNum).addValue("instId", instId), "proc_key");
                    if (viaInst != null) {
                        return viaInst;
                    }
                }
            } catch (Exception e) {
                // 动态分表结构差异不影响主流程，跳过该表
                log.debug("[WorkflowRuntimeReadStore] 动态表单表 {} 解析失败: {}", table.name(), e.getMessage());
            }
        }
        return null;
    }

    // ==================================================================================
    // 流程定义读取（prefill 模板候选）
    // ==================================================================================

    /**
     * 模板候选定义（归一为 prefill rankTemplates 需要的行键）。
     * 真实源 fe_wf_proc_info（已发布）+ fe_wf_model（模型）优先；均空时回退 canonical 定义表。
     */
    List<Map<String, Object>> listDefinitions(long tenantNum, int limit) {
        if (!tenantUsable(tenantNum)) {
            return List.of();
        }
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        try {
            String procSql = "SELECT id, proc_id, key, version, name, cateid, modelid, formid, description "
                    + "FROM fe_wf_proc_info WHERE " + VARCHAR_TENANT_PREDICATE
                    + " AND COALESCE(del_flag, 0) = 0 ORDER BY version DESC, id DESC LIMIT :lim";
            for (Map<String, Object> row : jdbc.queryForList(procSql,
                    varcharParams(tenantNum).addValue("lim", limit))) {
                String key = asString(row.get("key"));
                if (key == null || key.isBlank()) {
                    continue;
                }
                Map<String, Object> def = new LinkedHashMap<>();
                def.put("id", row.get("id"));
                def.put("definitionId", firstNonBlank(asString(row.get("proc_id")), key));
                def.put("definitionKey", key);
                def.put("name", row.get("name"));
                def.put("description", row.get("description"));
                def.put("formKey", row.get("formid"));
                def.put("modelKey", firstNonBlank(asString(row.get("modelid")), key));
                def.put("categoryId", row.get("cateid"));
                def.put("suspensionState", 1);
                def.put("startable", 1);
                merged.putIfAbsent(key, def);
            }
        } catch (Exception e) {
            log.warn("[WorkflowRuntimeReadStore] 读取 fe_wf_proc_info 失败，继续尝试模型表: {}", e.getMessage());
        }
        try {
            String modelSql = "SELECT id, model_key, model_name, category_id, description, form_json, "
                    + "form_type, status FROM fe_wf_model WHERE " + NUM_TENANT_PREDICATE
                    + " AND COALESCE(del_flag, 0) = 0 ORDER BY id DESC LIMIT :lim";
            for (Map<String, Object> row : jdbc.queryForList(modelSql,
                    numParams(tenantNum).addValue("lim", limit))) {
                String key = asString(row.get("model_key"));
                if (key == null || key.isBlank() || merged.containsKey(key)) {
                    continue;
                }
                Map<String, Object> def = new LinkedHashMap<>();
                def.put("id", row.get("id"));
                def.put("definitionId", key);
                def.put("definitionKey", key);
                def.put("name", row.get("model_name"));
                def.put("description", row.get("description"));
                def.put("formKey", null);
                def.put("modelKey", key);
                def.put("categoryId", row.get("category_id"));
                def.put("suspensionState", 1);
                def.put("startable", 1);
                merged.put(key, def);
            }
        } catch (Exception e) {
            log.warn("[WorkflowRuntimeReadStore] 读取 fe_wf_model 失败: {}", e.getMessage());
        }
        if (!merged.isEmpty()) {
            return new ArrayList<>(merged.values());
        }
        // canonical 回退（当前 0 行）
        String canonicalSql = "SELECT id, definition_id, definition_key, name, description, form_key, "
                + "model_key, category_id, suspension_state, startable_in_task_list "
                + "FROM fe_wf_process_definition WHERE " + NUM_TENANT_PREDICATE
                + " AND COALESCE(del_flag, 0) = 0 "
                + "AND (suspension_state IS NULL OR suspension_state = 1) "
                + "ORDER BY version DESC, id DESC LIMIT :lim";
        return jdbc.queryForList(canonicalSql, numParams(tenantNum).addValue("lim", limit));
    }

    // ==================================================================================
    // 表单变量组装（真实载体；无数据返回 null，不编造）
    // ==================================================================================

    /**
     * 组装业务表单变量：优先 fe_wf_inst_info.step_form_info（JSON 对象）；
     * 为空时best-effort 查动态表单分表 fe_frm_fd_*_v1 的 f_* 物理列。
     * 注意：fe_wf_submit_snapshot.after_json 是诊断计数，不并入（见类头调查结论）。
     */
    Map<String, Object> loadFormVariables(long tenantNum, String instId, String stepFormInfo) {
        Map<String, Object> fromStep = parseJsonObject(stepFormInfo);
        if (fromStep != null && !fromStep.isEmpty()) {
            return fromStep;
        }
        if (instId == null || instId.isBlank()) {
            return null;
        }
        return loadFdVariables(tenantNum, instId);
    }

    /** 最新一次提交快照的 after_json 原文（诊断计数，单独透出，不做业务变量）。 */
    String latestSnapshotAfterJson(long tenantNum, String instId) {
        if (!tenantUsable(tenantNum) || instId == null || instId.isBlank()) {
            return null;
        }
        try {
            String sql = "SELECT after_json FROM fe_wf_submit_snapshot WHERE inst_id = :instId AND "
                    + VARCHAR_TENANT_PREDICATE + " ORDER BY id DESC LIMIT 1";
            List<Map<String, Object>> rows = jdbc.queryForList(sql,
                    varcharParams(tenantNum).addValue("instId", instId));
            return rows.isEmpty() ? null : asString(rows.get(0).get("after_json"));
        } catch (Exception e) {
            log.debug("[WorkflowRuntimeReadStore] 读取 submit_snapshot 失败 inst={}: {}",
                    instId, e.getMessage());
            return null;
        }
    }

    private Map<String, Object> loadFdVariables(long tenantNum, String instId) {
        for (FdTable table : discoverFdTables()) {
            try {
                MapSqlParameterSource p = new MapSqlParameterSource("instId", instId);
                String tenantClause = "";
                if (table.hasTenant()) {
                    tenantClause = " AND " + VARCHAR_TENANT_PREDICATE;
                    p.addValue("tenantText", Long.toString(tenantNum))
                            .addValue("tenantPadded", String.format("%06d", tenantNum));
                }
                List<Map<String, Object>> rows = jdbc.queryForList(
                        "SELECT * FROM \"" + table.name() + "\" WHERE inst_id = :instId"
                                + tenantClause + " LIMIT 1", p);
                if (rows.isEmpty()) {
                    continue;
                }
                Map<String, Object> variables = flattenFdRow(rows.get(0));
                if (!variables.isEmpty()) {
                    return variables;
                }
            } catch (Exception e) {
                log.debug("[WorkflowRuntimeReadStore] 读取动态表单表 {} 失败: {}",
                        table.name(), e.getMessage());
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> flattenFdRow(Map<String, Object> row) {
        Map<String, Object> variables = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            String col = e.getKey();
            if (col == null || !col.startsWith("f_") || e.getValue() == null) {
                continue;
            }
            variables.put(col, e.getValue());
        }
        Object ext = row.get("f_ext");
        if (ext != null) {
            Map<String, Object> extMap = parseJsonObject(String.valueOf(ext));
            if (extMap != null) {
                for (Map.Entry<String, Object> e : extMap.entrySet()) {
                    variables.putIfAbsent(e.getKey(), e.getValue());
                }
            }
        }
        return variables;
    }

    private List<FdTable> discoverFdTables() {
        if (fdDiscovered) {
            return fdTables;
        }
        synchronized (this) {
            if (fdDiscovered) {
                return fdTables;
            }
            List<FdTable> found = new ArrayList<>();
            try {
                String sql = "SELECT table_name, column_name FROM information_schema.columns "
                        + "WHERE table_schema = 'public' "
                        + "AND table_name LIKE 'fe_frm_fd\\_%\\_v1' ESCAPE '\\' "
                        + "AND (column_name = 'inst_id' OR column_name = 'tenant_id' "
                        + "OR column_name LIKE 'f\\_%' ESCAPE '\\') "
                        + "ORDER BY table_name, ordinal_position";
                Map<String, Set<String>> columns = new LinkedHashMap<>();
                for (Map<String, Object> r : jdbc.queryForList(sql, new MapSqlParameterSource())) {
                    String table = asString(r.get("table_name"));
                    String column = asString(r.get("column_name"));
                    if (table != null && column != null) {
                        columns.computeIfAbsent(table, k -> new LinkedHashSet<>()).add(column);
                    }
                }
                for (Map.Entry<String, Set<String>> e : columns.entrySet()) {
                    Set<String> cols = e.getValue();
                    if (cols.contains("inst_id") && cols.stream().anyMatch(c -> c.startsWith("f_"))) {
                        found.add(new FdTable(e.getKey(), cols.contains("tenant_id")));
                    }
                }
            } catch (Exception ex) {
                log.debug("[WorkflowRuntimeReadStore] 发现动态表单分表失败: {}", ex.getMessage());
            }
            fdTables = List.copyOf(found);
            fdDiscovered = true;
            return fdTables;
        }
    }

    private record FdTable(String name, boolean hasTenant) {
    }

    // ==================================================================================
    // 工具
    // ==================================================================================

    private String querySingleString(String sql, MapSqlParameterSource params, String column) {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
            if (rows.isEmpty()) {
                return null;
            }
            return asString(rows.get(0).get(column));
        } catch (Exception e) {
            log.debug("[WorkflowRuntimeReadStore] 只读查询失败 column={} : {}", column, e.getMessage());
            return null;
        }
    }

    /** 解析 JSON 对象；空白/数组/非法 JSON 返回 null（调用方按无变量处理）。 */
    @SuppressWarnings("unchecked")
    static Map<String, Object> parseJsonObject(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        String trimmed = json.trim();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        try {
            Object parsed = JSON.readValue(trimmed, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (e.getKey() != null) {
                        out.put(String.valueOf(e.getKey()), e.getValue());
                    }
                }
                return out;
            }
        } catch (Exception ignore) {
            // 非法 JSON 按无变量处理，由调用方在 notice 中说明
        }
        return null;
    }

    private static String writeJson(Map<String, Object> map) {
        try {
            return JSON.writeValueAsString(map);
        } catch (Exception e) {
            return null;
        }
    }

    private static String asString(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private static LocalDateTime toLdt(Object v) {
        if (v instanceof LocalDateTime t) {
            return t;
        }
        if (v instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (v instanceof java.util.Date d) {
            return new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        }
        return null;
    }

    /** LIKE/ILIKE 转义，避免标题中的 % _ \ 被当作通配符。 */
    static String likePattern(String title) {
        String escaped = title.trim().replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
