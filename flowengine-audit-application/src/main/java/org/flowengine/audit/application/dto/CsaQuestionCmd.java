package org.flowengine.audit.application.dto;

import java.math.BigDecimal;

/**
 * CSA 题目保存入参（id 为空为新增，否则为修改）。
 */
public record CsaQuestionCmd(
        String id,
        String code,
        String dimension,
        String title,
        String description,
        BigDecimal weight,
        String scoreStd,
        Integer evidenceRequired,
        String evidenceDesc,
        String riskId,
        String controlId,
        Integer sort,
        String status
) {
}
