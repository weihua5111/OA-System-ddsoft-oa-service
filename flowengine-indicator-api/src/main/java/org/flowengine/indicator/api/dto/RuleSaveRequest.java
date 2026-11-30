package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndAlertRule;

/**
 * 保存预警规则请求体（契约 alertRuleSave：{rule}）。
 */
public record RuleSaveRequest(IndAlertRule rule) {
}