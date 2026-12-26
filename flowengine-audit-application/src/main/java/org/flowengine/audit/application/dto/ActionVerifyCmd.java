package org.flowengine.audit.application.dto;

/**
 * 整改措施验证入参：结论 PASS/FAIL + 验证说明。
 */
public record ActionVerifyCmd(String conclusion, String note) {
}
