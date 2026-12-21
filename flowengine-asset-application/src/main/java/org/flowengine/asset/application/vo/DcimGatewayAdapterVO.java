package org.flowengine.asset.application.vo;

/** 动环网关协议适配器契约（南向）；state=待接入/已就绪，未接入设备前不伪造采集。 */
public record DcimGatewayAdapterVO(String code, String name, String device, String mode, String state) {
}
