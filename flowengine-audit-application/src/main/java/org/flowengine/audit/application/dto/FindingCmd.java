package org.flowengine.audit.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 外审发现新增/修改入参。
 */
public record FindingCmd(
        String title,
        String sourceType,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal amount,
        String amountType,
        String description,
        String ownerDept,
        String ownerName,
        String status,
        String remark) {
}
