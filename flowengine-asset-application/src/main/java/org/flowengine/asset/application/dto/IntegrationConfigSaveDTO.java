package org.flowengine.asset.application.dto;

/** 外部系统集成配置；认证信息以 JSON 存放，查询脱敏；record 只做入参，不带业务行为。 */
public record IntegrationConfigSaveDTO(String configCode, String configName, String integrationType, String endpointUrl, String authConfig, String remark) {
}
