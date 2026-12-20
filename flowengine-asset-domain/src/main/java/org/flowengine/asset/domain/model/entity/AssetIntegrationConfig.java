package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/** 外部系统集成配置；认证信息以 JSON 存放，查询脱敏；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIntegrationConfig extends AssetBaseEntity {

    private String configCode;
    private String configName;
    private String integrationType;
    private String endpointUrl;
    private String authConfig;
    private String status;
    private String remark;
}