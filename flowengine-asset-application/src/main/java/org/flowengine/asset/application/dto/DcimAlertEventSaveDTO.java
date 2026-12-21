package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 告警闭环 写操作入参；record 只做入参，不带业务行为。 */
public record DcimAlertEventSaveDTO(String alertNo, Long pointId, String level, String message, LocalDateTime triggerTime, String status, String assignee, String dedupKey, Boolean suppressed, String confirmBy, LocalDateTime confirmTime, String closeRemark, LocalDateTime closeTime) {
}
