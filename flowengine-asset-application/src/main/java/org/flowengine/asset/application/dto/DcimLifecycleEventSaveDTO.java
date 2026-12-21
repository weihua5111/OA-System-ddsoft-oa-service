package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 生命周期状态留痕 写操作入参；record 只做入参，不带业务行为。 */
public record DcimLifecycleEventSaveDTO(Long deviceId, String fromStatus, String toStatus, String operator, String reason, LocalDateTime eventTime) {
}
