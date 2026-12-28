package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * STUDIO-AI-11-WP2：修复轮最终结果（成功/失败分类、轮次、最终文档与剩余错误）。
 * <p>失败时 {@link #failureCategory()} 为 {@link FailureCategory#REPAIR_EXHAUSTED}（修复轮超过上限 ≤2），
 * {@link #underlyingFailureCategory()} 保留最后一个阻塞错误的分类，便于上游归类与指标统计。
 * 20261227-chenweihua
 */
public final class RepairOutcome {

    public enum Status {
        SUCCEEDED,
        FAILED
    }

    private final Status status;
    private final boolean repaired;
    private final int roundsUsed;
    private final int maxRounds;
    private final JsonNode document;
    private final StudioAiValidationResult validation;
    private final List<RepairRoundRecord> rounds;
    private final FailureCategory failureCategory;
    private final FailureCategory underlyingFailureCategory;
    private final String failureCode;
    private final boolean retryable;

    private RepairOutcome(Status status, boolean repaired, int roundsUsed, int maxRounds,
                          JsonNode document, StudioAiValidationResult validation,
                          List<RepairRoundRecord> rounds, FailureCategory failureCategory,
                          FailureCategory underlyingFailureCategory, String failureCode, boolean retryable) {
        this.status = status;
        this.repaired = repaired;
        this.roundsUsed = roundsUsed;
        this.maxRounds = maxRounds;
        this.document = document;
        this.validation = validation;
        this.rounds = rounds == null ? List.of() : List.copyOf(rounds);
        this.failureCategory = failureCategory;
        this.underlyingFailureCategory = underlyingFailureCategory;
        this.failureCode = failureCode;
        this.retryable = retryable;
    }

    static RepairOutcome succeeded(StudioAiValidationResult validation, int roundsUsed,
                                   boolean repaired, List<RepairRoundRecord> rounds) {
        return new RepairOutcome(Status.SUCCEEDED, repaired, roundsUsed,
                StudioAiRepairOrchestrator.MAX_REPAIR_ROUNDS, validation.normalizedDocument(),
                validation, rounds, null, null, null, false);
    }

    static RepairOutcome failed(StudioAiValidationResult validation, int roundsUsed, int maxRounds,
                                List<RepairRoundRecord> rounds, FailureCategory failureCategory,
                                FailureCategory underlyingFailureCategory, String failureCode,
                                boolean retryable) {
        JsonNode document = validation.normalizedDocument();
        return new RepairOutcome(Status.FAILED, false, roundsUsed, maxRounds, document, validation,
                rounds, failureCategory, underlyingFailureCategory, failureCode, retryable);
    }

    public Status status() {
        return status;
    }

    public boolean ok() {
        return status == Status.SUCCEEDED;
    }

    /** 是否经过模型修复轮（确定性归一化直接通过时为 false）。 */
    public boolean repaired() {
        return repaired;
    }

    public int roundsUsed() {
        return roundsUsed;
    }

    public int maxRounds() {
        return maxRounds;
    }

    public JsonNode document() {
        return document;
    }

    public StudioAiValidationResult validation() {
        return validation;
    }

    public List<RepairRoundRecord> rounds() {
        return rounds;
    }

    public FailureCategory failureCategory() {
        return failureCategory;
    }

    public FailureCategory underlyingFailureCategory() {
        return underlyingFailureCategory;
    }

    public String failureCode() {
        return failureCode;
    }

    public boolean retryable() {
        return retryable;
    }
}
