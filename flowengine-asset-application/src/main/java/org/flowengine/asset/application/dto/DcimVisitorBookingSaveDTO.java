package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 访客预约 写操作入参；record 只做入参，不带业务行为。 */
public record DcimVisitorBookingSaveDTO(String visitorNo, String name, String company, LocalDateTime visitTime, String escort, String approvalStatus, String accessStatus) {
}
