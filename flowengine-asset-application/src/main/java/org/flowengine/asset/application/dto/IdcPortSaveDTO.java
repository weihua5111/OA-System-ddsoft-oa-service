package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record IdcPortSaveDTO(String assetId, String portName, String portType, String speed, String mac, String status) {
}
