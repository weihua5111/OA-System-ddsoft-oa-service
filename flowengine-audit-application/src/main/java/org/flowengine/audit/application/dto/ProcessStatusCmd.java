package org.flowengine.audit.application.dto;

/** 流程状态变更入参。 */
public record ProcessStatusCmd(String status, String reason) {
}
