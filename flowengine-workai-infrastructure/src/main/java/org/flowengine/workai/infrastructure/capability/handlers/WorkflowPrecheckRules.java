package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程预审确定性规则引擎（W2 / {@code workflow.precheck}）。
 *
 * <p>纯 POJO：不依赖 Spring、JDBC、JSON 库，也不调用任何模型；所有历史查询结果由
 * {@link WorkflowPrecheckCapability} 只读查库后通过 {@link PrecheckInput} 传入，
 * 本类只做可解释的规则计算。审批摘要（{@code workflow.task.brief}）复用本类，禁止另写第二套口径。
 *
 * <p>规则版本统一为 {@code v1}，每条检查均带 {@code ruleRef} 与 {@code evidence}；
 * 数据缺失时返回 {@link #UNAVAILABLE} 并在 detail 中如实说明，不得假装校验通过。
 *
 * <p>聚合口径（契约 §2.2）：任一 FAIL → BLOCK；任一 WARN → WARN；否则已执行通过检查为 0 项
 * （passCount==0，即全部 UNAVAILABLE）→ INCOMPLETE（riskLevel=UNKNOWN，riskScore 仍为 0）；否则 PASS。
 * 风险分：FAIL 60 分/条、WARN 20 分/条，封顶 100；风险等级：&lt;25 LOW，25–59 MEDIUM，≥60 HIGH；
 * INCOMPLETE 不套用分数等级，固定 UNKNOWN。
 */
public final class WorkflowPrecheckRules {

    public static final String RULE_VERSION = "v1";

    public static final String PASS = "PASS";
    public static final String WARN = "WARN";
    public static final String FAIL = "FAIL";
    public static final String UNAVAILABLE = "UNAVAILABLE";

    public static final String VERDICT_PASS = "PASS";
    public static final String VERDICT_WARN = "WARN";
    public static final String VERDICT_BLOCK = "BLOCK";
    /** 全部检查均 UNAVAILABLE（无任何 PASS/WARN/FAIL）时的未完成结论，不得视为通过。 */
    public static final String VERDICT_INCOMPLETE = "INCOMPLETE";

    public static final String LEVEL_LOW = "LOW";
    public static final String LEVEL_MEDIUM = "MEDIUM";
    public static final String LEVEL_HIGH = "HIGH";
    /** INCOMPLETE 分支专用：数据不足无法评级，禁止按 LOW 处理。 */
    public static final String LEVEL_UNKNOWN = "UNKNOWN";

    /** 金额阈值（元，闭区间口径见 amount.threshold 规则）。 */
    public static final double AMOUNT_DEPT_LEADER_MAX = 5_000d;
    public static final double AMOUNT_COUNTERSIGN_MAX = 500_000d;
    /** 拆分嫌疑：7 天同表单累计金额阈值与本单小额阈值。 */
    public static final double SPLIT_WINDOW_TOTAL_THRESHOLD = 50_000d;
    public static final double SPLIT_CURRENT_MAX = 5_000d;
    public static final int SPLIT_WINDOW_DAYS = 7;
    public static final int DUPLICATE_WINDOW_DAYS = 30;

    private static final int FAIL_SCORE = 60;
    private static final int WARN_SCORE = 20;
    private static final int MAX_SCORE = 100;

    private WorkflowPrecheckRules() {
    }

    /** 规则证据：field 指向真实入参/字段，ruleRef 指向规则版本，value 为实际取值。 */
    public static final class Evidence {
        public String field;
        public final String ruleRef;
        public Object value;

        public Evidence(String ruleRef) {
            this.ruleRef = ruleRef;
        }

        public Evidence field(String field) {
            this.field = field;
            return this;
        }

        public Evidence value(Object value) {
            this.value = value;
            return this;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            if (field != null && !field.isBlank()) {
                m.put("field", field);
            }
            m.put("ruleRef", ruleRef);
            if (value != null) {
                m.put("value", value);
            }
            return m;
        }
    }

    /** 单条检查结果，字段与契约 §2.2 checks 元素完全一致。 */
    public static final class Check {
        public final String code;
        public final String name;
        public final String result;
        public final String detail;
        public final Evidence evidence;

        public Check(String code, String name, String result, String detail, Evidence evidence) {
            this.code = code;
            this.name = name;
            this.result = result;
            this.detail = detail;
            this.evidence = evidence;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", code);
            m.put("name", name);
            m.put("result", result);
            m.put("detail", detail);
            m.put("evidence", evidence == null ? Map.of() : evidence.toMap());
            return m;
        }
    }

    /** 历史相似实例样本（由 Capability 查库后传入，规则类不碰 JDBC）。 */
    public static final class HistoryMatch {
        public final String instanceId;
        public final String title;
        public final Double amount;
        public final String status;

        public HistoryMatch(String instanceId, String title, Double amount, String status) {
            this.instanceId = instanceId;
            this.title = title;
            this.amount = amount;
            this.status = status;
        }
    }

    /**
     * 预审输入：表单/金额字段 + 由 Capability 查库组装的历史结果 + 外部数据源可用标志。
     * 历史类字段为 null/false 时规则输出 UNAVAILABLE，不做任何隐式查询。
     */
    public static final class PrecheckInput {
        public String formKey;
        public String title;
        public Double amount;
        public Map<String, Object> formData;
        /** 预算额度（formData.budgetLimit 或预算科目额度，由调用方解析）。 */
        public Double budgetLimit;
        public Double invoiceAmount;
        public Double orderAmount;
        public Double contractAmount;

        /** 近 7 天同申请人+同 formKey 历史是否查询成功；false 时 split.suspicion=UNAVAILABLE。 */
        public boolean splitHistoryAvailable;
        public Double splitWindowTotal;
        public Integer splitWindowCount;

        /** 近 30 天同申请人+同标题+同金额重复实例是否查询成功；false 时 duplicate.recent=UNAVAILABLE。 */
        public boolean duplicateHistoryAvailable;
        public List<HistoryMatch> duplicateMatches;

        /** 供应商黑名单数据源：null=未接入（UNAVAILABLE），true=命中，false=未命中。 */
        public Boolean blacklistHit;
        /** 关联方数据源：null=未接入（UNAVAILABLE），true=命中，false=未命中。 */
        public Boolean relatedPartyHit;

        public PrecheckInput formKey(String v) {
            this.formKey = v;
            return this;
        }

        public PrecheckInput title(String v) {
            this.title = v;
            return this;
        }

        public PrecheckInput amount(Double v) {
            this.amount = v;
            return this;
        }

        public PrecheckInput formData(Map<String, Object> v) {
            this.formData = v;
            return this;
        }

        public PrecheckInput budgetLimit(Double v) {
            this.budgetLimit = v;
            return this;
        }

        public PrecheckInput threeway(Double invoice, Double order, Double contract) {
            this.invoiceAmount = invoice;
            this.orderAmount = order;
            this.contractAmount = contract;
            return this;
        }

        public PrecheckInput splitHistory(boolean available, Double total, Integer count) {
            this.splitHistoryAvailable = available;
            this.splitWindowTotal = total;
            this.splitWindowCount = count;
            return this;
        }

        public PrecheckInput duplicateHistory(boolean available, List<HistoryMatch> matches) {
            this.duplicateHistoryAvailable = available;
            this.duplicateMatches = matches;
            return this;
        }

        public PrecheckInput blacklist(Boolean hit) {
            this.blacklistHit = hit;
            return this;
        }

        public PrecheckInput relatedParty(Boolean hit) {
            this.relatedPartyHit = hit;
            return this;
        }
    }

    /** 预审结果（契约 §2.2 的规则部分）。 */
    public static final class PrecheckResult {
        public final String verdict;
        public final int riskScore;
        public final String riskLevel;
        public final List<Check> checks;
        public final String summary;

        public PrecheckResult(String verdict, int riskScore, String riskLevel,
                              List<Check> checks, String summary) {
            this.verdict = verdict;
            this.riskScore = riskScore;
            this.riskLevel = riskLevel;
            this.checks = checks;
            this.summary = summary;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("verdict", verdict);
            m.put("riskScore", riskScore);
            m.put("riskLevel", riskLevel);
            List<Map<String, Object>> checkMaps = new ArrayList<>();
            for (Check c : checks) {
                checkMaps.add(c.toMap());
            }
            m.put("checks", checkMaps);
            m.put("summary", summary);
            return m;
        }

        public Check find(String code) {
            for (Check c : checks) {
                if (c.code.equals(code)) {
                    return c;
                }
            }
            return null;
        }
    }

    /** 执行全部确定性规则并聚合结论。入参为 null 时按空输入处理（所有缺失项 UNAVAILABLE）。 */
    public static PrecheckResult evaluate(PrecheckInput input) {
        PrecheckInput in = input == null ? new PrecheckInput() : input;
        List<Check> checks = new ArrayList<>();
        checks.add(checkAmountValid(in));
        checks.add(checkAmountThreshold(in));
        checks.add(checkBudgetLimit(in));
        checks.add(checkThreewayMatch(in));
        checks.add(checkSplitSuspicion(in));
        checks.add(checkDuplicateRecent(in));
        checks.add(checkSupplierBlacklist(in));
        checks.add(checkRelatedParty(in));

        int failCount = 0;
        int warnCount = 0;
        int passCount = 0;
        int unavailableCount = 0;
        for (Check c : checks) {
            switch (c.result) {
                case FAIL -> failCount++;
                case WARN -> warnCount++;
                case PASS -> passCount++;
                default -> unavailableCount++;
            }
        }
        int riskScore = Math.min(MAX_SCORE, failCount * FAIL_SCORE + warnCount * WARN_SCORE);
        // 聚合优先级：FAIL>BLOCK；WARN>WARN；无 FAIL/WARN 且 passCount==0（全部 UNAVAILABLE）>INCOMPLETE；否则 PASS。
        String verdict;
        String riskLevel;
        if (failCount > 0) {
            verdict = VERDICT_BLOCK;
            riskLevel = levelOf(riskScore);
        } else if (warnCount > 0) {
            verdict = VERDICT_WARN;
            riskLevel = levelOf(riskScore);
        } else if (passCount == 0) {
            verdict = VERDICT_INCOMPLETE;
            // INCOMPLETE 不使用 levelOf：0 分也不得显示为 LOW。
            riskLevel = LEVEL_UNKNOWN;
        } else {
            verdict = VERDICT_PASS;
            riskLevel = levelOf(riskScore);
        }
        String summary = buildSummary(verdict, riskScore, riskLevel, checks,
                failCount, warnCount, passCount, unavailableCount);
        return new PrecheckResult(verdict, riskScore, riskLevel, checks, summary);
    }

    /** 风险分 → 等级（与 W3 路由分同口径：&lt;25 LOW，25–59 MEDIUM，≥60 HIGH）。 */
    public static String levelOf(int riskScore) {
        if (riskScore >= 60) {
            return LEVEL_HIGH;
        }
        if (riskScore >= 25) {
            return LEVEL_MEDIUM;
        }
        return LEVEL_LOW;
    }

    // ------------------------------------------------------------------
    // 单条规则
    // ------------------------------------------------------------------

    private static Check checkAmountValid(PrecheckInput in) {
        String ref = "precheck.amount.valid." + RULE_VERSION;
        Double amount = in.amount;
        if (amount == null) {
            return new Check("amount.valid", "金额有效性", UNAVAILABLE,
                    "未提供金额（amount 或 formData.amount 缺失），核心金额检查未完成",
                    new Evidence(ref).field("amount").value(null));
        }
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0d) {
            return new Check("amount.valid", "金额有效性", FAIL,
                    "金额必须为大于 0 的数字，实际值：" + amount,
                    new Evidence(ref).field("amount").value(amount));
        }
        return new Check("amount.valid", "金额有效性", PASS,
                "金额有效：" + formatAmount(amount) + " 元",
                new Evidence(ref).field("amount").value(amount));
    }

    private static Check checkAmountThreshold(PrecheckInput in) {
        String ref = "precheck.amount.threshold." + RULE_VERSION;
        Double amount = in.amount;
        if (amount == null || amount <= 0d) {
            return new Check("amount.threshold", "金额审批阈值", UNAVAILABLE,
                    "金额缺失或无效，审批阈值规则未执行",
                    new Evidence(ref).field("amount").value(amount));
        }
        if (amount <= AMOUNT_DEPT_LEADER_MAX) {
            return new Check("amount.threshold", "金额审批阈值", PASS,
                    "金额 " + formatAmount(amount) + " 元 ≤ 5,000 元，未触发升级审批",
                    new Evidence(ref).field("amount").value(amount));
        }
        if (amount <= AMOUNT_COUNTERSIGN_MAX) {
            // 边界口径：≤5,000 PASS；(5,000,50,000] 部门负责人；(50,000,500,000] 加签；>500,000 FAIL
            boolean countersign = amount > 50_000d;
            String detail = countersign
                    ? "金额 " + formatAmount(amount) + " 元处于 50,000–500,000 元区间，需部门负责人审批并加签（财务/归口复核）"
                    : "金额 " + formatAmount(amount) + " 元处于 5,000–50,000 元区间，需部门负责人审批";
            return new Check("amount.threshold", "金额审批阈值", WARN, detail,
                    new Evidence(ref).field("amount").value(amount));
        }
        return new Check("amount.threshold", "金额审批阈值", FAIL,
                "金额 " + formatAmount(amount) + " 元超过单笔上限 500,000 元，按制度不得直接发起，需专项审批",
                new Evidence(ref).field("amount").value(amount));
    }

    private static Check checkBudgetLimit(PrecheckInput in) {
        String ref = "precheck.budget.limit." + RULE_VERSION;
        Double limit = in.budgetLimit;
        if (limit == null) {
            return new Check("budget.limit", "预算额度校验", UNAVAILABLE,
                    "未接入预算科目数据（formData.budgetLimit 或预算科目额度缺失），无法校验预算占用",
                    new Evidence(ref).field("formData.budgetLimit").value(null));
        }
        if (in.amount == null || in.amount <= 0d) {
            return new Check("budget.limit", "预算额度校验", UNAVAILABLE,
                    "预算额度为 " + formatAmount(limit) + " 元，但本单金额缺失，无法比较",
                    new Evidence(ref).field("formData.budgetLimit").value(limit));
        }
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("amount", in.amount);
        value.put("budgetLimit", limit);
        if (in.amount > limit) {
            return new Check("budget.limit", "预算额度校验", FAIL,
                    "本单金额 " + formatAmount(in.amount) + " 元超过预算额度 "
                            + formatAmount(limit) + " 元，超预算 "
                            + formatAmount(in.amount - limit) + " 元",
                    new Evidence(ref).field("formData.budgetLimit").value(value));
        }
        return new Check("budget.limit", "预算额度校验", PASS,
                "本单金额 " + formatAmount(in.amount) + " 元未超过预算额度 "
                        + formatAmount(limit) + " 元",
                new Evidence(ref).field("formData.budgetLimit").value(value));
    }

    private static Check checkThreewayMatch(PrecheckInput in) {
        String ref = "precheck.threeway.match." + RULE_VERSION;
        List<Double> given = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        if (in.invoiceAmount != null) {
            given.add(in.invoiceAmount);
            fields.add("invoiceAmount");
        }
        if (in.orderAmount != null) {
            given.add(in.orderAmount);
            fields.add("orderAmount");
        }
        if (in.contractAmount != null) {
            given.add(in.contractAmount);
            fields.add("contractAmount");
        }
        if (given.size() < 2) {
            return new Check("threeway.match", "三单匹配（发票/订单/合同）", UNAVAILABLE,
                    "发票/订单/合同金额仅提供 " + given.size() + " 个，不足两个，无法交叉核对",
                    new Evidence(ref).field(String.join("/", fields)).value(null));
        }
        double first = given.get(0);
        for (int i = 1; i < given.size(); i++) {
            if (Math.abs(first - given.get(i)) > 0.005d) {
                Map<String, Object> value = new LinkedHashMap<>();
                value.put("invoiceAmount", in.invoiceAmount);
                value.put("orderAmount", in.orderAmount);
                value.put("contractAmount", in.contractAmount);
                return new Check("threeway.match", "三单匹配（发票/订单/合同）", FAIL,
                        "发票/订单/合同金额不一致：" + describeThreeway(in),
                        new Evidence(ref).field("invoiceAmount/orderAmount/contractAmount").value(value));
            }
        }
        return new Check("threeway.match", "三单匹配（发票/订单/合同）", PASS,
                "已提供的 " + given.size() + " 个单据金额一致：" + formatAmount(first) + " 元",
                new Evidence(ref).field("invoiceAmount/orderAmount/contractAmount")
                        .value(given.size() == 3 ? describeThreeway(in) : formatAmount(first)));
    }

    private static Check checkSplitSuspicion(PrecheckInput in) {
        String ref = "precheck.split.suspicion." + RULE_VERSION;
        if (!in.splitHistoryAvailable || in.splitWindowTotal == null) {
            return new Check("split.suspicion", "拆分规避嫌疑", UNAVAILABLE,
                    "未取得近 " + SPLIT_WINDOW_DAYS + " 天同申请人同表单的历史实例数据，无法评估拆分嫌疑",
                    new Evidence(ref).field("history7dTotalAmount").value(null));
        }
        double total = in.splitWindowTotal;
        int count = in.splitWindowCount == null ? 0 : in.splitWindowCount;
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("windowDays", SPLIT_WINDOW_DAYS);
        value.put("sameFormKeyCount", count);
        value.put("windowTotalAmount", total);
        if (total > SPLIT_WINDOW_TOTAL_THRESHOLD
                && in.amount != null && in.amount > 0d && in.amount < SPLIT_CURRENT_MAX) {
            return new Check("split.suspicion", "拆分规避嫌疑", WARN,
                    "近 " + SPLIT_WINDOW_DAYS + " 天同表单已累计 " + formatAmount(total)
                            + " 元（" + count + " 单，超过 " + formatAmount(SPLIT_WINDOW_TOTAL_THRESHOLD)
                            + " 元），本单仅 " + formatAmount(in.amount)
                            + " 元（<" + formatAmount(SPLIT_CURRENT_MAX) + " 元），存在拆分规避审批阈值嫌疑",
                    new Evidence(ref).field("history7dTotalAmount").value(value));
        }
        if (in.amount == null || in.amount <= 0d) {
            return new Check("split.suspicion", "拆分规避嫌疑", UNAVAILABLE,
                    "历史累计 " + formatAmount(total) + " 元已取得，但本单金额缺失，无法判定拆分条件",
                    new Evidence(ref).field("amount").value(value));
        }
        return new Check("split.suspicion", "拆分规避嫌疑", PASS,
                "近 " + SPLIT_WINDOW_DAYS + " 天同表单累计 " + formatAmount(total) + " 元（" + count
                        + " 单），未同时满足累计超 " + formatAmount(SPLIT_WINDOW_TOTAL_THRESHOLD)
                        + " 元且本单 <" + formatAmount(SPLIT_CURRENT_MAX) + " 元的拆分特征",
                new Evidence(ref).field("history7dTotalAmount").value(value));
    }

    private static Check checkDuplicateRecent(PrecheckInput in) {
        String ref = "precheck.duplicate.recent." + RULE_VERSION;
        if (!in.duplicateHistoryAvailable || in.duplicateMatches == null) {
            return new Check("duplicate.recent", "近期重复申请", UNAVAILABLE,
                    "未取得近 " + DUPLICATE_WINDOW_DAYS + " 天同申请人同标题同金额的历史实例数据，无法判断重复申请",
                    new Evidence(ref).field("duplicateMatches").value(null));
        }
        List<HistoryMatch> matches = in.duplicateMatches;
        if (matches.isEmpty()) {
            return new Check("duplicate.recent", "近期重复申请", PASS,
                    "近 " + DUPLICATE_WINDOW_DAYS + " 天未发现同标题同金额的历史实例",
                    new Evidence(ref).field("duplicateMatches").value(List.of()));
        }
        List<Map<String, Object>> samples = new ArrayList<>();
        for (HistoryMatch m : matches.stream().limit(3).toList()) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("instanceId", m.instanceId);
            s.put("title", m.title);
            s.put("amount", m.amount);
            s.put("status", m.status);
            samples.add(s);
        }
        return new Check("duplicate.recent", "近期重复申请", WARN,
                "近 " + DUPLICATE_WINDOW_DAYS + " 天发现 " + matches.size()
                        + " 条同申请人、同标题、同金额的历史实例，需核实是否重复提交",
                new Evidence(ref).field("duplicateMatches").value(samples));
    }

    private static Check checkSupplierBlacklist(PrecheckInput in) {
        String ref = "precheck.supplier.blacklist." + RULE_VERSION;
        if (in.blacklistHit == null) {
            return new Check("supplier.blacklist", "供应商黑名单校验", UNAVAILABLE,
                    "当前未接入供应商黑名单数据源，未执行黑名单校验，不得视为已通过",
                    new Evidence(ref).field("supplierBlacklist").value(null));
        }
        if (in.blacklistHit) {
            return new Check("supplier.blacklist", "供应商黑名单校验", FAIL,
                    "供应商命中黑名单（数据源判定），禁止发起采购/付款流程",
                    new Evidence(ref).field("supplierBlacklist").value(true));
        }
        return new Check("supplier.blacklist", "供应商黑名单校验", PASS,
                "供应商未命中黑名单（数据源判定）",
                new Evidence(ref).field("supplierBlacklist").value(false));
    }

    private static Check checkRelatedParty(PrecheckInput in) {
        String ref = "precheck.relatedParty." + RULE_VERSION;
        if (in.relatedPartyHit == null) {
            return new Check("relatedParty", "关联方交易校验", UNAVAILABLE,
                    "当前未接入关联方/利益冲突数据源，未执行关联方校验，不得视为已通过",
                    new Evidence(ref).field("relatedParty").value(null));
        }
        if (in.relatedPartyHit) {
            return new Check("relatedParty", "关联方交易校验", FAIL,
                    "交易对手命中关联方清单，需按关联交易制度履行回避与审批程序",
                    new Evidence(ref).field("relatedParty").value(true));
        }
        return new Check("relatedParty", "关联方交易校验", PASS,
                "交易对手未命中关联方清单（数据源判定）",
                new Evidence(ref).field("relatedParty").value(false));
    }

    // ------------------------------------------------------------------
    // 汇总与工具
    // ------------------------------------------------------------------

    private static String buildSummary(String verdict, int score, String level, List<Check> checks,
                                        int failCount, int warnCount, int passCount, int unavailableCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("预审结论：").append(verdict)
                .append("（风险分 ").append(score).append("/100，等级 ").append(level).append("）。");
        sb.append("共 ").append(checks.size()).append(" 项检查：FAIL ").append(failCount)
                .append("、WARN ").append(warnCount)
                .append("、PASS ").append(passCount)
                .append("、UNAVAILABLE ").append(unavailableCount).append("。");
        if (VERDICT_INCOMPLETE.equals(verdict)) {
            sb.append("预审未完成：已执行且通过的检查为 0 项（其中 UNAVAILABLE ")
                    .append(unavailableCount)
                    .append(" 项），结论不得作为通过依据，请补齐金额/表单数据后复审。");
        }
        List<String> hard = new ArrayList<>();
        List<String> warns = new ArrayList<>();
        for (Check c : checks) {
            if (FAIL.equals(c.result)) {
                hard.add("[" + c.code + "] " + c.detail);
            } else if (WARN.equals(c.result)) {
                warns.add("[" + c.code + "] " + c.detail);
            }
        }
        if (!hard.isEmpty()) {
            sb.append("未通过项：").append(String.join("；", hard));
        }
        if (!warns.isEmpty()) {
            if (!hard.isEmpty()) {
                sb.append("；");
            }
            sb.append("警告项：").append(String.join("；", warns));
        }
        if (unavailableCount > 0) {
            sb.append("；另有 ").append(unavailableCount)
                    .append(" 项因数据未接入或缺失未执行（UNAVAILABLE），未参与评分，需人工补充核实。");
        }
        return sb.toString();
    }

    private static String describeThreeway(PrecheckInput in) {
        return "发票=" + formatAmount(in.invoiceAmount)
                + "，订单=" + formatAmount(in.orderAmount)
                + "，合同=" + formatAmount(in.contractAmount);
    }

    /** 金额展示：null 显示“缺失”，其余保留两位小数并去掉多余的 .00 观感由调用方决定，这里统一两位。 */
    public static String formatAmount(Double amount) {
        if (amount == null) {
            return "缺失";
        }
        return String.format(java.util.Locale.ROOT, "%,.2f", amount);
    }
}
