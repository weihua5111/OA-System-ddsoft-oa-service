package org.flowengine.audit.application.dto;

import java.util.List;

/** SoD 规则新增/修改入参（含互斥对）。 */
public record SodRuleCmd(
        String code,
        String name,
        String ruleType,
        String description,
        String riskLevel,
        Integer allowWaive,
        String status,
        List<PairCmd> pairs) {
}
