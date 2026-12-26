package org.flowengine.audit.application.dto;

/**
 * 缺陷认定审批入参：重大缺陷必须经审批动作（approved=true + opinion），不可省略。
 */
public record DeficiencyCertifyCmd(Boolean approved, String opinion) {
}
