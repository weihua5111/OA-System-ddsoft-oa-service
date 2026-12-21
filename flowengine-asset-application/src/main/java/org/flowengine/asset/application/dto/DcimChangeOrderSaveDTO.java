package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 变更单 写操作入参；record 只做入参，不带业务行为。 */
public record DcimChangeOrderSaveDTO(String changeNo, String type, Long deviceId, LocalDateTime planTime, String status, String bpmnInstanceId, String approver, String riskLevel) {
}
