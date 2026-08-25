package org.flowengine.oaproject.task.application.dto;

import java.math.BigDecimal;

/**
 * 成本金额组（B-P4-02）
 *
 * @param amount 实际金额
 * @param est    预估金额
 * @author 陈伟华
 * @since JDK 25
 */
public record CostAmountVO(
        BigDecimal amount,
        BigDecimal est
) {
}