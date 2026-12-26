package org.flowengine.audit.application.dto;

/**
 * 风险状态流转入参。
 */
public record RiskStatusCmd(String status, String reason) {
}