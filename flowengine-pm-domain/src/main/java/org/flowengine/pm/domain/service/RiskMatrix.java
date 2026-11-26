package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 风险矩阵（20261127-chenweihua）：评分=概率×影响；阈值默认 ≥15 红 / 8–14 黄 / ≤7 绿，可配。
 */
public class RiskMatrix {

    public record Scored(int score, String level) {
    }

    public Scored score(int probability, int impact, Integer redThreshold, Integer yellowThreshold) {
        if (probability < 1 || probability > 5 || impact < 1 || impact > 5) {
            throw new ServiceException("概率与影响取值范围为 1–5");
        }
        int red = redThreshold == null ? 15 : redThreshold;
        int yellow = yellowThreshold == null ? 8 : yellowThreshold;
        int score = probability * impact;
        String level = score >= red ? "red" : score >= yellow ? "yellow" : "green";
        return new Scored(score, level);
    }
}