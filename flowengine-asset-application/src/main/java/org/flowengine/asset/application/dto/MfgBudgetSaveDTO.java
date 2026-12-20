package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record MfgBudgetSaveDTO(String budgetCode, String budgetName, Integer fiscalYear, BigDecimal totalAmount, String status) {
}
