package org.flowengine.meeting.application.dto;

/**
 * 单个参与人输入，批量添加时复用。
 */
public record ParticipantInput(String name, String dept, String role) {
}
