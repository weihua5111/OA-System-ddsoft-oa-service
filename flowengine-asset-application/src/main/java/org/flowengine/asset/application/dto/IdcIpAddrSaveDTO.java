package org.flowengine.asset.application.dto;

/** 写操作入参；record 只做入参，不带业务行为。 */
public record IdcIpAddrSaveDTO(String subnetId, String ip, String mac, String bindAssetId, String bindPort, Integer isPrimary, String status) {
}
