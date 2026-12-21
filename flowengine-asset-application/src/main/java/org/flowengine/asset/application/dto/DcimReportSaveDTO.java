package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 报表与大屏 写操作入参；record 只做入参，不带业务行为。 */
public record DcimReportSaveDTO(String reportType, String name, LocalDateTime generatedAt, String summary) {
}
