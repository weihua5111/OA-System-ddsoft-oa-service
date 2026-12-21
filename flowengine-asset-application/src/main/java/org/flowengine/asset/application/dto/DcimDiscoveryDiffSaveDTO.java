package org.flowengine.asset.application.dto;


/** DCIM 发现差异确认 写操作入参；record 只做入参，不带业务行为。 */
public record DcimDiscoveryDiffSaveDTO(Long taskId, Long deviceId, String diffType, String detail, Boolean confirmed) {
}
