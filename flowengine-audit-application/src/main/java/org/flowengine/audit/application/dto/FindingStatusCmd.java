package org.flowengine.audit.application.dto;

/**
 * 外审发现状态流转入参。
 */
public record FindingStatusCmd(String status, String note) {
}
