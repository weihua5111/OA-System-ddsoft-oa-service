package org.flowengine.workflow.domain.model.config;

import java.time.LocalDateTime;

/**
 * 外部系统配置保存入参的领域视图（wfapi1 M3 批次，op1 领域接口先例）。
 *
 * <p>api 层 @RequestBody 绑定的应用层 DTO 实现本接口，落库转换由
 * infrastructure 适配器面向本接口完成，应用层不再逐字段构造 PO
 * （消除 application→infrastructure 的 PO setter 依赖边）。
 * 字段集与 ExternalConfigPO 的保存路径消费字段一一对应。
 */
public interface ExternalConfigSaveData {

    String getConfigId();

    String getExternalSystem();

    String getApiKey();

    String getSecretKey();

    String getCallbackUrl();

    String getAuthType();

    String getAllowedProcIds();

    Integer getEnabled();

    Integer getStatus();

    String getDescription();

    Integer getDelFlag();

    LocalDateTime getCreateTime();

    LocalDateTime getUpdateTime();

    String getCreateBy();

    String getUpdateBy();
}