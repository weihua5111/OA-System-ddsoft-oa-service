package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * W3 风险动态路由纯规则引擎（契约 §2.4，policyVersion={@value #POLICY_VERSION}）。
 *
 * <p>红线（契约 §0-2）：规则归规则、模型归模型。本类<b>不依赖 Spring / JDBC / 大模型</b>，
 * 全部结论由入参确定性计算，每条路径节点与拦截原因均带 {@code reason} / {@code ruleRef}，可解释、可单测。
 *
 * <p>打分口径（总分封顶 100）：
 * <ul>
 *   <li>金额分：≤3000→0；(3000,20000]→20；(20000,100000]→45；&gt;100000→70；金额缺失按 0 分；</li>
 *   <li>风险分：precheck 风险分 × 0.3（缺省 0）；</li>
 *   <li>历史分：历史驳回率 ×100 × 0.2（缺省 0）。</li>
 * </ul>
 * 档位：&lt;25 LOW；25–59 MEDIUM；≥60 HIGH。
 */
public final class WorkflowRiskRoutingEngine {

    public static final String POLICY_VERSION = "smart-route-v1";

    // ==================== ruleRef（契约 §2.4，禁止随手改写） ====================
    public static final String RULE_AMOUNT_SCORE = "route.amount.score.v1";
    public static final String RULE_RISK_WEIGHT = "route.risk.weight.v1";
    public static final String RULE_HISTORY_WEIGHT = "route.history.weight.v1";
    public static final String RULE_TOTAL_CAP = "route.total.cap.v1";
    public static final String RULE_LEVEL_BAND = "route.level.band.v1";
    public static final String RULE_PATH_LOW = "route.path.low.v1";
    public static final String RULE_PATH_MEDIUM = "route.path.medium.v1";
    public static final String RULE_PATH_HIGH = "route.path.high.v1";
    public static final String RULE_PATH_URGENT = "route.path.urgent.sla-half.v1";
    public static final String RULE_PATH_SAMPLE = "route.path.sample.v1";
    public static final String RULE_ELIGIBILITY = "route.autoapprove.eligibility.v1";
    public static final String RULE_SAMPLING = "route.autoapprove.sampling.v1";

    public static final String LEVEL_LOW = "LOW";
    public static final String LEVEL_MEDIUM = "MEDIUM";
    public static final String LEVEL_HIGH = "HIGH";

    /** 直通金额阈值默认值（契约 §2.4：默认 3000，可被 fe_wf_auto_approve_policy 覆盖）。 */
    public static final double DEFAULT_AMOUNT_THRESHOLD = 3000d;
    /** 默认抽检率 10%（契约 §3.1 列默认 0.10）。 */
    public static final double DEFAULT_SAMPLING_RATE = 0.10d;
    /** 默认回滚窗口 24 小时（契约 §2.6）。 */
    public static final int DEFAULT_ROLLBACK_WINDOW_HOURS = 24;

    /** 各节点基础 SLA（小时）；urgent 时统一减半（契约 §2.4）。 */
    private static final double SLA_AUTO = 1d;
    private static final double SLA_DEPT_LEADER = 24d;
    private static final double SLA_FINANCE = 24d;
    private static final double SLA_LEGAL = 48d;
    private static final double SLA_SAMPLE = 24d;

    private WorkflowRiskRoutingEngine() {
    }

    /** 策略快照（来自 fe_wf_auto_approve_policy；无记录/表缺失时使用 {@link #defaults()}）。 */
    public static final class Policy {
        private final boolean enabled;
        private final String formKey;
        private final double amountThreshold;
        private final double samplingRate;
        private final int rollbackWindowHours;
        private final String policyVersion;

        public Policy(boolean enabled, String formKey, double amountThreshold, double samplingRate,
                      int rollbackWindowHours, String policyVersion) {
            this.enabled = enabled;
            this.formKey = formKey;
            this.amountThreshold = amountThreshold;
            this.samplingRate = samplingRate;
            this.rollbackWindowHours = rollbackWindowHours;
            this.policyVersion = policyVersion == null || policyVersion.isBlank() ? POLICY_VERSION : policyVersion;
        }

        public static Policy defaults() {
            return new Policy(true, "*", DEFAULT_AMOUNT_THRESHOLD, DEFAULT_SAMPLING_RATE,
                    DEFAULT_ROLLBACK_WINDOW_HOURS, POLICY_VERSION);
        }

        public boolean isEnabled() {
            return enabled;
        }

        public String getFormKey() {
            return formKey;
        }

        public double getAmountThreshold() {
            return amountThreshold;
        }

        public double getSamplingRate() {
            return samplingRate;
        }

        public int getRollbackWindowHours() {
            return rollbackWindowHours;
        }

        public String getPolicyVersion() {
            return policyVersion;
        }
    }

    /** 路由评估结果（字段与契约 §2.4 output 对齐，另含 blockReasonDetails 解释明细）。 */
    public static final class Result {
        private final String riskLevel;
        private final double riskScore;
        private final int amountScore;
        private final double riskComponent;
        private final double historyComponent;
        private final List<Map<String, Object>> path;
        private final boolean autoApproveEligible;
        private final List<String> blockReasons;
        private final List<Map<String, Object>> blockReasonDetails;

        Result(String riskLevel, double riskScore, int amountScore, double riskComponent,
               double historyComponent, List<Map<String, Object>> path, boolean autoApproveEligible,
               List<String> blockReasons, List<Map<String, Object>> blockReasonDetails) {
            this.riskLevel = riskLevel;
            this.riskScore = riskScore;
            this.amountScore = amountScore;
            this.riskComponent = riskComponent;
            this.historyComponent = historyComponent;
            this.path = path;
            this.autoApproveEligible = autoApproveEligible;
            this.blockReasons = blockReasons;
            this.blockReasonDetails = blockReasonDetails;
        }

        public String getRiskLevel() {
            return riskLevel;
        }

        public double getRiskScore() {
            return riskScore;
        }

        public int getAmountScore() {
            return amountScore;
        }

        public double getRiskComponent() {
            return riskComponent;
        }

        public double getHistoryComponent() {
            return historyComponent;
        }

        public List<Map<String, Object>> getPath() {
            return path;
        }

        public boolean isAutoApproveEligible() {
            return autoApproveEligible;
        }

        public List<String> getBlockReasons() {
            return blockReasons;
        }

        public List<Map<String, Object>> getBlockReasonDetails() {
            return blockReasonDetails;
        }
    }

    // ==================== 打分（契约 §2.4） ====================

    /** 金额分档：≤3000→0；(3000,20000]→20；(20000,100000]→45；&gt;100000→70；null 按 0。 */
    public static int amountScore(Double amount) {
        if (amount == null) {
            return 0;
        }
        double a = amount;
        if (a <= 3000d) {
            return 0;
        }
        if (a <= 20000d) {
            return 20;
        }
        if (a <= 100000d) {
            return 45;
        }
        return 70;
    }

    /** 预审风险分加权：riskScore × 0.3，缺省 0，入参钳制到 [0,100]。 */
    public static double riskComponent(Double riskScore) {
        if (riskScore == null) {
            return 0d;
        }
        double v = clamp(riskScore, 0d, 100d);
        return round2(v * 0.3d);
    }

    /** 历史驳回率加权：historyRejectRate × 100 × 0.2，缺省 0，入参钳制到 [0,1]。 */
    public static double historyComponent(Double historyRejectRate) {
        if (historyRejectRate == null) {
            return 0d;
        }
        double rate = clamp(historyRejectRate, 0d, 1d);
        return round2(rate * 100d * 0.2d);
    }

    /** 总分：三项求和并封顶 100，保留两位小数。 */
    public static double totalScore(Double amount, Double riskScore, Double historyRejectRate) {
        double total = amountScore(amount) + riskComponent(riskScore) + historyComponent(historyRejectRate);
        return round2(Math.min(100d, total));
    }

    /** 档位：&lt;25 LOW；25–59 MEDIUM；≥60 HIGH（边界 25 入 MEDIUM、60 入 HIGH）。 */
    public static String levelOf(double totalScore) {
        if (totalScore < 25d) {
            return LEVEL_LOW;
        }
        if (totalScore < 60d) {
            return LEVEL_MEDIUM;
        }
        return LEVEL_HIGH;
    }

    // ==================== 直通资格（契约 §2.4） ====================

    /**
     * 计算直通拦截原因码（顺序稳定，便于断言与审计）。
     * 资格 = LOW 且金额非空且 ≤ 策略阈值且非跨组织且策略启用。
     */
    public static List<String> blockReasons(Double amount, String riskLevel, boolean crossOrg, Policy policy) {
        List<String> reasons = new ArrayList<>();
        Policy p = policy == null ? Policy.defaults() : policy;
        if (amount == null) {
            reasons.add("AMOUNT_MISSING");
        } else if (amount > p.getAmountThreshold()) {
            reasons.add("AMOUNT_OVER_THRESHOLD");
        }
        if (!LEVEL_LOW.equals(riskLevel)) {
            reasons.add("RISK_NOT_LOW");
        }
        if (crossOrg) {
            reasons.add("CROSS_ORG");
        }
        if (!p.isEnabled()) {
            reasons.add("POLICY_DISABLED");
        }
        return reasons;
    }

    /** 拦截原因的可解释明细（code/reason/ruleRef），与 {@link #blockReasons} 一一对应。 */
    public static List<Map<String, Object>> blockReasonDetails(Double amount, String riskLevel,
                                                               boolean crossOrg, Policy policy) {
        Policy p = policy == null ? Policy.defaults() : policy;
        List<Map<String, Object>> details = new ArrayList<>();
        if (amount == null) {
            details.add(detail("AMOUNT_MISSING", "未提供金额，无法确认是否在直通阈值内", RULE_ELIGIBILITY));
        } else if (amount > p.getAmountThreshold()) {
            details.add(detail("AMOUNT_OVER_THRESHOLD",
                    "金额 " + amount + " 超过直通阈值 " + p.getAmountThreshold(), RULE_ELIGIBILITY));
        }
        if (!LEVEL_LOW.equals(riskLevel)) {
            details.add(detail("RISK_NOT_LOW", "风险等级为 " + riskLevel + "，仅 LOW 风险可自动直通",
                    RULE_ELIGIBILITY));
        }
        if (crossOrg) {
            details.add(detail("CROSS_ORG", "跨组织流程需人工复核，不允许自动直通", RULE_ELIGIBILITY));
        }
        if (!p.isEnabled()) {
            details.add(detail("POLICY_DISABLED", "当前租户/表单的低风险直通策略已停用", RULE_ELIGIBILITY));
        }
        return details;
    }

    /** 资格判定（与 {@link #blockReasons} 同源，避免两套口径）。 */
    public static boolean eligible(Double amount, String riskLevel, boolean crossOrg, Policy policy) {
        return blockReasons(amount, riskLevel, crossOrg, policy).isEmpty();
    }

    // ==================== 路径计算（契约 §2.4） ====================

    /**
     * 按风险等级/跨组织/紧急程度/直通资格/抽检命中计算审批路径。
     *
     * @param riskLevel  已算出的档位
     * @param crossOrg   是否跨组织
     * @param urgent     是否紧急（SLA 减半）
     * @param eligible   是否具备自动直通资格（LOW 且满足金额/组织/策略条件）
     * @param sampled    直通场景是否命中人工抽检
     */
    public static List<Map<String, Object>> buildPath(String riskLevel, boolean crossOrg, boolean urgent,
                                                      boolean eligible, boolean sampled) {
        List<Map<String, Object>> path = new ArrayList<>();
        boolean high = LEVEL_HIGH.equals(riskLevel) || crossOrg;
        if (high) {
            // HIGH 或 crossOrg：部门负责人 + 财务 + 法务/风控 COUNTERSIGN
            path.add(node(1, "部门负责人确认", "dept_leader", "SINGLE",
                    "高风险/跨组织流程需部门负责人复核", SLA_DEPT_LEADER, urgent, RULE_PATH_HIGH));
            path.add(node(2, "财务复核", "finance_review", "SINGLE",
                    "高风险/跨组织流程需财务/归口复核", SLA_FINANCE, urgent, RULE_PATH_HIGH));
            path.add(node(3, "法务/风控会签", "legal_risk", "COUNTERSIGN",
                    "高风险/跨组织流程需法务或风控会签", SLA_LEGAL, urgent, RULE_PATH_HIGH));
            return path;
        }
        if (LEVEL_MEDIUM.equals(riskLevel)) {
            path.add(node(1, "部门负责人确认", "dept_leader", "SINGLE",
                    "中风险流程需部门负责人确认", SLA_DEPT_LEADER, urgent, RULE_PATH_MEDIUM));
            path.add(node(2, "财务/归口复核", "finance_review", "SINGLE",
                    "中风险流程需财务或归口部门复核", SLA_FINANCE, urgent, RULE_PATH_MEDIUM));
            return path;
        }
        // LOW
        if (eligible) {
            path.add(node(1, "低风险直通", "policy_engine", "AUTO",
                    "满足 LOW + 金额阈值 + 非跨组织条件，由规则引擎自动审批", SLA_AUTO, urgent, RULE_PATH_LOW));
            if (sampled) {
                path.add(node(2, "人工抽检", "sampling_reviewer", "SINGLE",
                        "按策略抽检率确定性命中，需人工抽检复核", SLA_SAMPLE, urgent, RULE_PATH_SAMPLE));
            }
            return path;
        }
        path.add(node(1, "部门负责人确认", "dept_leader", "SINGLE",
                "LOW 风险但不满足自动直通条件，转部门负责人人工确认", SLA_DEPT_LEADER, urgent, RULE_PATH_LOW));
        return path;
    }

    private static Map<String, Object> node(int step, String node, String assigneeRole, String mode,
                                            String reason, double baseSlaHours, boolean urgent,
                                            String ruleRef) {
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("step", step);
        n.put("node", node);
        n.put("assigneeRole", assigneeRole);
        n.put("mode", mode);
        n.put("reason", reason + (urgent ? "（紧急流程 SLA 减半）" : ""));
        n.put("slaHours", urgent ? round2(baseSlaHours / 2d) : baseSlaHours);
        n.put("ruleRef", urgent ? RULE_PATH_URGENT : ruleRef);
        return n;
    }

    // ==================== 确定性抽检（契约 §2.5-5） ====================

    /**
     * 确定性哈希抽检：{@code abs(taskId.hashCode()) % 10000 < rate*10000}。
     * 同一 taskId + rate 永远同一结果，不使用随机数，便于审计与测试。
     */
    public static boolean isSampled(String taskId, double samplingRate) {
        if (taskId == null || taskId.isEmpty()) {
            return false;
        }
        double rate = clamp(samplingRate, 0d, 1d);
        if (rate <= 0d) {
            return false;
        }
        if (rate >= 1d) {
            return true;
        }
        int bucket = (int) (Math.abs((long) taskId.hashCode()) % 10000L);
        return bucket < rate * 10000d;
    }

    // ==================== 统一入口 ====================

    /**
     * 执行完整路由评估。
     *
     * @param amount             金额（可空，缺失不参与金额分但会拦截直通）
     * @param riskScore          预审风险分 0..100（可空，缺省 0）
     * @param historyRejectRate  历史驳回率 0..1（可空，缺省 0）
     * @param crossOrg           是否跨组织（可空按 false）
     * @param urgent             是否紧急（可空按 false，仅影响 SLA）
     * @param policy             策略（可空用默认值）
     */
    public static Result evaluate(Double amount, Double riskScore, Double historyRejectRate,
                                  Boolean crossOrg, Boolean urgent, Policy policy) {
        Policy p = policy == null ? Policy.defaults() : policy;
        boolean cross = Boolean.TRUE.equals(crossOrg);
        boolean urgentFlag = Boolean.TRUE.equals(urgent);

        int amountScore = amountScore(amount);
        double riskComponent = riskComponent(riskScore);
        double historyComponent = historyComponent(historyRejectRate);
        double total = round2(Math.min(100d, amountScore + riskComponent + historyComponent));
        String level = levelOf(total);

        List<String> blockReasons = blockReasons(amount, level, cross, p);
        List<Map<String, Object>> details = blockReasonDetails(amount, level, cross, p);
        boolean eligible = blockReasons.isEmpty();
        // 路由展示用抽检标记：仅在具备资格时按 taskId 抽检；评估入参无 taskId 时不展示抽检节点。
        List<Map<String, Object>> path = buildPath(level, cross, urgentFlag, eligible, false);

        return new Result(level, total, amountScore, riskComponent, historyComponent,
                Collections.unmodifiableList(path), eligible,
                Collections.unmodifiableList(blockReasons),
                Collections.unmodifiableList(details));
    }

    /** 直通场景（有 taskId）使用：在路径中追加确定性抽检节点。 */
    public static List<Map<String, Object>> buildApplyPath(String riskLevel, boolean crossOrg, boolean urgent,
                                                           boolean eligible, boolean sampled) {
        return buildPath(riskLevel, crossOrg, urgent, eligible, sampled);
    }

    // ==================== 工具 ====================

    private static Map<String, Object> detail(String code, String reason, String ruleRef) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("reason", reason);
        m.put("ruleRef", ruleRef);
        return m;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double round2(double v) {
        return Math.round(v * 100d) / 100d;
    }
}
