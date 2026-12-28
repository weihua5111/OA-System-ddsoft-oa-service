package org.flowengine.studio.application.ai.context;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 视觉链路预算守卫：单 run 维度限制模型调用次数、token 累计、估算成本与 diff 迭代轮数
 * （产品口径默认 diff ≤3 轮，配置超过 3 时硬夹到 3），超限返回降级决策并如实标注原因码：
 * <ul>
 *   <li>{@code VISUAL_MODEL_CALL_BUDGET_EXCEEDED}：模型调用次数达到上限；</li>
 *   <li>{@code VISUAL_TOKEN_BUDGET_EXCEEDED}：token 累计超过上限；</li>
 *   <li>{@code VISUAL_COST_BUDGET_EXCEEDED}：估算成本超过上限；</li>
 *   <li>{@code VISUAL_DIFF_ROUND_BUDGET_EXCEEDED}：diff 轮次超过上限（默认 3）。</li>
 * </ul>
 * 一旦超限，会话标记为降级（sticky），后续调用/diff 轮一律被拒绝并携带首次降级原因，调用方据此走降级路径
 * （如输出已通过校验的当前最佳草稿 + 降级原因，而不是继续消耗预算）。所有参数来自 {@link ContextProperties}。
 * 20261227-chenweihua STUDIO-AI-13 WP1
 */
@Component
public class VisualBudgetGuard {

    /** 产品口径硬上限：diff 迭代不超过 3 轮。 */
    public static final int HARD_MAX_DIFF_ROUNDS = 3;
    public static final String CODE_OK = "OK";
    public static final String CODE_MODEL_CALLS = "VISUAL_MODEL_CALL_BUDGET_EXCEEDED";
    public static final String CODE_TOKENS = "VISUAL_TOKEN_BUDGET_EXCEEDED";
    public static final String CODE_COST = "VISUAL_COST_BUDGET_EXCEEDED";
    public static final String CODE_DIFF_ROUNDS = "VISUAL_DIFF_ROUND_BUDGET_EXCEEDED";
    private static final Logger LOG = LoggerFactory.getLogger(VisualBudgetGuard.class);

    /** 视觉链路预算策略（由配置构造；diff 轮数硬夹到 ≤3）。 */
    public record Policy(int maxModelCalls, long maxTokens, double maxCostUsd, int maxDiffRounds) {
        public Policy {
            maxModelCalls = Math.max(0, maxModelCalls);
            maxTokens = Math.max(0L, maxTokens);
            maxCostUsd = Double.isFinite(maxCostUsd) ? Math.max(0.0d, maxCostUsd) : 0.0d;
            maxDiffRounds = Math.max(0, Math.min(HARD_MAX_DIFF_ROUNDS, maxDiffRounds));
        }

        public static Policy defaults() {
            return new Policy(8, 60_000L, 1.0d, 3);
        }
    }

    /** 预算快照（用于日志/摘要/降级事件）。 */
    public record Snapshot(
            int modelCallsUsed,
            int maxModelCalls,
            long tokensUsed,
            long maxTokens,
            double costUsedUsd,
            double maxCostUsd,
            int diffRoundsUsed,
            int maxDiffRounds
    ) {
    }

    /** 预算决策：allowed=false 时 degraded=true 且 code/reasons 标明超限原因。 */
    public record Decision(
            boolean allowed,
            boolean degraded,
            String code,
            List<String> reasons,
            Snapshot snapshot
    ) {
        public Decision {
            code = code == null ? CODE_OK : code;
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }

    /** 单 run 预算会话（线程安全：守卫生成/更新时同步）。 */
    public static final class Session {
        private final Policy policy;
        private int modelCallsUsed;
        private long tokensUsed;
        private double costUsedUsd;
        private int diffRoundsUsed;
        private boolean degraded;
        private String degradedCode = CODE_OK;
        private final List<String> reasons = new ArrayList<>();

        private Session(Policy policy) {
            this.policy = policy;
        }

        public Policy policy() {
            return policy;
        }

        public synchronized Snapshot snapshot() {
            return new Snapshot(modelCallsUsed, policy.maxModelCalls(), tokensUsed, policy.maxTokens(),
                    ContextText.round6(costUsedUsd), policy.maxCostUsd(), diffRoundsUsed, policy.maxDiffRounds());
        }
    }

    private final Policy policy;
    private final GenerationCostTracker costTracker;

    @Autowired
    public VisualBudgetGuard(ContextProperties properties, GenerationCostTracker costTracker) {
        this(policyFrom(properties), costTracker);
    }

    public VisualBudgetGuard(Policy policy, GenerationCostTracker costTracker) {
        this.policy = policy == null ? Policy.defaults() : policy;
        this.costTracker = costTracker;
    }

    static Policy policyFrom(ContextProperties properties) {
        if (properties == null) {
            return Policy.defaults();
        }
        return new Policy(properties.getVisualMaxModelCalls(), properties.getVisualMaxTokens(),
                properties.getVisualMaxCostUsd(), properties.getVisualMaxDiffRounds());
    }

    public Policy policy() {
        return policy;
    }

    public Session startRun() {
        return new Session(policy);
    }

    /** 申请一次模型调用：已达调用次数/token/成本上限或已降级时拒绝并返回降级决策。 */
    public Decision beginModelCall(Session session) {
        if (session == null) {
            throw new IllegalArgumentException("视觉预算会话不能为空");
        }
        synchronized (session) {
            if (session.degraded) {
                return deny(session, session.degradedCode, null);
            }
            if (session.modelCallsUsed >= session.policy.maxModelCalls()) {
                return degradeAndDeny(session, CODE_MODEL_CALLS,
                        "模型调用次数已达上限 " + session.policy.maxModelCalls()
                                + "（已用 " + session.modelCallsUsed + "）");
            }
            if (session.policy.maxTokens() > 0 && session.tokensUsed >= session.policy.maxTokens()) {
                return degradeAndDeny(session, CODE_TOKENS,
                        "token 已达上限 " + session.policy.maxTokens() + "（已用 " + session.tokensUsed + "）");
            }
            if (session.policy.maxCostUsd() > 0 && session.costUsedUsd >= session.policy.maxCostUsd()) {
                return degradeAndDeny(session, CODE_COST,
                        "估算成本已达上限 " + session.policy.maxCostUsd() + " USD（已用 "
                                + ContextText.round6(session.costUsedUsd) + "）");
            }
            session.modelCallsUsed++;
            return new Decision(true, false, CODE_OK, List.of(), session.snapshot());
        }
    }

    /** 记录一次模型调用完成（按模型单价估算成本）。 */
    public Decision completeModelCall(Session session, String modelKey, int promptTokens, int completionTokens) {
        double cost = costTracker == null ? 0.0d
                : costTracker.estimateCostUsd(modelKey, promptTokens, completionTokens);
        return completeModelCall(session, promptTokens, completionTokens, cost);
    }

    /** 记录一次模型调用完成（显式成本，便于测试/自定义计费）。超限时返回降级决策。 */
    public Decision completeModelCall(Session session, int promptTokens, int completionTokens, double costUsd) {
        if (session == null) {
            throw new IllegalArgumentException("视觉预算会话不能为空");
        }
        synchronized (session) {
            int prompt = Math.max(0, promptTokens);
            int completion = Math.max(0, completionTokens);
            double cost = Double.isFinite(costUsd) ? Math.max(0.0d, costUsd) : 0.0d;
            session.tokensUsed += (long) prompt + completion;
            session.costUsedUsd = ContextText.round6(session.costUsedUsd + cost);
            String exceededCode = null;
            String exceededReason = null;
            if (session.policy.maxTokens() > 0 && session.tokensUsed > session.policy.maxTokens()) {
                exceededCode = CODE_TOKENS;
                exceededReason = "token 累计 " + session.tokensUsed + " 超过上限 " + session.policy.maxTokens();
            } else if (session.policy.maxCostUsd() > 0 && session.costUsedUsd > session.policy.maxCostUsd()) {
                exceededCode = CODE_COST;
                exceededReason = "估算成本 " + ContextText.round6(session.costUsedUsd)
                        + " USD 超过上限 " + session.policy.maxCostUsd() + " USD";
            }
            if (exceededCode != null) {
                return degradeAndDeny(session, exceededCode, exceededReason);
            }
            if (session.degraded) {
                return deny(session, session.degradedCode, null);
            }
            return new Decision(true, false, CODE_OK, List.of(), session.snapshot());
        }
    }

    /** 申请第 round 轮 diff（1-based）：超过策略上限（默认 ≤3）或已降级时拒绝并返回降级决策。 */
    public Decision beginDiffRound(Session session, int round) {
        if (session == null) {
            throw new IllegalArgumentException("视觉预算会话不能为空");
        }
        if (round < 1) {
            throw new IllegalArgumentException("diff 轮次必须从 1 开始: " + round);
        }
        synchronized (session) {
            if (session.degraded) {
                return deny(session, session.degradedCode, null);
            }
            if (session.policy.maxDiffRounds() <= 0 || round > session.policy.maxDiffRounds()) {
                return degradeAndDeny(session, CODE_DIFF_ROUNDS,
                        "diff 轮次 " + round + " 超过上限 " + session.policy.maxDiffRounds()
                                + "（产品口径默认 ≤" + HARD_MAX_DIFF_ROUNDS + " 轮）");
            }
            session.diffRoundsUsed = Math.max(session.diffRoundsUsed, round);
            return new Decision(true, false, CODE_OK, List.of(), session.snapshot());
        }
    }

    private static Decision degradeAndDeny(Session session, String code, String reason) {
        if (!session.degraded) {
            session.degraded = true;
            session.degradedCode = code;
        }
        if (reason != null && !reason.isBlank()) {
            session.reasons.add(code + ": " + reason);
            LOG.warn("Studio AI 视觉链路预算降级: code={} reason={} snapshot={}", code, reason, session.snapshot());
        }
        return new Decision(false, true, session.degradedCode, List.copyOf(session.reasons), session.snapshot());
    }

    private static Decision deny(Session session, String code, String extraReason) {
        if (extraReason != null && !extraReason.isBlank()) {
            session.reasons.add(code + ": " + extraReason);
        }
        List<String> reasons = session.reasons.isEmpty()
                ? List.of(code + ": 会话已降级，拒绝继续消耗预算")
                : List.copyOf(session.reasons);
        return new Decision(false, true, code, reasons, session.snapshot());
    }
}
