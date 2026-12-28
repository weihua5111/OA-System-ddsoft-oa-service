package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * STUDIO-AI-11-WP2：修复轮编排器（错误回喂 + 确定性归一化 + 修复轮上限硬编码 2）。
 * <p>
 * 流程：
 * <ol>
 *   <li>校验初始候选（校验器内部先做确定性归一化：类型规范值、未知 props 剥离、autoLayout 子节点绝对坐标剥离）；</li>
 *   <li>归一化后通过 → 直接成功（不消耗模型修复轮）；</li>
 *   <li>否则最多进入 {@link #MAX_REPAIR_ROUNDS}（=2）轮模型修复：构造 {@link RepairFeedback} 错误回喂给
 *       {@link RepairProposalPort}，再校验修正提案；任一轮通过即成功并记录轮次；</li>
 *   <li>两轮后仍未通过 → 返回 FAILED + {@link FailureCategory#REPAIR_EXHAUSTED} 失败分类，保留最后一份
 *       归一化文档与剩余错误，不静默丢错误。</li>
 * </ol>
 * 20261227-chenweihua
 */
public final class StudioAiRepairOrchestrator {

    /** 修复轮上限硬编码 2（STUDIO-AI-11 硬约束，不配置化）。 */
    public static final int MAX_REPAIR_ROUNDS = 2;

    private final GenerationValidatorPort validator;
    private final StudioAiValidationMetrics metrics;

    public StudioAiRepairOrchestrator(GenerationValidatorPort validator) {
        this(validator, StudioAiValidationMetrics.defaults());
    }

    public StudioAiRepairOrchestrator(GenerationValidatorPort validator, StudioAiValidationMetrics metrics) {
        this.validator = Objects.requireNonNull(validator, "validator");
        this.metrics = metrics == null ? StudioAiValidationMetrics.noop() : metrics;
    }

    public int maxRepairRounds() {
        return MAX_REPAIR_ROUNDS;
    }

    public StudioAiValidationMetrics metrics() {
        return metrics;
    }

    /** 构造一轮错误回喂（供上层在自定义编排流程中复用）。 */
    public RepairFeedback buildFeedback(JsonNode candidate, StudioAiValidationResult validation, int round) {
        List<StudioAiValidationIssue> errors = validation == null ? List.of() : validation.errors();
        return new RepairFeedback(round, MAX_REPAIR_ROUNDS, candidate, errors, RepairFeedback.DEFAULT_INSTRUCTION);
    }

    /**
     * 执行校验 + 确定性归一化 + 最多 2 轮修复。
     *
     * @param candidate    模型产出的不可信候选文档（UI Document v2 对象或节点数组）
     * @param proposalPort 修复提案端口（可为模型调用适配器；必需，传 null 视为编程错误）
     */
    public RepairOutcome repair(JsonNode candidate, RepairProposalPort proposalPort) {
        Objects.requireNonNull(proposalPort, "proposalPort");
        StudioAiValidationResult result = validator.validate(candidate);
        if (result.ok()) {
            RepairOutcome outcome = RepairOutcome.succeeded(result, 0, false, List.of());
            metrics.recordRepairOutcome(outcome);
            return outcome;
        }
        JsonNode current = result.normalizedDocument() != null ? result.normalizedDocument() : candidate;
        List<RepairRoundRecord> rounds = new ArrayList<>();
        StudioAiValidationResult lastResult = result;
        boolean proposalUnavailable = false;
        int roundsUsed = 0;
        for (int round = 1; round <= MAX_REPAIR_ROUNDS; round++) {
            roundsUsed = round;
            RepairFeedback feedback = buildFeedback(current, lastResult, round);
            JsonNode proposal = proposalPort.propose(feedback);
            if (proposal == null || proposal.isNull() || proposal.isMissingNode()) {
                proposalUnavailable = true;
                rounds.add(new RepairRoundRecord(round, false, false,
                        lastResult.primaryFailureCategory(), lastResult.errors()));
                metrics.recordRepairRound(round, false, FailureCategory.REPAIR_EXHAUSTED);
                break;
            }
            StudioAiValidationResult repaired = validator.validate(proposal);
            rounds.add(new RepairRoundRecord(round, true, repaired.ok(),
                    repaired.ok() ? null : repaired.primaryFailureCategory(), repaired.issues()));
            metrics.recordRepairRound(round, repaired.ok(),
                    repaired.ok() ? null : repaired.primaryFailureCategory());
            if (repaired.ok()) {
                RepairOutcome outcome = RepairOutcome.succeeded(repaired, round, true, rounds);
                metrics.recordRepairOutcome(outcome);
                return outcome;
            }
            lastResult = repaired;
            current = repaired.normalizedDocument() != null ? repaired.normalizedDocument() : proposal;
        }
        String failureCode = proposalUnavailable ? "REPAIR_PROPOSAL_UNAVAILABLE" : "REPAIR_ROUNDS_EXCEEDED";
        RepairOutcome outcome = RepairOutcome.failed(lastResult, roundsUsed, MAX_REPAIR_ROUNDS,
                rounds, FailureCategory.REPAIR_EXHAUSTED, lastResult.primaryFailureCategory(),
                failureCode, proposalUnavailable);
        metrics.recordRepairOutcome(outcome);
        return outcome;
    }
}
