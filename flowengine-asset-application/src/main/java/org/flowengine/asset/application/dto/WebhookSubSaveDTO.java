package org.flowengine.asset.application.dto;

/** Webhook 订阅；事件类型逗号分隔，回调失败累计便于运维排查；record 只做入参，不带业务行为。 */
public record WebhookSubSaveDTO(String subName, String eventTypes, String endpointUrl, String secret, String remark) {
}
