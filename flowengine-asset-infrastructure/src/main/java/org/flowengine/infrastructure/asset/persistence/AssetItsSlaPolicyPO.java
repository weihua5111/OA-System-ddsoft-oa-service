package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_sla_policy")
public class AssetItsSlaPolicyPO extends AssetBasePO {

    private String policyName;
    private String priority;
    private String site;
    private String bizLine;
    private Integer responseMin;
    private Integer resolveMin;
    private Integer escalateMin;
    private String escalateTo;
    private String status;
}
