package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * W4「审批后执行消费者」核心服务。
 *
 * <p>职责：
 * <ol>
 *   <li>经统一只读层 {@link WorkflowRuntimeReadStore} 扫描当前租户已完结的真实运行时实例
 *       {@code fe_wf_inst_info} 与关联任务（{@code fe_wf_task} + {@code fe_wf_step_sign_user}
 *       桥接；canonical {@code fe_wf_process_instance} 仅回退），不 UPDATE/INSERT 这些表；</li>
 *   <li>按确定性规则派生下游执行项（台账摘要 / 合同草稿 / 待投递通知登记 / 退回说明）；</li>
 *   <li>以 {@code (tenant_id, idempotency_key)} 唯一键幂等写入新表 {@code fe_wf_post_action}，
 *       {@code ON CONFLICT DO NOTHING}，冲突计入 skipped；每条记录落 DONE 或 FAILED + retries。</li>
 * </ol>
 *
 * <p>诚实边界：通知只登记为「待投递（站内通知记录）」，不声称已送达；合同只生成确定性草稿摘要，
 * 不声称已签署/已外发；台账只登记 JSON 摘要，不写财务/总账系统。
 *
 * <p>T-03（审计 S-04）：FAILED 账本写入必须在独立事务（REQUIRES_NEW）中执行——外层
 * {@code ActionGatewayActionService} 类级 {@code @Transactional} 中 DONE INSERT 失败后 PG 事务
 * 已 aborted，同事务重试 INSERT 必然失败；独立事务提交后再返回 FAILED item。若 FAILED 也失败，
 * 保留并抛出原始异常（suppressed 追加第二次异常），不得掩盖根因。
 *
 * <p>状态取值依据（不得猜）：真实表 {@code fe_wf_inst_info.status} 为 int
 * （0 撤回/1 申请/2 执行中/3 办结/4 取消/5 退回/9 终止/99 孤儿），由
 * {@link WorkflowRuntimeReadStore#mapStatusInt} 统一映射；canonical 回退表为 varchar 枚举，
 * {@link #classifyStatus(String)} 同时兼容字符串与历史数字串。
 */
@Component
public class WorkflowPostApprovalService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowPostApprovalService.class);

    public static final String ACTION_LEDGER = "LEDGER_ENTRY";
    public static final String ACTION_CONTRACT = "CONTRACT_DRAFT";
    public static final String ACTION_NOTIFICATION = "NOTIFICATION";
    public static final String ACTION_RETURN_NOTE = "RETURN_NOTE";

    /** 经典页深链（与 AiRunAppService / AiRunBlockComposer 中流程域 sourceRef 口径一致）。 */
    public static final String ROUTE_MINE = "/workflow/workflow/mine";

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;
    private static final int MAX_DETAIL = 2000;
    private static final int MAX_PAYLOAD = 4000;
    private static final int KEY_MAX_LEN = 160;

    private static final Pattern AMOUNT_KEY = Pattern.compile(
            "(?i)(amount|money|price|fee|budget|cost|totalamount|totalprice|totalfee|totalmoney|sumamount"
                    + "|金额|价款|费用|总额|预算)");
    private static final Pattern AMOUNT_KEY_EXCLUDE = Pattern.compile(
            "(?i)(count|num|qty|quantity|unit|rate|ratio|percent|days?|hours?|id$|code)");
    private static final Pattern CURRENCY_PREFIX = Pattern.compile(
            "(?:¥|￥|RMB|CNY)\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)");
    private static final Pattern CURRENCY_SUFFIX = Pattern.compile(
            "([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*(万元|元)");

    /**
     * 合同类中文关键词严格对齐契约 §2.7 口径：仅“采购 / 合同 / 协议”三个契约语义词。
     * 不得包含泛化的“申请”——年假/请假/报销/用印等几乎所有审批单标题都含“申请”，
     * 纳入会导致 CONTRACT_DRAFT 泛滥（独立审计一般缺陷）。
     */
    private static final List<String> CONTRACT_KEYWORDS = List.of("采购", "合同", "协议");
    /**
     * 英文关键词仅保留与上述中文口径对应的 purchase/procurement/contract/agreement；
     * 已移除 apply/application（同为泛化“申请”语义，会误命中 leave_apply、expense_apply 等定义键）。
     */
    private static final List<String> CONTRACT_KEYWORDS_EN = List.of(
            "purchase", "procurement", "contract", "agreement");

    private static final String INSERT_ACTION_SQL =
            "INSERT INTO fe_wf_post_action "
                    + "(tenant_id, instance_id, task_id, action_type, idempotency_key, status, retries, "
                    + "detail, payload, create_time, update_time) "
                    + "VALUES (:tenantId, :instanceId, :taskId, :actionType, :idempotencyKey, :status, "
                    + ":retries, :detail, :payload, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) "
                    + "ON CONFLICT (tenant_id, idempotency_key) DO NOTHING";

    private static final String SELECT_EXISTING_SQL =
            "SELECT status, retries, detail FROM fe_wf_post_action "
                    + "WHERE tenant_id = :tenantId AND idempotency_key = :idempotencyKey";

    private static final String SELECT_ACTIONS_SQL =
            "SELECT instance_id, action_type, status, retries, detail, idempotency_key, update_time "
                    + "FROM fe_wf_post_action WHERE tenant_id = :tenantNum ";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final NamedParameterJdbcTemplate jdbc;
    private final WorkflowRuntimeReadStore reader;

    /**
     * FAILED 账本独立事务模板（REQUIRES_NEW）。Spring 环境存在 PlatformTransactionManager 时
     * 由 {@link #configureTransactionManager} 注入；纯单测/无事务环境为 null，退化为同线程直接写
     * （生产网关类级事务下必须由 Spring 注入，见 T-03）。
     */
    private TransactionTemplate requiresNewTemplate;

    public WorkflowPostApprovalService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.reader = new WorkflowRuntimeReadStore(jdbc);
    }

    /** 由 Spring 注入事务管理器并构建 REQUIRES_NEW 模板；required=false 兼容无事务环境单测。 */
    @Autowired(required = false)
    public void configureTransactionManager(PlatformTransactionManager transactionManager) {
        if (transactionManager == null) {
            this.requiresNewTemplate = null;
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.requiresNewTemplate = template;
    }

    /** 测试/装配接缝：直接注入 REQUIRES_NEW 模板。 */
    void setRequiresNewTemplateForTest(TransactionTemplate template) {
        this.requiresNewTemplate = template;
    }

    // ==================================================================================
    // 对外入口
    // ==================================================================================

    /**
     * 审批后执行消费：扫描/定位完结实例 → 派生执行项 → 幂等落账。
     * 返回结构对齐契约 §2.7：dispatched / skipped / items / dataReady / notice? / sourceRefs。
     */
    public Map<String, Object> dispatch(long tenantNum, String instanceId, String taskId, Integer limitArg) {
        int limit = clampLimit(limitArg);
        String instId = blankToNull(instanceId);
        String taskIdNorm = blankToNull(taskId);

        List<InstanceRow> instances = loadInstances(tenantNum, instId, taskIdNorm, limit);
        List<Map<String, Object>> items = new ArrayList<>();
        List<Map<String, Object>> sourceRefs = new ArrayList<>();
        List<String> notices = new ArrayList<>();
        int dispatched = 0;
        int skipped = 0;

        if (instances.isEmpty()) {
            Map<String, Object> out = baseDispatchOutput(0, 0, items);
            out.put("dataReady", false);
            out.put("notice", "未查询到当前租户下可消费的已完结流程实例（真实表 fe_wf_inst_info 终态 3/4/5/9，"
                    + "canonical fe_wf_process_instance 仅回退；tenant_id="
                    + tenantNum + "）；请确认实例已办结且未删除，或先在经典流程页完成审批。");
            out.put("sourceRefs", List.of(actionSourceRef("workflow.post.dispatch")));
            return out;
        }

        Map<String, List<TaskRow>> tasksByInstance = loadTasksByInstance(tenantNum, instances);
        int processedInstances = 0;
        for (InstanceRow inst : instances) {
            sourceRefs.add(instanceSourceRef(inst));
            Category category = classifyStatus(inst.status());
            if (category == Category.UNKNOWN) {
                notices.add("实例 " + inst.instanceId() + " 当前状态=" + inst.status()
                        + "，非已完结/无法识别，未派生下游执行项");
                continue;
            }
            processedInstances++;
            List<TaskRow> tasks = tasksByInstance.getOrDefault(inst.instanceId(), List.of());
            List<PostActionDraft> drafts = derive(inst, tasks);
            for (PostActionDraft draft : drafts) {
                PersistResult result = persist(tenantNum, inst, draft);
                items.add(result.item());
                if (result.inserted()) {
                    dispatched++;
                } else {
                    skipped++;
                }
                if ("FAILED".equals(result.item().get("status"))) {
                    notices.add("实例 " + inst.instanceId() + " 的 " + draft.actionType()
                            + " 落账失败，已记 FAILED 与 detail，可在修复后重试（幂等键不重复写入）");
                }
            }
        }

        boolean dataReady = processedInstances > 0 || !items.isEmpty();
        Map<String, Object> out = baseDispatchOutput(dispatched, skipped, items);
        out.put("dataReady", dataReady);
        if (!dataReady) {
            notices.add(0, "查询到的实例均未处于可消费的完结状态，未产生执行项。");
        }
        if (!notices.isEmpty()) {
            out.put("notice", String.join("；", notices));
        }
        if (sourceRefs.isEmpty()) {
            sourceRefs.add(actionSourceRef("workflow.post.dispatch"));
        }
        out.put("sourceRefs", sourceRefs);
        return out;
    }

    /**
     * 执行台账只读查询，返回结构对齐契约 §2.8：
     * count / items / dataReady / notice? / sourceRefs。
     */
    public Map<String, Object> status(long tenantNum, String instanceId, Integer limitArg) {
        int limit = clampLimit(limitArg);
        String instId = blankToNull(instanceId);

        MapSqlParameterSource params = new MapSqlParameterSource("tenantNum", tenantNum)
                .addValue("lim", limit);
        String sql = SELECT_ACTIONS_SQL;
        if (instId != null) {
            sql += "AND instance_id = :instanceId ";
            params.addValue("instanceId", instId);
        }
        sql += "ORDER BY update_time DESC, id DESC LIMIT :lim";

        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
        List<Map<String, Object>> items = new ArrayList<>();
        List<Map<String, Object>> sourceRefs = new ArrayList<>();
        sourceRefs.add(actionSourceRef("workflow.post.status"));
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("instanceId", str(row.get("instance_id")));
            item.put("actionType", str(row.get("action_type")));
            item.put("status", str(row.get("status")));
            item.put("retries", row.get("retries") instanceof Number n ? n.intValue() : 0);
            item.put("detail", str(row.get("detail")));
            item.put("idempotencyKey", str(row.get("idempotency_key")));
            item.put("updatedAt", OaCapabilitySupport.fmtTimestamp(row.get("update_time")));
            items.add(item);
            String iid = str(row.get("instance_id"));
            if (iid != null && sourceRefs.size() <= 20) {
                sourceRefs.add(OaCapabilitySupport.sourceRef("D3WorkflowInstance", iid,
                        null, ROUTE_MINE, null));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put("items", items);
        out.put("dataReady", !items.isEmpty());
        if (items.isEmpty()) {
            out.put("notice", "暂无审批后执行台账记录（fe_wf_post_action）；可先调用 workflow.post.dispatch "
                    + "消费已完结流程实例，或检查租户/实例筛选条件。");
        }
        out.put("sourceRefs", sourceRefs);
        return out;
    }

    // ==================================================================================
    // 实例/任务读取（只读）
    // ==================================================================================

    /**
     * T-02：实例定位/扫描统一走 {@link WorkflowRuntimeReadStore}（真实 fe_wf_inst_info 优先，
     * canonical 回退）。instanceId/taskId 显式定位与终态扫描的分支由 reader 内部处理。
     */
    private List<InstanceRow> loadInstances(long tenantNum, String instanceId, String taskId, int limit) {
        return reader.listTerminalInstances(tenantNum, instanceId, taskId, limit).stream()
                .map(this::toInstanceRow)
                .toList();
    }

    /**
     * T-02：按实例经 taskid 指针 + fe_wf_step_sign_user 桥表加载关联任务（不再用任务表孤儿
     * proc_inst_id/process_instance_id 反查），结果直接按当前实例ID分组。
     */
    private Map<String, List<TaskRow>> loadTasksByInstance(long tenantNum, List<InstanceRow> instances) {
        Map<String, List<TaskRow>> grouped = new LinkedHashMap<>();
        for (InstanceRow inst : instances) {
            List<TaskRow> tasks = new ArrayList<>();
            for (WorkflowRuntimeReadStore.RuntimeTask rt :
                    reader.findTasksByInstance(tenantNum, inst.instanceId())) {
                tasks.add(new TaskRow(
                        rt.taskId(), rt.procInstId(), rt.processInstanceId(), rt.status(),
                        rt.remark(), null));
            }
            if (!tasks.isEmpty()) {
                grouped.put(inst.instanceId(), tasks);
            }
        }
        return grouped;
    }

    private InstanceRow toInstanceRow(WorkflowRuntimeReadStore.RuntimeInstance ri) {
        return new InstanceRow(
                ri.instId(),
                ri.definitionKey(),
                ri.businessKey(),
                ri.name(),
                ri.description(),
                // 保留库内原始状态码/串供 classifyStatus 兼容，同时统一 token 已在 reader 归一
                ri.statusRaw() != null ? ri.statusRaw() : ri.statusToken(),
                ri.starterUserId(),
                ri.variablesJson(),
                null,
                ri.startTime(),
                ri.endTime());
    }

    // ==================================================================================
    // 确定性规则（纯函数，可单测）
    // ==================================================================================

    enum Category {
        /** 审批通过/正常办结。 */
        PASSED,
        /** 被驳回/退回。 */
        REJECTED,
        /** 中止/取消/终止。 */
        ABORTED,
        /** 运行中、挂起、孤儿标记或未知状态：不消费。 */
        UNKNOWN
    }

    /**
     * 实例状态归一化。权威取值见类注释；兼容历史数字串（varchar 列中可能混入）。
     */
    static Category classifyStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return Category.UNKNOWN;
        }
        String s = rawStatus.trim().toUpperCase();
        return switch (s) {
            // fe_wf_process_instance 字符串枚举 + 历史数字串 3=已办结
            case "COMPLETED", "PASSED", "PASS", "APPROVED", "3" -> Category.PASSED;
            // 驳回/退回（实例层无独立驳回态时，RETURNED/5 来自旧运行时口径）
            case "REJECTED", "REJECT", "REFUSED", "RETURNED", "5" -> Category.REJECTED;
            // 中止/取消/终止：TERMINATED=管理员终止，CANCELLED=取消，历史 9/4
            case "TERMINATED", "ABORTED", "CANCELLED", "CANCELED", "9", "4" -> Category.ABORTED;
            // RUNNING / SUSPENDED / 1 / 2 / 99(孤儿清理标记) 等不消费
            default -> Category.UNKNOWN;
        };
    }

    /** 幂等键中的 status 段：取库内原值大写，保证同一实例同一终态稳定。 */
    static String statusToken(String rawStatus) {
        return rawStatus == null ? "UNKNOWN" : rawStatus.trim().toUpperCase();
    }

    /**
     * 依据实例与关联任务派生下游执行项。
     * <ul>
     *   <li>PASSED：有金额 → LEDGER_ENTRY；标题/流程名命中采购/合同/协议（含对应英文词）→ CONTRACT_DRAFT；
     *       一律 NOTIFICATION；</li>
     *   <li>REJECTED/ABORTED：仅 RETURN_NOTE（带理由/状态）。</li>
     * </ul>
     */
    static List<PostActionDraft> derive(InstanceRow inst, List<TaskRow> tasks) {
        Category category = classifyStatus(inst.status());
        List<TaskRow> safeTasks = tasks == null ? List.of() : tasks;
        String latestTaskId = safeTasks.isEmpty() ? null : safeTasks.get(0).taskId();
        String statusToken = statusToken(inst.status());

        if (category == Category.PASSED) {
            List<PostActionDraft> drafts = new ArrayList<>();
            AmountInfo amount = extractAmount(inst.variables(),
                    inst.name(), inst.description(), inst.businessKey());
            if (amount != null) {
                drafts.add(buildLedgerDraft(inst, amount, latestTaskId, statusToken));
            }
            List<String> keywords = matchContractKeywords(inst);
            if (!keywords.isEmpty()) {
                drafts.add(buildContractDraft(inst, keywords, latestTaskId, statusToken));
            }
            drafts.add(buildNotificationDraft(inst, latestTaskId, statusToken));
            return drafts;
        }
        if (category == Category.REJECTED || category == Category.ABORTED) {
            return List.of(buildReturnNoteDraft(inst, safeTasks, category, latestTaskId, statusToken));
        }
        return List.of();
    }

    private static PostActionDraft buildLedgerDraft(InstanceRow inst, AmountInfo amount,
                                                    String taskId, String statusToken) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("instanceId", inst.instanceId());
        summary.put("instanceName", inst.name());
        summary.put("definitionKey", inst.definitionKey());
        summary.put("amount", amount.amount());
        summary.put("currency", "CNY");
        summary.put("amountSource", amount.source());
        summary.put("rawAmount", amount.raw());
        summary.put("ruleRef", "post.ledger.amount.v1");
        summary.put("status", statusToken);
        summary.put("note", "审批通过金额台账摘要（确定性派生，仅登记于 fe_wf_post_action，"
                + "未写入财务/总账系统，不代表已记账）");
        String detail = toJson(summary);
        return new PostActionDraft(ACTION_LEDGER, statusToken, taskId, detail, detail);
    }

    private static PostActionDraft buildContractDraft(InstanceRow inst, List<String> keywords,
                                                      String taskId, String statusToken) {
        String time = OaCapabilitySupport.fmtTimestamp(
                inst.endTime() != null ? inst.endTime() : inst.startTime());
        String detail = "合同草稿摘要（确定性规则生成，仅为草稿产物，尚未签署、盖章或外发）："
                + "《" + nz(inst.name(), inst.instanceId()) + "》"
                + "（流程定义=" + nz(inst.definitionKey(), "-") + "，实例=" + inst.instanceId()
                + "，发起人=" + nz(inst.startUserId(), "-") + "，完结时间=" + nz(time, "-") + "）。"
                + "命中关键词：" + String.join("、", keywords) + "。"
                + "草稿文本：依据该审批通过实例按固定模板生成的合同草稿占位，"
                + "需经人工核对条款并在经典合同/采购流程中正式发起；本记录仅为草稿占位，"
                + "签署、盖章与外发均须在正式合同/采购流程中由人工完成。";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("instanceId", inst.instanceId());
        payload.put("actionType", ACTION_CONTRACT);
        payload.put("matchedKeywords", keywords);
        payload.put("draftOnly", true);
        payload.put("signed", false);
        payload.put("sentExternally", false);
        return new PostActionDraft(ACTION_CONTRACT, statusToken, taskId, detail, toJson(payload));
    }

    private static PostActionDraft buildNotificationDraft(InstanceRow inst, String taskId,
                                                          String statusToken) {
        String time = OaCapabilitySupport.fmtTimestamp(
                inst.endTime() != null ? inst.endTime() : inst.startTime());
        String detail = "消息已登记为待投递（站内通知记录），未对接外部通道，当前仅为待投递登记、尚无送达回执："
                + "接收人=" + nz(inst.startUserId(), "-")
                + "；标题=" + nz(inst.name(), inst.instanceId())
                + "；实例ID=" + inst.instanceId()
                + "；状态=已通过（" + statusToken + "）；完结时间=" + nz(time, "-")
                + "。后续需由站内通知通道实际投递并回写送达状态。";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("instanceId", inst.instanceId());
        payload.put("actionType", ACTION_NOTIFICATION);
        payload.put("channel", "IN_APP_PENDING");
        payload.put("delivered", false);
        payload.put("receiverUserId", inst.startUserId());
        return new PostActionDraft(ACTION_NOTIFICATION, statusToken, taskId, detail, toJson(payload));
    }

    private static PostActionDraft buildReturnNoteDraft(InstanceRow inst, List<TaskRow> tasks,
                                                        Category category, String latestTaskId,
                                                        String statusToken) {
        boolean rejected = category == Category.REJECTED;
        String reason = null;
        String relatedTaskId = latestTaskId;
        if (rejected) {
            // 优先取状态=3（已驳回）任务的办理备注
            for (TaskRow task : tasks) {
                if (task.status() != null && task.status() == 3 && task.remark() != null
                        && !task.remark().isBlank()) {
                    reason = task.remark();
                    relatedTaskId = task.taskId();
                    break;
                }
            }
        }
        if (reason == null && inst.cancelReason() != null && !inst.cancelReason().isBlank()) {
            reason = inst.cancelReason();
        }
        if (reason == null) {
            reason = rejected
                    ? "流程被驳回/退回（实例状态=" + statusToken + "），未取得具体驳回意见"
                    : "流程被中止/取消（实例状态=" + statusToken + "），未取得具体原因";
        }
        String label = rejected ? "驳回/退回" : "中止/取消";
        String detail = "退回说明（" + label + "，实例状态=" + statusToken + "）：" + reason
                + "；实例=" + nz(inst.name(), inst.instanceId()) + "（" + inst.instanceId() + "）"
                + "；关联任务=" + nz(relatedTaskId, "-")
                + "。本记录仅登记退回说明，未向外部通道发送消息。";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("instanceId", inst.instanceId());
        payload.put("actionType", ACTION_RETURN_NOTE);
        payload.put("category", category.name());
        payload.put("reason", reason);
        payload.put("relatedTaskId", relatedTaskId);
        return new PostActionDraft(ACTION_RETURN_NOTE, statusToken, relatedTaskId, detail, toJson(payload));
    }

    /**
     * 幂等键：{@code post:<instanceId>:<actionType>:<status>}，长度 ≤160；
     * 超长时对完整键做确定性哈希收敛，保证同输入同键。
     */
    static String idempotencyKey(String instanceId, String actionType, String statusToken) {
        String key = "post:" + instanceId + ":" + actionType + ":" + statusToken;
        if (key.length() <= KEY_MAX_LEN) {
            return key;
        }
        return "post:" + actionType + ":" + sha256Short(key);
    }

    /**
     * 从实例变量 JSON 与文本字段中确定性提取金额。
     * 优先 variables 内金额语义键（数值/数字串），其次货币符号/单位正则。
     */
    static AmountInfo extractAmount(String variablesJson, String... fallbackTexts) {
        AmountInfo fromJson = extractFromVariables(variablesJson);
        if (fromJson != null) {
            return fromJson;
        }
        String joined = String.join(" ", Arrays.stream(fallbackTexts).filter(s -> s != null).toList());
        return extractFromText(variablesJson == null ? joined : variablesJson + " " + joined);
    }

    private static AmountInfo extractFromVariables(String variablesJson) {
        if (variablesJson == null || variablesJson.isBlank()) {
            return null;
        }
        String trimmed = variablesJson.trim();
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return null;
        }
        try {
            Object root = OBJECT_MAPPER.readValue(trimmed, Object.class);
            return walkAmount(root, "variables");
        } catch (Exception e) {
            // 变量不是合法 JSON 时回退文本正则，不抛异常
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static AmountInfo walkAmount(Object node, String path) {
        if (node instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                String childPath = path + "." + key;
                if (AMOUNT_KEY.matcher(key).find() && !AMOUNT_KEY_EXCLUDE.matcher(key).find()) {
                    BigDecimal value = toBigDecimal(entry.getValue());
                    if (value != null && value.signum() > 0) {
                        return new AmountInfo(value, childPath, String.valueOf(entry.getValue()));
                    }
                }
                AmountInfo nested = walkAmount(entry.getValue(), childPath);
                if (nested != null) {
                    return nested;
                }
            }
        } else if (node instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                AmountInfo nested = walkAmount(list.get(i), path + "[" + i + "]");
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static AmountInfo extractFromText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher prefix = CURRENCY_PREFIX.matcher(text);
        if (prefix.find()) {
            BigDecimal value = parseDecimal(prefix.group(1));
            if (value != null) {
                return new AmountInfo(value, "text.currencyPrefix", prefix.group(1));
            }
        }
        Matcher suffix = CURRENCY_SUFFIX.matcher(text);
        if (suffix.find()) {
            BigDecimal value = parseDecimal(suffix.group(1));
            if (value != null) {
                if ("万元".equals(suffix.group(2))) {
                    value = value.multiply(BigDecimal.valueOf(10000));
                }
                return new AmountInfo(value, "text.currencySuffix", suffix.group(0));
            }
        }
        return null;
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number num) {
            return new BigDecimal(num.toString());
        }
        String s = String.valueOf(value).trim().replace(",", "");
        if (s.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal parseDecimal(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return new BigDecimal(raw.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 标题/流程名/定义键/变量文本命中合同类关键词（中文 + 常见英文定义键）。 */
    static List<String> matchContractKeywords(InstanceRow inst) {
        String haystack = String.join(" ",
                nz(inst.name(), ""), nz(inst.definitionKey(), ""), nz(inst.description(), ""),
                nz(inst.businessKey(), ""), nz(inst.variables(), "")).toLowerCase();
        List<String> matched = new ArrayList<>();
        for (String kw : CONTRACT_KEYWORDS) {
            if (haystack.contains(kw)) {
                matched.add(kw);
            }
        }
        for (String kw : CONTRACT_KEYWORDS_EN) {
            if (haystack.contains(kw) && !matched.contains(kw)) {
                matched.add(kw);
            }
        }
        return matched;
    }

    // ==================================================================================
    // 幂等落账
    // ==================================================================================

    private PersistResult persist(long tenantNum, InstanceRow inst, PostActionDraft draft) {
        String key = idempotencyKey(inst.instanceId(), draft.actionType(), draft.statusToken());
        String detail = cut(draft.detail(), MAX_DETAIL);
        String payload = cut(draft.payload(), MAX_PAYLOAD);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenantId", tenantNum)
                .addValue("instanceId", inst.instanceId())
                .addValue("taskId", draft.taskId())
                .addValue("actionType", draft.actionType())
                .addValue("idempotencyKey", key)
                .addValue("detail", detail)
                .addValue("payload", payload);
        try {
            int rows = jdbc.update(INSERT_ACTION_SQL,
                    params.addValue("status", "DONE").addValue("retries", 0));
            if (rows > 0) {
                Map<String, Object> item = item(inst, draft, key, "DONE", detail);
                return new PersistResult(true, item);
            }
            return conflictResult(tenantNum, inst, draft, key);
        } catch (DataAccessException e) {
            // T-03/S-04：外层 ActionGatewayActionService 类级 @Transactional 中 DONE INSERT 失败后
            // PG 事务已 aborted，同事务重试必失败。FAILED 账本必须走 REQUIRES_NEW 独立事务。
            String failDetail = cut("执行失败（已记 FAILED）：" + rootMessage(e), MAX_DETAIL);
            log.warn("[workflow.post.dispatch] 执行项落账失败 instance={} action={} key={}",
                    inst.instanceId(), draft.actionType(), key, e);
            MapSqlParameterSource failedParams = new MapSqlParameterSource()
                    .addValue("tenantId", tenantNum)
                    .addValue("instanceId", inst.instanceId())
                    .addValue("taskId", draft.taskId())
                    .addValue("actionType", draft.actionType())
                    .addValue("idempotencyKey", key)
                    .addValue("status", "FAILED")
                    .addValue("retries", 1)
                    .addValue("detail", failDetail)
                    .addValue("payload", payload);
            try {
                int failedRows = insertFailedInIndependentTx(failedParams);
                if (failedRows > 0) {
                    return new PersistResult(true, item(inst, draft, key, "FAILED", failDetail));
                }
                return conflictResult(tenantNum, inst, draft, key);
            } catch (DataAccessException e2) {
                // 不掩盖原始异常：第二次失败作为 suppressed 附加后抛出首次异常 e。
                log.error("[workflow.post.dispatch] FAILED 账本也无法写入 instance={} key={}",
                        inst.instanceId(), key, e2);
                e.addSuppressed(e2);
                throw e;
            }
        }
    }

    /**
     * 在 REQUIRES_NEW 独立事务中写 FAILED 账本；无事务管理器（纯单测/非 Spring 装配）时退化为
     * 同线程直接执行。生产环境由 {@link #configureTransactionManager} 注入模板。
     */
    private int insertFailedInIndependentTx(MapSqlParameterSource params) {
        TransactionTemplate template = this.requiresNewTemplate;
        if (template == null) {
            return jdbc.update(INSERT_ACTION_SQL, params);
        }
        return template.execute(status -> jdbc.update(INSERT_ACTION_SQL, params));
    }

    private PersistResult conflictResult(long tenantNum, InstanceRow inst, PostActionDraft draft,
                                         String key) {
        Map<String, Object> existing = null;
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(SELECT_EXISTING_SQL,
                    new MapSqlParameterSource("tenantId", tenantNum).addValue("idempotencyKey", key));
            if (!rows.isEmpty()) {
                existing = rows.get(0);
            }
        } catch (DataAccessException e) {
            log.warn("[workflow.post.dispatch] 冲突后回读台账失败 key={}", key, e);
        }
        String status = existing == null ? "DONE" : str(existing.get("status"));
        String detail = existing == null ? draft.detail() : str(existing.get("detail"));
        return new PersistResult(false, item(inst, draft, key, status, detail));
    }

    private static Map<String, Object> item(InstanceRow inst, PostActionDraft draft, String key,
                                             String status, String detail) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("instanceId", inst.instanceId());
        item.put("actionType", draft.actionType());
        item.put("status", status);
        item.put("idempotencyKey", key);
        item.put("detail", detail);
        return item;
    }

    // ==================================================================================
    // 输出组装与工具
    // ==================================================================================

    private static Map<String, Object> baseDispatchOutput(int dispatched, int skipped,
                                                           List<Map<String, Object>> items) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dispatched", dispatched);
        out.put("skipped", skipped);
        out.put("items", items);
        return out;
    }

    private static Map<String, Object> instanceSourceRef(InstanceRow inst) {
        return OaCapabilitySupport.sourceRef("D3WorkflowInstance", inst.instanceId(),
                inst.name(), ROUTE_MINE, null);
    }

    private static Map<String, Object> actionSourceRef(String actionCode) {
        return OaCapabilitySupport.sourceRef("workflowAction", actionCode,
                "审批后执行消费者", ROUTE_MINE, null);
    }

    private static int clampLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        return Math.max(1, Math.min(MAX_LIMIT, limit));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String nz(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static String rootMessage(Throwable e) {
        Throwable cur = e;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur.getMessage() == null ? cur.getClass().getSimpleName() : cur.getMessage();
    }

    private static String sha256Short(String input) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(48);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
                if (sb.length() >= 48) {
                    break;
                }
            }
            return sb.toString();
        } catch (Exception e) {
            // SHA-256 为 JDK 内置，理论不可达；退化用 hashCode 保证确定性
            return Integer.toHexString(input.hashCode());
        }
    }

    private static String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("确定性摘要序列化失败", e);
        }
    }

    // ==================================================================================
    // 内部数据载体
    // ==================================================================================

    record InstanceRow(String instanceId, String definitionKey, String businessKey, String name,
                       String description, String status, String startUserId, String variables,
                       String cancelReason, LocalDateTime startTime, LocalDateTime endTime) {
    }

    record TaskRow(String taskId, String procInstId, String processInstanceId, Integer status,
                   String remark, LocalDateTime endTime) {
    }

    record AmountInfo(BigDecimal amount, String source, String raw) {
    }

    record PostActionDraft(String actionType, String statusToken, String taskId,
                           String detail, String payload) {
    }

    private record PersistResult(boolean inserted, Map<String, Object> item) {
    }
}
