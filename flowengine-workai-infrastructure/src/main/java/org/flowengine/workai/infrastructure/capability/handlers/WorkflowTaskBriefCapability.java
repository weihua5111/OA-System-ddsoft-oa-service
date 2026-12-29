package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * {@code workflow.task.brief} 审批一页式摘要能力（W2，只读）。
 *
 * <p>数据经统一只读层 {@link WorkflowRuntimeReadStore} 来自真实运行时表
 * {@code fe_wf_task} + {@code fe_wf_inst_info}（任务↔实例通过 {@code inst_info.taskid}
 * 与 {@code fe_wf_step_sign_user} 桥接；canonical {@code fe_wf_process_instance} 仅回退），
 * 租户显式隔离；复用 {@link WorkflowPrecheckRules} 同一套预审规则。
 * 权限仅限任务办理人（assignee）、流程发起人（starter）或管理员。
 * 任务不存在返回 dataReady=false 空壳（不抛异常）；无权访问抛
 * {@link IllegalArgumentException}（契约 §2.3 原文案）。
 *
 * <p>T-02 诚实降级：实例存在但无任何表单变量（真实库当前多数实例如此）时
 * {@code dataReady=false} 并给中文 notice，不编造金额。
 */
@Component
public class WorkflowTaskBriefCapability implements WaCapabilityHandler {

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"taskId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"流程任务ID（fe_wf_task.task_id）\"}"
            + "},\"required\":[\"taskId\"],\"additionalProperties\":false}";

    private final WorkflowRuntimeReadStore reader;

    public WorkflowTaskBriefCapability(NamedParameterJdbcTemplate jdbc) {
        this.reader = new WorkflowRuntimeReadStore(jdbc);
    }

    @Override
    public String code() {
        return "workflow.task.brief";
    }

    @Override
    public String name() {
        return "审批摘要";
    }

    @Override
    public String description() {
        return "按任务ID汇总任务/实例真实字段、预审结论、相似历史与确定性审批建议，附完整证据链；仅办理人、发起人或管理员可查看";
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
        Map<String, Object> a = args == null ? Map.of() : args;
        String taskId = OaCapabilitySupport.str(a, "taskId", true, 64);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);

        WorkflowRuntimeReadStore.RuntimeTask task = reader.findTask(tenantNum, taskId);
        if (task == null) {
            return notFoundShell(taskId, tenantNum);
        }

        String uid = OaCapabilitySupport.userId(ctx);
        String assignee = task.assignee();
        // 任务表上的 process_instance_id/proc_inst_id 在真实库多为孤儿数字号，仅作展示候选；
        // 真正的实例归属由 reader 经 taskid 指针/签批桥解析。
        String rawInstCandidate = firstNonBlank(task.procInstId(), task.processInstanceId());

        WorkflowRuntimeReadStore.RuntimeInstance instance =
                reader.findInstanceByTask(tenantNum, task);
        String instId = instance != null ? instance.instId() : rawInstCandidate;
        String starter = instance == null ? null : instance.starterUserId();

        // R3：办理人判定不能只看 fe_wf_task.assignee（真实库该列全 NULL），必须认签批桥
        // fe_wf_step_sign_user(task_id, user_id, 租户 varchar 多形态)；assignee/发起人/管理员保留。
        boolean handler = !uid.equals(assignee) && reader.isTaskHandler(tenantNum, taskId, uid);
        boolean allowed = ctx.admin()
                || uid.equals(assignee)
                || (starter != null && uid.equals(starter))
                || handler;
        if (!allowed) {
            throw new IllegalArgumentException("[workflow.task.brief] 无权查看该任务");
        }

        // ---- 真实字段提取与变量解析 ----
        String taskName = task.taskName();
        String instanceName = instance == null ? null : instance.name();
        String title = firstNonBlank(instanceName, taskName);
        String formKey = firstNonBlank(
                instance == null ? null : instance.definitionKey(),
                task.definitionKey(), task.procDefKey());
        String businessType = firstNonBlank(task.businessType(), formKey);
        String instanceStatus = instance == null ? null : instance.statusToken();
        String taskCreateTime = OaCapabilitySupport.fmtTimestamp(task.createTime());

        String variablesRaw = instance == null ? null
                : (instance.variablesJson() != null ? instance.variablesJson() : instance.stepFormInfo());
        Map<String, Object> variables = instance == null ? new LinkedHashMap<>()
                : (instance.variables() != null ? instance.variables()
                        : WorkflowPrecheckCapability.parseVariables(variablesRaw));
        boolean variablesPresent = variables != null && !variables.isEmpty();
        boolean variablesBroken = variablesRaw != null && !variablesRaw.isBlank()
                && !variablesPresent
                && WorkflowPrecheckCapability.parseVariables(variablesRaw).isEmpty();
        Double amount = WorkflowPrecheckCapability.extractAmount(variables);
        Double budgetLimit = WorkflowPrecheckCapability.firstDouble(variables,
                WorkflowPrecheckCapability.BUDGET_KEYS);
        Double invoiceAmount = WorkflowPrecheckCapability.parseAmount(variables.get("invoiceAmount"));
        Double orderAmount = WorkflowPrecheckCapability.parseAmount(variables.get("orderAmount"));
        Double contractAmount = WorkflowPrecheckCapability.parseAmount(variables.get("contractAmount"));

        // ---- 历史：拆分 / 重复（同申请人）+ 相似实例（同租户同流程或标题） ----
        boolean historyExecuted = tenantNum >= 0;
        WorkflowPrecheckRules.PrecheckInput input = new WorkflowPrecheckRules.PrecheckInput()
                .formKey(formKey)
                .title(title)
                .amount(amount)
                .formData(variables)
                .budgetLimit(budgetLimit)
                .threeway(invoiceAmount, orderAmount, contractAmount);

        String formKeyNotice = null;
        String resolvedDefinitionKey = null;
        if (historyExecuted && starter != null && formKey != null) {
            WorkflowRuntimeReadStore.FormKeyResolution resolution =
                    reader.resolveFormKey(tenantNum, formKey);
            if (resolution.resolved()) {
                resolvedDefinitionKey = resolution.definitionKey();
                List<WorkflowRuntimeReadStore.HistoryRow> splitRows =
                        reader.findSplitHistory(tenantNum, starter, resolvedDefinitionKey, 7, instId, 200);
                double splitTotal = 0d;
                int splitCount = 0;
                for (WorkflowRuntimeReadStore.HistoryRow row : splitRows) {
                    Double histAmount = WorkflowPrecheckCapability.extractAmount(
                            WorkflowPrecheckCapability.parseVariables(row.variablesJson()));
                    if (histAmount != null) {
                        splitTotal += histAmount;
                        splitCount++;
                    }
                }
                input.splitHistory(true,
                        java.math.BigDecimal.valueOf(splitTotal)
                                .setScale(2, java.math.RoundingMode.HALF_UP).doubleValue(),
                        splitCount);
            } else {
                formKeyNotice = resolution.notice();
            }
        }
        if (historyExecuted && starter != null && title != null && amount != null && amount > 0d) {
            List<WorkflowRuntimeReadStore.HistoryRow> dupRows =
                    reader.findDuplicateHistory(tenantNum, starter, title, 30, instId, 200);
            List<WorkflowPrecheckRules.HistoryMatch> matches = new ArrayList<>();
            for (WorkflowRuntimeReadStore.HistoryRow row : dupRows) {
                Double histAmount = WorkflowPrecheckCapability.extractAmount(
                        WorkflowPrecheckCapability.parseVariables(row.variablesJson()));
                if (histAmount != null && Math.abs(histAmount - amount) <= 0.005d) {
                    matches.add(new WorkflowPrecheckRules.HistoryMatch(
                            row.instanceId(), row.name(), histAmount, row.statusToken()));
                }
            }
            input.duplicateHistory(true, matches);
        }

        WorkflowRuntimeReadStore.SimilarStats similar = reader.findSimilar(
                tenantNum, resolvedDefinitionKey, title, instId, 3);

        WorkflowPrecheckRules.PrecheckResult precheck = WorkflowPrecheckRules.evaluate(input);

        // ---- 风险点（全部来自真实检查结果或历史统计） ----
        List<Map<String, Object>> riskPoints = new ArrayList<>();
        for (WorkflowPrecheckRules.Check c : precheck.checks) {
            if (WorkflowPrecheckRules.FAIL.equals(c.result) || WorkflowPrecheckRules.WARN.equals(c.result)) {
                Map<String, Object> rp = new LinkedHashMap<>();
                rp.put("level", WorkflowPrecheckRules.FAIL.equals(c.result)
                        ? WorkflowPrecheckRules.LEVEL_HIGH : WorkflowPrecheckRules.LEVEL_MEDIUM);
                rp.put("title", c.name + "：" + c.detail);
                rp.put("evidenceRef", "rule:" + c.evidence.ruleRef);
                riskPoints.add(rp);
            }
        }
        if (similar.abnormalRatio() >= 0.5d && similar.total() >= 3) {
            Map<String, Object> rp = new LinkedHashMap<>();
            rp.put("level", WorkflowPrecheckRules.LEVEL_MEDIUM);
            rp.put("title", "近 30 天相似实例中取消/退回/终止类占比偏高："
                    + similar.abnormal() + "/" + similar.total() + "（按实例状态近似统计，非审批结论）");
            rp.put("evidenceRef", "history:fe_wf_inst_info.status");
            riskPoints.add(rp);
        }
        // INCOMPLETE（全部检查 UNAVAILABLE）时必须至少给出一条 MEDIUM 风险点，
        // 避免 UNKNOWN 被前端误映射为 LOW 或风险点列表为空。
        int unavailableCheckCount = 0;
        for (WorkflowPrecheckRules.Check c : precheck.checks) {
            if (WorkflowPrecheckRules.UNAVAILABLE.equals(c.result)) {
                unavailableCheckCount++;
            }
        }
        if (WorkflowPrecheckRules.VERDICT_INCOMPLETE.equals(precheck.verdict)) {
            Map<String, Object> rp = new LinkedHashMap<>();
            rp.put("level", WorkflowPrecheckRules.LEVEL_MEDIUM);
            rp.put("title", "预审未完成：核心检查数据缺失（已执行通过 0 项，UNAVAILABLE "
                    + unavailableCheckCount + " 项），结论不得作为通过依据，请补齐金额/表单数据后复审");
            rp.put("evidenceRef", "rule:precheck.aggregate.v1");
            riskPoints.add(rp);
        }

        // ---- 建议（确定性规则，不调用模型；不执行审批） ----
        WorkflowPrecheckRules.Check amountValidCheck = precheck.find("amount.valid");
        boolean coreAmountReady = amountValidCheck != null
                && !WorkflowPrecheckRules.UNAVAILABLE.equals(amountValidCheck.result);
        boolean historyAvailable = tenantNum >= 0 && (formKey != null || title != null);
        Recommendation recommendation = buildRecommendation(
                precheck, similar, coreAmountReady, historyExecuted, unavailableCheckCount);
        recommendation.confidence = confidence(true, instance != null, variablesPresent,
                amount != null, historyAvailable, coreAmountReady);

        // ---- 证据链 ----
        List<Map<String, Object>> evidenceRefs = buildEvidenceRefs(taskId, task, instId, instance,
                title, amount, variables, precheck, similar);

        Map<String, Object> taskOut = new LinkedHashMap<>();
        taskOut.put("taskId", taskId);
        taskOut.put("taskName", taskName);
        taskOut.put("processInstanceId", instId);
        taskOut.put("instanceName", instanceName);
        taskOut.put("businessType", businessType);
        taskOut.put("applicant", starter);
        taskOut.put("createTime", taskCreateTime);

        Map<String, Object> precheckBrief = new LinkedHashMap<>();
        precheckBrief.put("verdict", precheck.verdict);
        precheckBrief.put("riskScore", precheck.riskScore);
        precheckBrief.put("riskLevel", precheck.riskLevel);
        precheckBrief.put("summary", precheck.summary);

        Map<String, Object> historySimilar = new LinkedHashMap<>();
        historySimilar.put("count", similar.total());
        // 无条件标注近似口径：该统计仅按实例状态（4/5/9 异常类）近似，
        // 不是审批通过率/驳回率结论，前端不得渲染成比率指标。
        historySimilar.put("approximate", true);
        historySimilar.put("notice",
                "基于真实实例表 fe_wf_inst_info 状态（取消/退回/终止视为异常）近似统计，非审批通过率/驳回率结论");

        List<Map<String, Object>> samples = new ArrayList<>();
        for (WorkflowRuntimeReadStore.HistoryRow row : similar.samples()) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("title", row.name());
            Double sampleAmount = WorkflowPrecheckCapability.extractAmount(
                    WorkflowPrecheckCapability.parseVariables(row.variablesJson()));
            s.put("amount", sampleAmount);
            s.put("result", mapInstanceStatus(row.statusToken()));
            samples.add(s);
        }
        historySimilar.put("samples", samples);

        String oneLine = buildOneLine(taskName, amount, precheck, similar, recommendation);
        String what = buildWhat(taskId, taskName, instId, instanceName, businessType, starter,
                instanceStatus, amount, precheck);

        Map<String, Object> brief = new LinkedHashMap<>();
        brief.put("oneLine", oneLine);
        brief.put("what", what);
        brief.put("amount", amount);
        brief.put("riskPoints", riskPoints);
        brief.put("precheck", precheckBrief);
        brief.put("historySimilar", historySimilar);
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("suggest", recommendation.suggest);
        rec.put("reason", recommendation.reason);
        rec.put("confidence", recommendation.confidence);
        brief.put("recommendation", rec);
        brief.put("evidenceRefs", evidenceRefs);

        List<Map<String, Object>> sourceRefs = new ArrayList<>();
        sourceRefs.add(OaCapabilitySupport.sourceRef("task", taskId,
                taskName == null ? "流程任务" : taskName, "/workflow/workflow/task", null));
        if (instId != null) {
            sourceRefs.add(OaCapabilitySupport.sourceRef("instance", instId,
                    instanceName == null ? "流程实例" : instanceName, "/workflow/workflow/task", null));
        }

        List<String> notices = new ArrayList<>();
        if (instance == null) {
            notices.add("未通过 taskid 指针/签批桥表关联到流程实例（任务候选号 " + rawInstCandidate
                    + " 在真实表中可能为孤儿数字号），申请人、流程变量与历史统计缺失，摘要仅基于任务表。");
        } else if (variablesBroken) {
            notices.add("流程实例 variables/step_form_info 不是合法 JSON，金额等表单字段未解析，"
                    + "相关检查按数据缺失处理，dataReady=false。");
        } else if (!variablesPresent) {
            notices.add("实例 " + instance.instId() + " 无可用表单变量（variables 为空，step_form_info/"
                    + "fe_frm_fd_* 动态分表均无数据），金额等表单字段缺失，dataReady=false；"
                    + "本次摘要不得作为审批通过依据。");
        }
        if (formKeyNotice != null) {
            notices.add(formKeyNotice);
        }
        if (!historyExecuted) {
            notices.add("租户上下文异常（tenant_id 非数字），未执行历史统计。");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        // T-02：任务+实例+可用业务变量均就绪才 dataReady=true；无 variables 时 false 且 notice 非空。
        out.put("dataReady", instance != null && variablesPresent);
        out.put("task", taskOut);
        out.put("brief", brief);
        if (!notices.isEmpty()) {
            out.put("notice", String.join(" ", notices));
        }
        out.put("sourceRefs", sourceRefs);
        return out;
    }

    // ------------------------------------------------------------------
    // 未找到空壳 / 建议 / 证据
    // ------------------------------------------------------------------

    private Map<String, Object> notFoundShell(String taskId, long tenantNum) {
        Map<String, Object> taskOut = new LinkedHashMap<>();
        taskOut.put("taskId", taskId);
        taskOut.put("taskName", null);
        taskOut.put("processInstanceId", null);
        taskOut.put("instanceName", null);
        taskOut.put("businessType", null);
        taskOut.put("applicant", null);
        taskOut.put("createTime", null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", false);
        out.put("task", taskOut);
        out.put("brief", null);
        out.put("notice", "未查询到任务 " + taskId
                + "（可能不存在、已删除或不属于当前租户 tenantNum=" + tenantNum + "），请在流程中心核对任务ID。");
        out.put("sourceRefs", List.of(OaCapabilitySupport.sourceRef("query", "workflow.task.brief",
                "审批摘要", "/workflow/workflow/task", null)));
        return out;
    }

    private Recommendation buildRecommendation(WorkflowPrecheckRules.PrecheckResult precheck,
                                               WorkflowRuntimeReadStore.SimilarStats similar,
                                               boolean coreAmountReady,
                                               boolean historyExecuted,
                                               int unavailableCheckCount) {
        List<String> hardRefs = new ArrayList<>();
        List<String> warnRefs = new ArrayList<>();
        for (WorkflowPrecheckRules.Check c : precheck.checks) {
            if (WorkflowPrecheckRules.FAIL.equals(c.result)) {
                hardRefs.add(c.code + "(" + c.evidence.ruleRef + ")");
            } else if (WorkflowPrecheckRules.WARN.equals(c.result)) {
                warnRefs.add(c.code + "(" + c.evidence.ruleRef + ")");
            }
        }
        boolean historyAbnormal = warnRefs.stream().anyMatch(w ->
                w.startsWith("duplicate.recent") || w.startsWith("split.suspicion"))
                || (similar.total() >= 3 && similar.abnormalRatio() >= 0.5d);

        String suggest;
        String reason;
        if (WorkflowPrecheckRules.VERDICT_BLOCK.equals(precheck.verdict)) {
            boolean hardRule = hardRefs.stream().anyMatch(h ->
                    h.startsWith("amount.threshold") || h.startsWith("budget.limit")
                            || h.startsWith("threeway.match") || h.startsWith("supplier.blacklist")
                            || h.startsWith("relatedParty"));
            if (hardRule) {
                suggest = "REJECT";
                reason = "预审存在硬性不通过项：" + String.join("、", hardRefs)
                        + "；建议驳回或不予通过，最终审批决定须在经典流程页人工作出，本摘要不执行审批。";
            } else {
                suggest = "REVIEW";
                reason = "预审结论为 BLOCK：" + String.join("、", hardRefs)
                        + "；需人工复核证据后决定驳回或补正。";
            }
        } else if (WorkflowPrecheckRules.VERDICT_INCOMPLETE.equals(precheck.verdict)) {
            // 零数据审批单不得显示“通过/建议批准”：统一 REVIEW 并明确不得作为 APPROVE 依据。
            suggest = "REVIEW";
            reason = "预审未完成（已执行通过 0 项，UNAVAILABLE " + unavailableCheckCount
                    + " 项），不得据此给出 APPROVE 建议；请补齐金额/表单数据后复审；"
                    + "最终审批决定须在经典流程页人工作出。";
        } else if (WorkflowPrecheckRules.VERDICT_PASS.equals(precheck.verdict)
                && coreAmountReady && historyExecuted && !historyAbnormal) {
            suggest = "APPROVE";
            reason = "预审全部已执行检查为 PASS，核心金额检查已完成，历史统计已执行，"
                    + "且近 30 天相似历史无重复/拆分异常或高取消占比；"
                    + "建议进入人工审批（APPROVE 仅为建议，不替代审批人操作）。";
        } else {
            suggest = "REVIEW";
            List<String> parts = new ArrayList<>();
            if (!warnRefs.isEmpty()) {
                parts.add("警告项 " + String.join("、", warnRefs));
            }
            if (similar.total() >= 3 && similar.abnormalRatio() >= 0.5d) {
                parts.add("相似实例取消/退回/终止占比 " + similar.abnormal() + "/" + similar.total());
            }
            if (!coreAmountReady) {
                parts.add("核心金额检查未完成（amount.valid=UNAVAILABLE）");
            }
            if (!historyExecuted) {
                parts.add("历史统计未执行（租户上下文异常）");
            }
            if (parts.isEmpty()) {
                parts.add("预审结论为 PASS 但 APPROVE 前置条件未全部满足");
            }
            reason = "预审存在需人工核实的风险：" + String.join("；", parts)
                    + "；建议 REVIEW 并核对证据链后再审批。";
        }

        Recommendation r = new Recommendation();
        r.suggest = suggest;
        r.reason = reason;
        return r;
    }

    /** 结合实例行与变量解析结果计算 0..1 证据完整度（确定性加权，不使用模型）。 */
    static double confidence(boolean taskFound, boolean instanceFound, boolean variablesParsed,
                             boolean amountPresent, boolean historyExecuted, boolean coreAmountReady) {
        double c = 0.30d;
        if (taskFound) {
            c += 0.10d;
        }
        if (instanceFound) {
            c += 0.10d;
        }
        if (variablesParsed) {
            c += 0.15d;
        }
        if (amountPresent) {
            c += 0.15d;
        }
        if (historyExecuted) {
            c += 0.10d;
        }
        if (coreAmountReady) {
            c += 0.10d;
        }
        return Math.round(Math.min(1d, c) * 100d) / 100d;
    }

    private static final class Recommendation {
        String suggest;
        String reason;
        double confidence;
    }

    private List<Map<String, Object>> buildEvidenceRefs(String taskId,
                                                        WorkflowRuntimeReadStore.RuntimeTask task,
                                                        String instId,
                                                        WorkflowRuntimeReadStore.RuntimeInstance instance,
                                                        String title, Double amount,
                                                        Map<String, Object> variables,
                                                        WorkflowPrecheckRules.PrecheckResult precheck,
                                                        WorkflowRuntimeReadStore.SimilarStats similar) {
        List<Map<String, Object>> refs = new ArrayList<>();
        addFieldRef(refs, "fe_wf_task.task_id", "任务ID", taskId);
        addFieldRef(refs, "fe_wf_task.task_name", "任务名称", task.taskName());
        addFieldRef(refs, "fe_wf_task.assignee", "办理人", task.assignee());
        addFieldRef(refs, "fe_wf_task.proc_inst_id", "任务实例候选号(孤儿号风险)", task.procInstId());
        addFieldRef(refs, "fe_wf_task.status", "任务状态码",
                task.status() == null ? null : String.valueOf(task.status()));
        addFieldRef(refs, "fe_wf_task.business_type", "业务类型", task.businessType());
        addFieldRef(refs, "fe_wf_task.create_time", "任务到达时间",
                OaCapabilitySupport.fmtTimestamp(task.createTime()));
        if (instance != null) {
            addFieldRef(refs, "fe_wf_inst_info.inst_id", "实例ID", instance.instId());
            addFieldRef(refs, "fe_wf_inst_info.name", "实例标题", instance.name());
            addFieldRef(refs, "fe_wf_inst_info.starter", "发起人", instance.starterUserId());
            addFieldRef(refs, "fe_wf_inst_info.status", "实例状态",
                    WorkflowRuntimeReadStore.statusLabel(instance.statusToken()));
            addFieldRef(refs, "fe_wf_inst_info.taskid", "当前任务指针", instance.currentTaskId());
            if (amount != null) {
                addFieldRef(refs, "fe_wf_inst_info.step_form_info/fe_frm_fd_*.amount", "变量金额",
                        WorkflowPrecheckRules.formatAmount(amount));
            }
        }
        for (WorkflowPrecheckRules.Check c : precheck.checks) {
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", "rule");
            ref.put("ref", c.evidence.ruleRef);
            ref.put("label", c.name);
            ref.put("value", c.result + "：" + c.detail);
            refs.add(ref);
        }
        for (WorkflowRuntimeReadStore.HistoryRow row : similar.samples()) {
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", "history");
            ref.put("ref", "fe_wf_inst_info:" + row.instanceId());
            ref.put("label", row.name());
            Double sampleAmount = WorkflowPrecheckCapability.extractAmount(
                    WorkflowPrecheckCapability.parseVariables(row.variablesJson()));
            ref.put("value", WorkflowRuntimeReadStore.statusLabel(row.statusToken())
                    + (sampleAmount == null ? "" : " / " + WorkflowPrecheckRules.formatAmount(sampleAmount) + " 元"));
            refs.add(ref);
        }
        Map<String, Object> policy = new LinkedHashMap<>();
        policy.put("type", "policy");
        policy.put("ref", "precheck.amount.threshold.v1");
        policy.put("label", "金额审批阈值策略");
        policy.put("value", "≤5,000 PASS；(5,000,50,000] WARN 部门负责人；(50,000,500,000] WARN+加签；>500,000 FAIL");
        refs.add(policy);
        return refs;
    }

    private static void addFieldRef(List<Map<String, Object>> refs, String field, String label, String value) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", "field");
        ref.put("ref", field);
        ref.put("label", label);
        ref.put("value", value == null ? "" : value);
        refs.add(ref);
    }

    private String buildOneLine(String taskName, Double amount,
                                 WorkflowPrecheckRules.PrecheckResult precheck,
                                 WorkflowRuntimeReadStore.SimilarStats similar,
                                 Recommendation recommendation) {
        String amountText = amount == null ? "金额缺失" : WorkflowPrecheckRules.formatAmount(amount) + " 元";
        return "任务「" + (taskName == null ? "未命名任务" : taskName) + "」" + amountText
                + "；预审 " + precheck.verdict + "（风险分 " + precheck.riskScore
                + "/" + precheck.riskLevel + "）；近 30 天相似实例 " + similar.total()
                + " 条；建议 " + recommendation.suggest + "。";
    }

    private String buildWhat(String taskId, String taskName, String instId, String instanceName,
                             String businessType, String applicant, String instanceStatus,
                             Double amount, WorkflowPrecheckRules.PrecheckResult precheck) {
        StringBuilder sb = new StringBuilder();
        sb.append("任务 ").append(taskId).append("（").append(taskName == null ? "无任务名" : taskName).append("）");
        if (instId != null) {
            sb.append("，关联实例 ").append(instId);
            if (instanceName != null) {
                sb.append("「").append(instanceName).append("」");
            }
        }
        sb.append("；业务类型：").append(businessType == null ? "未提供" : businessType);
        sb.append("；发起人：").append(applicant == null ? "未取得" : applicant);
        sb.append("；实例状态：").append(instanceStatus == null ? "未取得"
                : WorkflowRuntimeReadStore.statusLabel(instanceStatus));
        sb.append("；金额：").append(amount == null ? "变量中未解析到金额"
                : WorkflowPrecheckRules.formatAmount(amount) + " 元");
        sb.append("。预审摘要：").append(precheck.summary);
        return sb.toString();
    }

    /** 实例状态展示：统一走 reader 的 int→token→中文映射，兼容历史英文状态串。 */
    static String mapInstanceStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        return WorkflowRuntimeReadStore.statusLabel(status);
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
