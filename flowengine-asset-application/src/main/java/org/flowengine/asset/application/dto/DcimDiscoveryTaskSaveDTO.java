package org.flowengine.asset.application.dto;

import java.time.LocalDateTime;
/** DCIM 自动发现任务 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDiscoveryTaskSaveDTO(String taskNo, String protocol, String targetRange, Integer interval, String status, LocalDateTime lastScan) {
}
