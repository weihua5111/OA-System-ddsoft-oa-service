package org.flowengine.asset.application.dto;


/** DCIM 带外命令台账 写操作入参；record 只做入参，不带业务行为。 */
public record DcimOobTaskSaveDTO(String taskNo, Long deviceId, String command, String status, String operator, String gatewayStatus, String execResult) {
}
