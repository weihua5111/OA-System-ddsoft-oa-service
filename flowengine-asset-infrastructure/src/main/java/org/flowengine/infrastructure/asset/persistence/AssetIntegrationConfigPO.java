package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_integration_config")
public class AssetIntegrationConfigPO extends AssetBasePO {

    private String configCode;
    private String configName;
    private String integrationType;
    private String endpointUrl;
    private String authConfig;
    private String status;
    private String remark;
}