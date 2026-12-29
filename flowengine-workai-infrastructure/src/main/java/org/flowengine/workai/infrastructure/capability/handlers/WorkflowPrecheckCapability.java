package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@code workflow.precheck} 流程智能预审能力（W2，只读）。
 *
 * <p>读取入参 formData/amount/title/formKey，经统一只读层 {@link WorkflowRuntimeReadStore}
 * 查询真实运行时表（{@code fe_wf_inst_info} 等，canonical {@code fe_wf_process_instance} 仅回退）
 * 组装近 7 天拆分历史与近 30 天重复历史（严格租户隔离 + 当前申请人），随后委派
 * {@link WorkflowPrecheckRules} 纯规则引擎计算；本类不做任何模型调用、不写库。
 *
 * <p>T-04：入参 {@code formKey} 是表单 key（如 {@code fd_2}），不是 {@code definition_key}；
 * 先经 reader 归一到流程定义 key，无法解析时拆分历史保持 UNAVAILABLE，且整体
 * {@code dataReady=false}/{@code verdict=INCOMPLETE} 并给中文 notice，不得 0 行假 PASS。
 */
@Component
public class WorkflowPrecheckCapability implements WaCapabilityHandler {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"formKey\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"表单Key（表单标识，非流程定义key；无法映射时预审降级为INCOMPLETE）\"},"
            + "\"formData\":{\"type\":\"object\",\"description\":\"表单数据，可含 amount、budgetLimit、invoiceAmount 等字段\"},"
            + "\"amount\":{\"type\":\"number\",\"description\":\"本单金额（元）\"},"
            + "\"title\":{\"type\":\"string\",\"maxLength\":200,\"description\":\"申请标题\"}"
            + "},\"additionalProperties\":false}";

    /** 金额候选字段（formData / 流程变量中常见命名，按顺序取第一个可解析值）。 */
    static final List<String> AMOUNT_KEYS = List.of(
            "amount", "amountValue", "totalAmount", "applyAmount", "requestAmount",
            "money", "totalMoney", "contractAmount", "jine");

    static final List<String> BUDGET_KEYS = List.of(
            "budgetLimit", "budgetAmount", "budgetQuota", "limitAmount", "budget");

    private final WorkflowRuntimeReadStore reader;

    public WorkflowPrecheckCapability(NamedParameterJdbcTemplate jdbc) {
        this.reader = new WorkflowRuntimeReadStore(jdbc);
    }

    @Override
    public String code() {
        return "workflow.precheck";
    }

    @Override
    public String name() {
        return "流程智能预审";
    }

    @Override
    public String description() {
        return "按确定性规则预审流程申请：金额阈值、预算、三单匹配、拆分/重复嫌疑、黑名单与关联方数据可得性，输出结论、风险分与证据链";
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
        String title = OaCapabilitySupport.str(a, "title", false, 200);
        String formKey = OaCapabilitySupport.str(a, "formKey", false, 64);
        Map<String, Object> formData = asMap(a.get("formData"));

        Double amount = parseAmount(a.get("amount"));
        if (amount == null) {
            amount = extractAmount(formData);
        }
        Double budgetLimit = firstDouble(formData, BUDGET_KEYS);
        Double invoiceAmount = firstAmountAny(a, formData, "invoiceAmount");
        Double orderAmount = firstAmountAny(a, formData, "orderAmount");
        Double contractAmount = firstAmountAny(a, formData, "contractAmount");

        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        String uidText = ctx == null || ctx.userId() == null ? null : String.valueOf(ctx.userId());

        // 历史查询：租户/申请人上下文不可信时不查库，规则如实输出 UNAVAILABLE。
        boolean historyUsable = tenantNum >= 0 && uidText != null && !uidText.isBlank();

        // T-04：formKey 是表单 key，先归一到 definition_key；无法解析不得按 0 行假 PASS。
        boolean formKeyProvided = !formKey.isBlank();
        WorkflowRuntimeReadStore.FormKeyResolution formResolution = null;
        if (formKeyProvided && historyUsable) {
            formResolution = reader.resolveFormKey(tenantNum, formKey);
        }
        boolean formKeyUnresolved = formKeyProvided
                && (!historyUsable || formResolution == null || !formResolution.resolved());
        String resolvedDefinitionKey = formResolution == null ? null : formResolution.definitionKey();

        WorkflowPrecheckRules.PrecheckInput input = new WorkflowPrecheckRules.PrecheckInput()
                .formKey(blankToNull(formKey))
                .title(blankToNull(title))
                .amount(amount)
                .formData(formData)
                .budgetLimit(budgetLimit)
                .threeway(invoiceAmount, orderAmount, contractAmount);

        if (historyUsable && formResolution != null && formResolution.resolved()) {
            // 拆分历史按归一后的 definition_key 查真实表（近 7 天，金额从真实变量载体解析）
            List<WorkflowRuntimeReadStore.HistoryRow> splitRows =
                    reader.findSplitHistory(tenantNum, uidText, resolvedDefinitionKey, 7, null, 200);
            double splitTotal = 0d;
            int splitCount = 0;
            for (WorkflowRuntimeReadStore.HistoryRow row : splitRows) {
                Double histAmount = extractAmount(parseVariables(row.variablesJson()));
                if (histAmount != null) {
                    splitTotal += histAmount;
                    splitCount++;
                }
            }
            input.splitHistory(true,
                    BigDecimal.valueOf(splitTotal).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue(),
                    splitCount);
        }
        if (historyUsable && !title.isBlank() && amount != null && amount > 0d) {
            // 重复申请按申请人+标题+金额匹配（不依赖 formKey 归一），真实表优先
            List<WorkflowRuntimeReadStore.HistoryRow> dupRows =
                    reader.findDuplicateHistory(tenantNum, uidText, title, 30, null, 200);
            List<WorkflowPrecheckRules.HistoryMatch> matches = new ArrayList<>();
            for (WorkflowRuntimeReadStore.HistoryRow row : dupRows) {
                Double histAmount = extractAmount(parseVariables(row.variablesJson()));
                if (histAmount != null && Math.abs(histAmount - amount) <= 0.005d) {
                    matches.add(new WorkflowPrecheckRules.HistoryMatch(
                            row.instanceId(), row.name(), histAmount, row.statusToken()));
                }
            }
            input.duplicateHistory(true, matches);
        }

        WorkflowPrecheckRules.PrecheckResult result = WorkflowPrecheckRules.evaluate(input);
        WorkflowPrecheckRules.Check amountValid = result.find("amount.valid");
        boolean dataReady = amountValid != null
                && !WorkflowPrecheckRules.UNAVAILABLE.equals(amountValid.result);

        List<Map<String, Object>> sourceRefs = new ArrayList<>();
        sourceRefs.add(OaCapabilitySupport.sourceRef("action", "workflow.precheck",
                "流程智能预审", "/workflow/workflow/start", null));
        if (historyUsable) {
            sourceRefs.add(OaCapabilitySupport.sourceRef("table", "fe_wf_inst_info",
                    "流程实例历史（真实运行时表，近7/30天，租户+申请人隔离；canonical fe_wf_process_instance 仅回退）",
                    "/workflow/workflow/task",
                    "tenant_id,starter,proc_key,name,status,create_time,step_form_info"));
            sourceRefs.add(OaCapabilitySupport.sourceRef("table", "fe_wf_step_sign_user",
                    "任务-实例归属桥表（task_id↔inst_id）", "/workflow/workflow/task",
                    "task_id,inst_id,tenant_id"));
        }

        // T-04 兜底：formKey 无法归一 → 整体 INCOMPLETE/dataReady=false，中文 notice 说明，禁止假 PASS。
        String formKeyNotice = null;
        if (formKeyUnresolved) {
            dataReady = false;
            formKeyNotice = formResolution != null && formResolution.notice() != null
                    ? formResolution.notice()
                    : "租户/申请人上下文不可信，formKey=\"" + formKey
                            + "\" 未做 definition_key 映射，表单维度拆分历史未执行（UNAVAILABLE），"
                            + "不得据此判定无拆分/重复风险。";
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", dataReady);
        out.putAll(result.toMap());
        if (formKeyUnresolved) {
            out.put("verdict", WorkflowPrecheckRules.VERDICT_INCOMPLETE);
            out.put("riskLevel", WorkflowPrecheckRules.LEVEL_UNKNOWN);
            out.put("riskScore", 0);
        }
        String notice = buildNotice(dataReady, amount, result, formKeyNotice);
        if (notice != null && !notice.isBlank()) {
            out.put("notice", notice);
        }
        out.put("sourceRefs", sourceRefs);
        return out;
    }

    // ------------------------------------------------------------------
    // 解析工具（brief 能力复用；全部容错，不抛解析异常）
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object o) {
        if (o instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() != null) {
                    out.put(String.valueOf(e.getKey()), e.getValue());
                }
            }
            return out;
        }
        return new LinkedHashMap<>();
    }

    static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static Double firstDouble(Map<String, Object> data, List<String> keys) {
        if (data == null) {
            return null;
        }
        for (String key : keys) {
            Double v = parseAmount(data.get(key));
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    static Double firstAmountAny(Map<String, Object> args, Map<String, Object> formData, String key) {
        Double v = parseAmount(args.get(key));
        if (v != null) {
            return v;
        }
        return parseAmount(formData.get(key));
    }

    /** 从表单/流程变量 Map 中按候选键提取金额，支持 Flowable 变量包装 {@code {value: x}} 与嵌套 variables。 */
    static Double extractAmount(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        for (String key : AMOUNT_KEYS) {
            Double v = parseAmount(data.get(key));
            if (v != null) {
                return v;
            }
            Object raw = data.get(key);
            if (raw instanceof Map<?, ?> wrapper) {
                v = parseAmount(wrapper.get("value"));
                if (v != null) {
                    return v;
                }
            }
        }
        Object nested = data.get("variables");
        if (nested instanceof Map<?, ?>) {
            Double v = extractAmount(asMap(nested));
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /** 容错解析 variables JSON 文本；非法 JSON 返回空 Map（调用方据此写 notice，不抛异常）。 */
    @SuppressWarnings("unchecked")
    static Map<String, Object> parseVariables(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            Object parsed = JSON.readValue(json, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                return asMap(map);
            }
        } catch (Exception ignore) {
            // 变量 JSON 结构异常时按无变量处理，由调用方在 notice/evidenceRefs 中如实说明
        }
        return new LinkedHashMap<>();
    }

    /**
     * 宽松金额解析：支持数字、"80000"、"¥1,200.50"、"1.2万" 等；无法解析返回 null。
     */
    static Double parseAmount(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number num) {
            double d = num.doubleValue();
            return Double.isFinite(d) ? d : null;
        }
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) {
            return null;
        }
        boolean wan = s.contains("万");
        boolean yi = s.contains("亿");
        String cleaned = s.replaceAll("[¥￥$,，\\s元]", "")
                .replace("万", "").replace("亿", "");
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            double d = Double.parseDouble(cleaned);
            if (!Double.isFinite(d)) {
                return null;
            }
            if (yi) {
                d *= 100_000_000d;
            } else if (wan) {
                d *= 10_000d;
            }
            return d;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String buildNotice(boolean dataReady, Double amount,
                               WorkflowPrecheckRules.PrecheckResult result, String formKeyNotice) {
        List<String> parts = new ArrayList<>();
        if (formKeyNotice != null && !formKeyNotice.isBlank()) {
            parts.add(formKeyNotice);
        }
        if (!dataReady && (amount == null || amount <= 0d)) {
            parts.add("缺少可校验金额（amount 或 formData.amount 为空、非数字或 ≤0），核心检查 amount.valid 未完成；"
                    + "请补充真实金额后重新预审，本次结论不得作为通过依据。");
        } else if (!dataReady && formKeyNotice == null) {
            parts.add("预审数据未就绪（dataReady=false），本次结论不得作为通过依据。");
        }
        List<String> unavailable = new ArrayList<>();
        for (WorkflowPrecheckRules.Check c : result.checks) {
            if (WorkflowPrecheckRules.UNAVAILABLE.equals(c.result)) {
                unavailable.add(c.code);
            }
        }
        if (!unavailable.isEmpty()) {
            parts.add("以下检查因数据未接入、formKey 未映射或历史数据缺失未执行（UNAVAILABLE，未参与评分）："
                    + String.join("、", unavailable) + "；结论仅基于已完成检查，需人工补充核实。");
        }
        return parts.isEmpty() ? null : String.join(" ", parts);
    }
}
