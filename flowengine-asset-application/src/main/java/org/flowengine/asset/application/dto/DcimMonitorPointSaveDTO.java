package org.flowengine.asset.application.dto;


/** DCIM 动环监测点 写操作入参；record 只做入参，不带业务行为。 */
public record DcimMonitorPointSaveDTO(String pointName, String type, Long deviceId, String integrationSource, String threshold, String status, String value, Boolean isDemo) {
}
