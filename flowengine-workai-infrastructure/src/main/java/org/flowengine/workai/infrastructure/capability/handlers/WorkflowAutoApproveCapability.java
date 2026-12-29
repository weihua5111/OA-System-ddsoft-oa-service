package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * W3 {@code workflow.autoapprove.apply} 规则驱动低风险直通能力（契约 §2.5，WRITE/L2，agent_allowed=false）。
 *
 * <p>职责边界：本 Handler 只做<b>只读任务/实例查询、确定性评估、fe_wf_auto_approve_record 记录表读写</b>；
 * 真正的审批必须委派既有审批领域服务（{@link OaActionGateway#approveTask}，由 server 模块实现，
 * 与 {@code workflow.task.approve} 同一服务），<b>严禁裸 UPDATE fe_wf_task/fe_wf_process_instance</b>。
 *
 * <p>事务与幂等：
 * <ul>
 *   <li>dryRun=true 或不具资格（含任务不存在/已办）：零写入、不审批；</li>
 *   <li>记录以 {@code (tenant_id, task_id)} 唯一，INSERT ... ON CONFLICT DO NOTHING，冲突后读回原记录；
 *       原记录 AUTO_APPROVED 时返回 ALREADY_APPLIED，绝不重复审批；</li>
 *   <li>生产入口 {@code WorkflowRiskActionExtension} 在同一编程式事务内调用 {@link #apply}，
 *       审批抛错时记录写入随事务回滚并如实抛出；直接经 CapabilityRegistry 调用（无外层事务）时，
 *       PENDING 记录可能保留用于补偿核对，不会伪造 AUTO_APPROVED。</li>
 * </ul>
 */
@Component
public class WorkflowAutoApproveCapability implements WaCapabilityHandler {

    public static final String CODE = "workflow.autoapprove.apply";

    /**
     * 系统审批人 ID（契约 §2.5：审批人身份取 0/系统账号，意见中写明 policyVersion 与 recordId，
     * 不得伪造成申请人）。注意：现有 {@code OaActionGatewayImpl#approveTask} 的登录一致性校验与
     * B-04 办理人守卫、{@code TaskExecutionService} 办理人强校验均要求操作人是任务办理人，
     * 若运行时以 0 调用被拒绝，本能力如实失败并回滚，不做身份伪造（详见交付说明“风险与未决点”）。
     */
    public static final long SYSTEM_APPROVER_UID = 0L;

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_AUTO_APPROVED = "AUTO_APPROVED";
    /** @deprecated T-07 起 DB/API 统一为 {@link #STATUS_ROLLED_BACK_RECORDED}；旧字面量仅保留兼容读。 */
    @Deprecated
    public static final String STATUS_ROLLED_BACK = "ROLLED_BACK";
    /** T-07：回滚登记状态统一字面量（DB status 与 API status 一致，列长 varchar(24) 足够）。 */
    public static final String STATUS_ROLLED_BACK_RECORDED = "ROLLED_BACK_RECORDED";
    public static final String DECISION_AUTO_APPROVED = "AUTO_APPROVED";
    public static final String DECISION_ALREADY_APPLIED = "ALREADY_APPLIED";
    public static final String DECISION_BLOCKED = "BLOCKED";
    public static final String DECISION_DRY_RUN = "DRY_RUN";

    /** 系统直通令牌有效期（毫秒）：仅覆盖“记录落库 → 网关审批”这一短暂委派窗口。 */
    static final long BYPASS_TOKEN_TTL_MS = 5 * 60_000L;

    /**
     * T-01 受审计系统直通上下文（进程内 ThreadLocal，<b>不接受任何外部入参开启</b>）。
     *
     * <p>设置点唯一：{@link #apply} 在本次 apply 的 PENDING 记录落库、策略与资格校验通过后，
     * 仅围绕 {@code executor.approve(...)} 委派调用 open/clear；HTTP 请求参数、请求头均无法写入。
     * {@code OaActionGatewayImpl} 的共享守卫读到令牌后<b>不得直接放行</b>，还必须复核 DB 中的
     * 启用策略、本次 PENDING 记录（created_by='0' + bypass_nonce 绑定 + LOW 风险）与租户/任务归属，
     * 复核失败一律拒绝。令牌一次性语义由“审批成功后记录翻转为 AUTO_APPROVED、失败保持 PENDING 但
     * nonce 仅本次有效”共同保证。
     */
    public static final class SystemBypass {

        /** 唯一允许使用系统直通的 action 白名单（与 {@link #CODE} 一致）。 */
        public static final String WHITELIST_ACTION = CODE;

        private static final ThreadLocal<BypassToken> CURRENT = new ThreadLocal<>();

        private SystemBypass() {
        }

        /** 不可变直通令牌：绑定租户/任务/记录/策略版本/一次性 nonce 与有效期。 */
        public record BypassToken(long tenantId, String taskId, String recordId, String policyVersion,
                                  String nonce, long issuedAtEpochMs, long expiresAtEpochMs) {
        }

        public static BypassToken current() {
            return CURRENT.get();
        }

        public static void open(BypassToken token) {
            CURRENT.set(token);
        }

        public static void clear() {
            CURRENT.remove();
        }

        /**
         * 网关第一层快速匹配（不查库）：线程内存在令牌、action 在白名单、操作人确为系统账号 0、
         * 任务一致且未过期。任何一项不满足都按普通用户路径处理（随后被既有守卫拒绝）。
         */
        public static boolean matches(String action, Long userId, String taskId) {
            BypassToken token = CURRENT.get();
            if (token == null || !WHITELIST_ACTION.equals(action)) {
                return false;
            }
            if (userId == null || userId.longValue() != SYSTEM_APPROVER_UID) {
                return false;
            }
            if (taskId == null || !taskId.equals(token.taskId())) {
                return false;
            }
            long now = System.currentTimeMillis();
            return now >= token.issuedAtEpochMs() && now <= token.expiresAtEpochMs();
        }
    }

    /** 兼容读：旧版 {@code ROLLED_BACK} 与 T-07 统一后的 {@code ROLLED_BACK_RECORDED} 均视为已回滚。 */
    public static boolean isRolledBackStatus(String status) {
        return STATUS_ROLLED_BACK.equals(status) || STATUS_ROLLED_BACK_RECORDED.equals(status);
    }

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"taskId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"待办任务ID（必填）\"},"
            + "\"amount\":{\"type\":\"number\",\"minimum\":0,\"description\":\"单据金额，可空；缺省时从实例变量解析\"},"
            + "\"dryRun\":{\"type\":\"boolean\",\"description\":\"预览模式，默认false；true时零写入零审批\"},"
            + "\"reason\":{\"type\":\"string\",\"maxLength\":200,\"description\":\"直通申请原因，可空，≤200字\"}},"
            + "\"required\":[\"taskId\"],\"additionalProperties\":false}";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final NamedParameterJdbcTemplate jdbc;
    private final WorkflowRuntimeReadStore reader;
    private final ObjectProvider<OaActionGateway> gateways;

    public WorkflowAutoApproveCapability(NamedParameterJdbcTemplate jdbc,
                                         ObjectProvider<OaActionGateway> gateways) {
        this.jdbc = jdbc;
        this.reader = new WorkflowRuntimeReadStore(jdbc);
        this.gateways = gateways;
    }

    /** 审批委派函数：由 server 扩展注入 OaActionGateway 实现；单测可传 Mockito mock。 */
    @FunctionalInterface
    public interface ApprovalExecutor {
        Map<String, Object> approve(Long systemUid, String taskId, String opinion);
    }

    @Override
    public String code() {
        return "workflow.autoapprove.apply";
    }

    @Override
    public String name() {
        return "低风险直通审批";
    }

    @Override
    public String description() {
        return "规则引擎判定 LOW 且满足金额/组织条件时，幂等登记直通记录并委派既有审批服务完成审批；支持 dryRun 预览";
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
        return apply(ctx, args, this::defaultApprove);
    }

    /** 扩展/测试主入口：审批动作由传入的 {@link ApprovalExecutor} 执行，便于事务边界与 Mock 验证。 */
    public Map<String, Object> apply(CapabilityContext ctx, Map<String, Object> args, ApprovalExecutor executor) {
        OaCapabilitySupport.requireTenant(ctx);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        Map<String, Object> a = args == null ? Map.of() : args;

        String taskId = OaCapabilitySupport.str(a, "taskId", true, 64);
        String reason = OaCapabilitySupport.str(a, "reason", false, 200);
        boolean dryRun = WorkflowRouteEvaluateCapability.boolArg(a, "dryRun", false);
        Double argAmount = WorkflowRouteEvaluateCapability.nullableDouble(a, "amount");

        // 1) 只读加载任务：租户一致 + 未删除（状态校验在评估之后，保证输出 schema 字段完整）
        Map<String, Object> task = loadTask(tenantNum, taskId);
        String instanceId = null;
        Map<String, Object> instance = null;
        String formKey = null;
        String applicantId = null;
        if (task != null) {
            instanceId = firstNonBlank(str(task.get("proc_inst_id")), str(task.get("process_instance_id")));
            // T-02：实例归属走统一读层（taskid 指针/签批桥），任务表孤儿数字号仅作回退候选。
            instance = resolveInstance(tenantNum, task, instanceId);
            if (instance != null && str(instance.get("instance_id")) != null) {
                instanceId = str(instance.get("instance_id"));
            }
            formKey = firstNonBlank(str(task.get("proc_def_key")), str(task.get("definition_key")),
                    instance == null ? null : str(instance.get("definition_key")));
            applicantId = instance == null ? null : str(instance.get("start_user_id"));
            if (applicantId == null) {
                applicantId = str(task.get("assignee"));
            }
        }

        // 2) 金额：入参优先，其次实例变量 JSON 解析（任务缺失时仅用入参）
        Double amount = argAmount != null ? argAmount : extractAmount(instance);

        // 3) 策略 + 确定性评估（apply 入参无 riskScore/history/crossOrg/urgent，缺省按 0/false）
        WorkflowRouteEvaluateCapability.LoadedPolicy loaded =
                WorkflowRouteEvaluateCapability.loadPolicy(jdbc, tenantNum, formKey);
        WorkflowRiskRoutingEngine.Policy policy = loaded.policy();
        WorkflowRiskRoutingEngine.Result eval = WorkflowRiskRoutingEngine.evaluate(
                amount, null, null, false, false, policy);
        boolean sampled = WorkflowRiskRoutingEngine.isSampled(taskId, policy.getSamplingRate());

        // 任务不存在/已办：BLOCKED + dataReady=false，零写入（riskLevel 仍为合法枚举）
        if (task == null) {
            return blocked(taskId, null, eval, sampled, false, List.of("TASK_NOT_FOUND"),
                    "任务不存在、已删除、不属于当前租户或已非待办状态，禁止直通：" + taskId);
        }
        Integer taskStatus = asInteger(task.get("status"));
        if (taskStatus == null || (taskStatus != 0 && taskStatus != 1)) {
            return blocked(taskId, null, eval, sampled, false, List.of("TASK_NOT_PENDING"),
                    "任务当前状态 status=" + taskStatus + "，不是待办（0/1），禁止直通");
        }

        Map<String, Object> base = baseOutput(taskId, eval, sampled, policy.getPolicyVersion());
        base.put("dryRun", dryRun);
        base.put("recordId", null);

        // 不具资格：零写入
        if (!eval.isAutoApproveEligible()) {
            base.put("applied", false);
            base.put("decision", DECISION_BLOCKED);
            base.put("blockReasons", eval.getBlockReasons());
            base.put("notice", "不满足低风险直通条件：" + String.join(",", eval.getBlockReasons())
                    + "；请在经典审批页人工办理。");
            base.put("sourceRefs", sourceRefs());
            return base;
        }

        // dryRun：零写入、零审批
        if (dryRun) {
            base.put("applied", false);
            base.put("decision", DECISION_DRY_RUN);
            base.put("blockReasons", List.of());
            base.put("notice", "dryRun 预览：评估通过（" + eval.getRiskLevel() + "），未写直通记录、未执行审批。");
            base.put("sourceRefs", sourceRefs());
            return base;
        }

        // 4) 具资格且非 dryRun：幂等登记记录
        Map<String, Object> existing = loadRecord(tenantNum, taskId);
        String recordId;
        String bypassNonce;
        if (existing != null) {
            String existingStatus = str(existing.get("status"));
            if (STATUS_AUTO_APPROVED.equals(existingStatus)) {
                // 幂等：已直通，直接读回，不重复审批
                return alreadyApplied(existing, eval, policy.getPolicyVersion());
            }
            if (isRolledBackStatus(existingStatus)) {
                base.put("applied", false);
                base.put("decision", DECISION_BLOCKED);
                base.put("blockReasons", List.of("ALREADY_ROLLED_BACK"));
                base.put("recordId", str(existing.get("record_id")));
                base.put("sampled", asBoolean(existing.get("sampled"), sampled));
                base.put("notice", "该任务直通记录已回滚（" + existingStatus
                        + "），不能重复直通；请在经典审批页人工复核。");
                base.put("sourceRefs", sourceRefs());
                return base;
            }
            // PENDING（崩溃重试）：复用原记录继续审批；重新签发一次性 nonce 并落库供网关复核
            recordId = str(existing.get("record_id"));
            String reuseNonce = newNonce();
            attachBypassNonce(tenantNum, recordId, reuseNonce, ctx.userId());
            bypassNonce = reuseNonce;
        } else {
            recordId = UUID.randomUUID().toString().replace("-", "");
            bypassNonce = newNonce();
            insertRecord(tenantNum, recordId, taskId, instanceId, formKey, applicantId, amount,
                    eval, sampled, reason, ctx, bypassNonce);
            Map<String, Object> afterInsert = loadRecord(tenantNum, taskId);
            if (afterInsert != null && STATUS_AUTO_APPROVED.equals(str(afterInsert.get("status")))) {
                // 并发事务已先提交：幂等读回
                return alreadyApplied(afterInsert, eval, policy.getPolicyVersion());
            }
            if (afterInsert != null && isRolledBackStatus(str(afterInsert.get("status")))) {
                return blocked(taskId, recordId, eval, sampled, true,
                        List.of("ALREADY_ROLLED_BACK"), "并发冲突：该任务直通记录已回滚");
            }
        }

        // 5) 委派既有审批领域服务执行一次（意见含策略版本 + 记录 ID，系统账号 0）。
        //    T-01：仅在本调用链 open 受审计直通令牌，网关守卫 + 领域守卫据此放行并做 DB 复核；
        //    令牌在 finally 中清除，绝不泄漏到线程池后续请求。
        String opinion = "系统自动审批：策略 " + policy.getPolicyVersion() + " / 记录 " + recordId
                + "（[自动直通] policyVersion=" + policy.getPolicyVersion()
                + " recordId=" + recordId + " taskId=" + taskId
                + " 规则引擎判定 LOW 且满足直通条件，由系统账号(" + SYSTEM_APPROVER_UID
                + ")经既有审批领域服务完成，非申请人伪造。）";
        Map<String, Object> approvalResult;
        long nowMs = System.currentTimeMillis();
        SystemBypass.BypassToken bypassToken = new SystemBypass.BypassToken(
                tenantNum, taskId, recordId, policy.getPolicyVersion(), bypassNonce,
                nowMs, nowMs + BYPASS_TOKEN_TTL_MS);
        SystemBypass.open(bypassToken);
        try {
            approvalResult = executor.approve(SYSTEM_APPROVER_UID, taskId, opinion);
        } catch (RuntimeException e) {
            // 不伪造成功：异常向上抛，由外层事务回滚记录写入；无外层事务时 PENDING 记录留痕待补偿。
            throw e;
        } finally {
            SystemBypass.clear();
        }

        // 6) 审批结果二次核验：approve 返回后、markApproved 之前必须重新查询 fe_wf_task 当前 status，
        //    不能只信任 approve 的返回内容。
        //    原因（独立审计 W3 严重缺陷·潜伏假成功）：会签门槛
        //    TaskExecutionService#completeTask 在 collabMessage != null 时仅记录会签意见并直接 return，
        //    任务不推进；OaActionGatewayImpl#approveTask 仍可能返回 {success:true, message:collabMessage}。
        //    若直接 markApproved，会出现台账 AUTO_APPROVED 但任务仍停留在待办态的“假成功”。
        //    待办态按同仓库口径为 status IN (0,1)；查不到 status（任务被删/租户不匹配）同样按未推进 fail-closed。
        Integer postApproveStatus = loadTaskStatus(tenantNum, taskId);
        if (postApproveStatus == null || postApproveStatus == 0 || postApproveStatus == 1) {
            throw new IllegalStateException("[workflow.autoapprove.apply] 审批未推进任务（可能为会签仅记录意见或任务状态未变更），"
                    + "未标记 AUTO_APPROVED，请人工在经典流程页处理。taskId=" + taskId + " recordId=" + recordId);
        }

        // 7) 仅当任务已离开待办态（2/3 等已办/驳回/终止状态）才把记录更新为 AUTO_APPROVED
        markApproved(tenantNum, recordId);

        base.put("applied", true);
        base.put("decision", DECISION_AUTO_APPROVED);
        base.put("recordId", recordId);
        base.put("blockReasons", List.of());
        base.put("sampled", sampled);
        base.put("notice", "已由系统账号经既有审批服务自动审批通过（recordId=" + recordId + "）。");
        if (approvalResult != null) {
            base.put("approvalResult", approvalResult);
        }
        base.put("sourceRefs", sourceRefs());
        return base;
    }

    // ==================== 数据访问（仅 W3 新表 + 只读既有表） ====================

    private Map<String, Object> loadTask(long tenantNum, String taskId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT task_id, proc_inst_id, process_instance_id, task_name, assignee, status, "
                        + "del_flag, tenant_id, proc_def_key, definition_key "
                        + "FROM fe_wf_task WHERE task_id = :taskId AND tenant_id = :tenantNum "
                        + "AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1",
                new MapSqlParameterSource("taskId", taskId).addValue("tenantNum", tenantNum));
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 审批后二次核验只读查询：仅取任务当前 {@code status}（契约/审计指定 SQL 口径，
     * 不带 del_flag 过滤，避免审批后任务被软删时误判为“已推进”）。
     *
     * <p>查无此行返回 {@code null}，由调用方按“审批未推进”fail-closed 处理，
     * 绝不允许在状态未知时标记 AUTO_APPROVED。
     */
    private Integer loadTaskStatus(long tenantNum, String taskId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT status FROM fe_wf_task WHERE task_id = :taskId AND tenant_id = :tenantNum",
                new MapSqlParameterSource("taskId", taskId).addValue("tenantNum", tenantNum));
        if (rows.isEmpty()) {
            return null;
        }
        return asInteger(rows.get(0).get("status"));
    }

    /**
     * T-02：经统一读层解析任务所属实例（真实 fe_wf_inst_info 优先，canonical 回退），
     * 并适配本类既有 Map 结构（variables 保持 JSON 字符串供 {@link #extractAmount} 解析）。
     */
    private Map<String, Object> resolveInstance(long tenantNum, Map<String, Object> task, String rawInstanceId) {
        String taskId = str(task.get("task_id"));
        // T-09：本类已 loadTask 拿到任务行，直接走 taskId 反查，避免读层再 SELECT 一次 fe_wf_task。
        WorkflowRuntimeReadStore.RuntimeInstance runtimeInstance = reader.findInstanceByTaskId(
                tenantNum, taskId, str(task.get("proc_inst_id")), str(task.get("process_instance_id")));
        if (runtimeInstance == null && rawInstanceId != null && !rawInstanceId.isBlank()) {
            runtimeInstance = reader.findInstance(tenantNum, rawInstanceId);
        }
        if (runtimeInstance == null) {
            return null;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("instance_id", runtimeInstance.instId());
        row.put("definition_key", runtimeInstance.definitionKey());
        row.put("name", runtimeInstance.name());
        row.put("start_user_id", runtimeInstance.starterUserId());
        row.put("status", runtimeInstance.statusRaw() != null
                ? runtimeInstance.statusRaw() : runtimeInstance.statusToken());
        row.put("variables", runtimeInstance.variablesJson());
        row.put("source_table", runtimeInstance.sourceTable());
        return row;
    }

    private Map<String, Object> loadRecord(long tenantNum, String taskId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT record_id, tenant_id, task_id, instance_id, form_key, applicant_id, amount, "
                        + "risk_level, risk_score, decision, policy_version, sampled, block_reasons, "
                        + "status, reason, created_by, create_time, update_time "
                        + "FROM fe_wf_auto_approve_record WHERE tenant_id = :tenantNum AND task_id = :taskId",
                new MapSqlParameterSource("tenantNum", tenantNum).addValue("taskId", taskId));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void insertRecord(long tenantNum, String recordId, String taskId, String instanceId,
                              String formKey, String applicantId, Double amount,
                              WorkflowRiskRoutingEngine.Result eval, boolean sampled,
                              String reason, CapabilityContext ctx, String bypassNonce) {
        // T-01：created_by 对系统直通台账写 '0'（系统账号标记，网关守卫据此识别）；
        // HITL 确认人保留在 confirmed_by，避免丢失人工授权留痕；bypass_nonce 与线程内令牌绑定。
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("recordId", recordId, Types.VARCHAR)
                .addValue("tenantNum", tenantNum, Types.BIGINT)
                .addValue("taskId", taskId, Types.VARCHAR)
                .addValue("instanceId", instanceId, Types.VARCHAR)
                .addValue("formKey", formKey, Types.VARCHAR)
                .addValue("applicantId", applicantId, Types.VARCHAR)
                .addValue("amount", amount == null ? null : BigDecimal.valueOf(amount), Types.NUMERIC)
                .addValue("riskLevel", eval.getRiskLevel(), Types.VARCHAR)
                .addValue("riskScore", BigDecimal.valueOf(eval.getRiskScore()), Types.NUMERIC)
                .addValue("policyVersion", WorkflowRiskRoutingEngine.POLICY_VERSION, Types.VARCHAR)
                .addValue("sampled", sampled, Types.BOOLEAN)
                .addValue("reason", reason, Types.VARCHAR)
                .addValue("confirmedBy", ctx.userId() == null ? null : String.valueOf(ctx.userId()), Types.VARCHAR)
                .addValue("bypassNonce", bypassNonce, Types.VARCHAR);
        jdbc.update(
                "INSERT INTO fe_wf_auto_approve_record "
                        + "(record_id, tenant_id, task_id, instance_id, form_key, applicant_id, amount, "
                        + "risk_level, risk_score, decision, policy_version, sampled, block_reasons, status, "
                        + "reason, created_by, confirmed_by, bypass_nonce, create_time, update_time) "
                        + "VALUES (:recordId, :tenantNum, :taskId, :instanceId, :formKey, :applicantId, :amount, "
                        + ":riskLevel, :riskScore, 'PENDING', :policyVersion, :sampled, NULL, 'PENDING', "
                        + ":reason, '0', :confirmedBy, :bypassNonce, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) "
                        + "ON CONFLICT (tenant_id, task_id) DO NOTHING", p);
    }

    /** 崩溃重试复用 PENDING 记录时，重新签发一次性 nonce 并绑定到该记录（仅 PENDING 可更新）。 */
    private void attachBypassNonce(long tenantNum, String recordId, String bypassNonce, Long confirmedBy) {
        jdbc.update(
                "UPDATE fe_wf_auto_approve_record SET bypass_nonce = :bypassNonce, "
                        + "confirmed_by = COALESCE(confirmed_by, :confirmedBy), update_time = CURRENT_TIMESTAMP "
                        + "WHERE record_id = :recordId AND tenant_id = :tenantNum AND status = 'PENDING'",
                new MapSqlParameterSource()
                        .addValue("bypassNonce", bypassNonce, Types.VARCHAR)
                        .addValue("confirmedBy", confirmedBy == null ? null : String.valueOf(confirmedBy), Types.VARCHAR)
                        .addValue("recordId", recordId, Types.VARCHAR)
                        .addValue("tenantNum", tenantNum, Types.BIGINT));
    }

    private static String newNonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private void markApproved(long tenantNum, String recordId) {
        jdbc.update(
                "UPDATE fe_wf_auto_approve_record SET decision = :decision, status = :status, "
                        + "update_time = CURRENT_TIMESTAMP "
                        + "WHERE record_id = :recordId AND tenant_id = :tenantNum",
                new MapSqlParameterSource()
                        .addValue("decision", DECISION_AUTO_APPROVED, Types.VARCHAR)
                        .addValue("status", STATUS_AUTO_APPROVED, Types.VARCHAR)
                        .addValue("recordId", recordId, Types.VARCHAR)
                        .addValue("tenantNum", tenantNum, Types.BIGINT));
    }

    // ==================== 输出组装 ====================

    private Map<String, Object> baseOutput(String taskId, WorkflowRiskRoutingEngine.Result eval,
                                           boolean sampled, String policyVersion) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", true);
        out.put("applied", false);
        out.put("dryRun", false);
        out.put("decision", null);
        out.put("recordId", null);
        out.put("taskId", taskId);
        out.put("riskLevel", eval.getRiskLevel());
        out.put("riskScore", eval.getRiskScore());
        out.put("autoApproveEligible", eval.isAutoApproveEligible());
        out.put("blockReasons", new ArrayList<>(eval.getBlockReasons()));
        out.put("sampled", sampled);
        out.put("policyVersion", policyVersion);
        return out;
    }

    private Map<String, Object> blocked(String taskId, String recordId,
                                        WorkflowRiskRoutingEngine.Result eval, boolean sampled,
                                        boolean dataReady, List<String> reasons, String notice) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", dataReady);
        out.put("applied", false);
        out.put("dryRun", false);
        out.put("decision", DECISION_BLOCKED);
        out.put("recordId", recordId);
        out.put("taskId", taskId);
        out.put("riskLevel", eval.getRiskLevel());
        out.put("riskScore", eval.getRiskScore());
        out.put("autoApproveEligible", false);
        out.put("blockReasons", reasons);
        out.put("sampled", sampled);
        out.put("policyVersion", WorkflowRiskRoutingEngine.POLICY_VERSION);
        out.put("notice", notice);
        out.put("sourceRefs", sourceRefs());
        return out;
    }

    private Map<String, Object> alreadyApplied(Map<String, Object> row,
                                               WorkflowRiskRoutingEngine.Result eval, String policyVersion) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", true);
        out.put("applied", true);
        out.put("dryRun", false);
        out.put("decision", DECISION_ALREADY_APPLIED);
        out.put("recordId", str(row.get("record_id")));
        out.put("taskId", str(row.get("task_id")));
        out.put("riskLevel", row.get("risk_level") != null ? str(row.get("risk_level")) : eval.getRiskLevel());
        out.put("riskScore", WorkflowRouteEvaluateCapability.asDouble(row.get("risk_score"), eval.getRiskScore()));
        out.put("autoApproveEligible", true);
        out.put("blockReasons", List.of());
        out.put("sampled", asBoolean(row.get("sampled"), false));
        out.put("policyVersion", row.get("policy_version") != null
                ? str(row.get("policy_version")) : policyVersion);
        out.put("notice", "该任务已存在 AUTO_APPROVED 直通记录，幂等返回原记录，未重复审批。");
        out.put("sourceRefs", sourceRefs());
        return out;
    }

    private List<Map<String, Object>> sourceRefs() {
        return List.of(
                OaCapabilitySupport.sourceRef("route", CODE, "低风险直通（经典审批页）",
                        WorkflowRouteEvaluateCapability.CLASSIC_TASK_ROUTE, null),
                OaCapabilitySupport.sourceRef("table", "fe_wf_auto_approve_record",
                        "直通记录台账", null, "recordId"));
    }

    private Map<String, Object> defaultApprove(Long systemUid, String taskId, String opinion) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("[WORKFLOW_AUTOAPPROVE_GATEWAY_UNAVAILABLE] "
                    + "流程审批网关 OaActionGateway 未装配，无法执行自动直通审批: " + taskId);
        }
        return gateway.approveTask(systemUid, taskId, opinion, null);
    }

    // ==================== 解析工具 ====================

    private static Double extractAmount(Map<String, Object> instance) {
        if (instance == null) {
            return null;
        }
        Object variables = instance.get("variables");
        if (variables == null) {
            return null;
        }
        try {
            JsonNode root = JSON.readTree(String.valueOf(variables));
            if (root == null || !root.isObject()) {
                return null;
            }
            for (String key : new String[] {"amount", "amountValue", "approvedAmount", "money", "金额"}) {
                JsonNode node = root.get(key);
                if (node != null && node.isNumber()) {
                    return node.asDouble();
                }
                if (node != null && node.isTextual()) {
                    String text = node.asText().replaceAll("[^0-9.]", "");
                    if (!text.isEmpty()) {
                        return Double.parseDouble(text);
                    }
                }
            }
        } catch (Exception ignore) {
            // 变量 JSON 不可解析时按无金额处理，由资格拦截（AMOUNT_MISSING），不编造金额
            return null;
        }
        return null;
    }

    private static Integer asInteger(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean asBoolean(Object v, boolean def) {
        if (v == null) {
            return def;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(v));
    }

    private static String str(Object v) {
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
}
