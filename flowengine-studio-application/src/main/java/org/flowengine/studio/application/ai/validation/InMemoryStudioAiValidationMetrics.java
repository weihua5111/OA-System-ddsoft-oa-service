package org.flowengine.studio.application.ai.validation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * STUDIO-AI-11：默认轻量指标实现（只打内存计数与 debug/info 日志；不落库、不记敏感原文、不新增依赖）。
 * 20261227-chenweihua
 */
public class InMemoryStudioAiValidationMetrics implements StudioAiValidationMetrics {

    private static final Logger log = LoggerFactory.getLogger(InMemoryStudioAiValidationMetrics.class);

    private final ConcurrentHashMap<String, LongAdder> counters = new ConcurrentHashMap<>();

    private void inc(String key) {
        counters.computeIfAbsent(key, ignored -> new LongAdder()).increment();
    }

    @Override
    public void recordValidation(StudioAiValidationResult result) {
        if (result == null) {
            return;
        }
        inc("validation.total");
        inc(result.ok() ? "validation.ok" : "validation.failed");
        for (StudioAiValidationIssue issue : result.issues()) {
            if (issue.category() != null) {
                inc("validation.issue." + issue.category().name());
            }
        }
        log.debug("[StudioAiValidation] ok={} issues={} categories={}",
                result.ok(), result.issues().size(), result.failureCategories());
    }

    @Override
    public void recordRepairRound(int round, boolean succeeded, FailureCategory category) {
        inc("repair.round.total");
        inc("repair.round." + Math.max(0, Math.min(round, StudioAiRepairOrchestrator.MAX_REPAIR_ROUNDS)));
        inc(succeeded ? "repair.round.success" : "repair.round.failed");
        if (category != null) {
            inc("repair.round.failure." + category.name());
        }
        log.debug("[StudioAiRepair] round={} succeeded={} category={}", round, succeeded, category);
    }

    @Override
    public void recordRepairOutcome(RepairOutcome outcome) {
        if (outcome == null) {
            return;
        }
        inc("repair.total");
        inc("repair." + outcome.status().name().toLowerCase(Locale.ROOT));
        if (outcome.failureCategory() != null) {
            inc("repair.failure." + outcome.failureCategory().name());
        }
        if (outcome.roundsUsed() > 0) {
            inc("repair.rounds.used." + outcome.roundsUsed());
        }
        log.info("[StudioAiRepair] status={} roundsUsed={} failureCategory={} failureCode={}",
                outcome.status(), outcome.roundsUsed(), outcome.failureCategory(), outcome.failureCode());
    }

    @Override
    public void recordDegradation(boolean partial, boolean retryable) {
        inc("degradation.total");
        if (partial) {
            inc("degradation.partial");
        }
        if (retryable) {
            inc("degradation.retryable");
        }
        log.debug("[StudioAiDegradation] partial={} retryable={}", partial, retryable);
    }

    @Override
    public long counter(String key) {
        LongAdder adder = counters.get(key);
        return adder == null ? 0L : adder.sum();
    }

    @Override
    public Map<String, Long> snapshot() {
        Map<String, Long> snapshot = new TreeMap<>();
        counters.forEach((key, value) -> snapshot.put(key, value.sum()));
        return snapshot;
    }

    /** 清空计数（仅测试/诊断用）。 */
    public void reset() {
        counters.clear();
    }
}
