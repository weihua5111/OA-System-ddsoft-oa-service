package org.flowengine.audit.application.dto;

import java.math.BigDecimal;

/**
 * CSA 单条答卷响应（题级）。
 */
public record CsaResponseItem(
        String questionId,
        BigDecimal score,
        String evidenceIds,
        String comment
) {
}
