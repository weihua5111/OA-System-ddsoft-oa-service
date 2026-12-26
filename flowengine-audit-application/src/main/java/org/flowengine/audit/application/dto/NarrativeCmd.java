package org.flowengine.audit.application.dto;

/** 单条流程叙述入参（风险点/控制点 + 映射到 audit_risk、audit_control 的主键串）。 */
public record NarrativeCmd(
        String id,
        Integer seq,
        String narrative,
        String riskPoints,
        String controlPoints,
        String riskIds,
        String controlIds) {
}
