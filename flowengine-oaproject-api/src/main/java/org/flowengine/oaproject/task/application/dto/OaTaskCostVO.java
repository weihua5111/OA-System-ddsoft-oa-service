package org.flowengine.oaproject.task.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 成本台账视图（B-P4-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCostVO(
        Long id,
        Long taskId,
        String costType,
        BigDecimal amount,
        BigDecimal estAmount,
        String currency,
        String description,
        LocalDate costDate,
        Long createBy,
        LocalDateTime createTime
) {
}