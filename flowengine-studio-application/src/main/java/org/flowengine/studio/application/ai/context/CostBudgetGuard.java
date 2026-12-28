package org.flowengine.studio.application.ai.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 成本预算守卫：按配置阈值评估日累计 / 单 run 的 token 与估算成本，超出返回明确的告警或降级标记
 * （不静默）：{@code OK → WARN（达到告警比例）→ DEGRADED（超预算）}，reasons 给出可审计的原因。
 * 阈值全部来自 {@link ContextProperties}，<=0 的阈值表示关闭该项。超出时写一条不含敏感数据的 warn 日志。
 * 20261227-chenweihua STUDIO-AI-13 WP2
 */
@Component
public class CostBudgetGuard {

    public static final String LEVEL_OK = "OK";
    public static final String LEVEL_WARN = "WARN";
    public static final String LEVEL_DEGRADED = "DEGRADED";
    private static final Logger LOG = LoggerFactory.getLogger(CostBudgetGuard.class);
    private static final double DEFAULT_WARN_RATIO = 0.8d;

    /** 预算决策：alert=需要告警（WARN 或 DEGRADED）；degrade=超预算需降级。 */
    public record BudgetDecision(
            boolean alert,
            boolean degrade,
            String level,
            List<String> reasons,
            long totalTokens,
            double estimatedCostUsd,
            long tokenBudget,
            double costBudgetUsd
    ) {
        public BudgetDecision {
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }

    private final ContextProperties properties;

    @Autowired
    public CostBudgetGuard(ContextProperties properties) {
        this.properties = properties == null ? new ContextProperties() : properties;
    }

    /** 评估日累计报告（token 与估算成本）。 */
    public BudgetDecision evaluateDaily(GenerationCostTracker.CostReport report) {
        long tokens = report == null ? 0L : report.totalTokens();
        double cost = report == null ? 0.0d : report.estimatedCostUsd();
        return evaluate(tokens, cost, properties.getDailyTokenBudget(), properties.getDailyCostBudgetUsd(), "DAILY");
    }

    /** 评估单 run 预估 token/成本。 */
    public BudgetDecision evaluateRun(int promptTokens, int completionTokens, double estimatedCostUsd) {
        long tokens = (long) Math.max(0, promptTokens) + Math.max(0, completionTokens);
        double cost = Double.isFinite(estimatedCostUsd) ? Math.max(0.0d, estimatedCostUsd) : 0.0d;
        return evaluate(tokens, cost, properties.getRunTokenBudget(), properties.getRunCostBudgetUsd(), "RUN");
    }

    /** 合并日累计与单 run 评估：任一降级即降级，否则任一告警即告警。 */
    public BudgetDecision evaluateCombined(GenerationCostTracker.CostReport daily,
                                           int promptTokens, int completionTokens, double runCostUsd) {
        BudgetDecision dailyDecision = evaluateDaily(daily);
        BudgetDecision runDecision = evaluateRun(promptTokens, completionTokens, runCostUsd);
        List<String> reasons = new ArrayList<>(dailyDecision.reasons());
        reasons.addAll(runDecision.reasons());
        boolean degrade = dailyDecision.degrade() || runDecision.degrade();
        boolean alert = degrade || dailyDecision.alert() || runDecision.alert();
        String level = degrade ? LEVEL_DEGRADED : alert ? LEVEL_WARN : LEVEL_OK;
        return new BudgetDecision(alert, degrade, level, reasons,
                dailyDecision.totalTokens(), dailyDecision.estimatedCostUsd(),
                dailyDecision.tokenBudget(), dailyDecision.costBudgetUsd());
    }

    private BudgetDecision evaluate(long tokens, double cost, long tokenBudget, double costBudgetUsd, String scope) {
        List<String> reasons = new ArrayList<>();
        boolean degrade = false;
        boolean warn = false;
        double ratio = properties.getBudgetWarnRatio();
        if (!(ratio > 0.0d && ratio <= 1.0d)) {
            ratio = DEFAULT_WARN_RATIO;
        }
        if (tokenBudget > 0) {
            if (tokens > tokenBudget) {
                degrade = true;
                reasons.add(scope + "_TOKEN_BUDGET_EXCEEDED(tokens=" + tokens + ">" + tokenBudget + ")");
            } else if (tokens >= ratio * tokenBudget) {
                warn = true;
                reasons.add(scope + "_TOKEN_BUDGET_WARN(tokens=" + tokens + ">="
                        + Math.round(ratio * tokenBudget) + ")");
            }
        }
        if (costBudgetUsd > 0) {
            if (cost > costBudgetUsd) {
                degrade = true;
                reasons.add(scope + "_COST_BUDGET_EXCEEDED(costUsd=" + ContextText.round6(cost)
                        + ">" + ContextText.round6(costBudgetUsd) + ")");
            } else if (cost >= ratio * costBudgetUsd) {
                warn = true;
                reasons.add(scope + "_COST_BUDGET_WARN(costUsd=" + ContextText.round6(cost)
                        + ">=" + ContextText.round6(ratio * costBudgetUsd) + ")");
            }
        }
        String level = degrade ? LEVEL_DEGRADED : warn ? LEVEL_WARN : LEVEL_OK;
        boolean alert = !LEVEL_OK.equals(level);
        if (alert) {
            LOG.warn("Studio AI 成本预算告警: level={} scope={} reasons={}", level, scope, reasons);
        }
        return new BudgetDecision(alert, degrade, level, reasons,
                tokens, ContextText.round6(cost), tokenBudget, ContextText.round6(costBudgetUsd));
    }
}
