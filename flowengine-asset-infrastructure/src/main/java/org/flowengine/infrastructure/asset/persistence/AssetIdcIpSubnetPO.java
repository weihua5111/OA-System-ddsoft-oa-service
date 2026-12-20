package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_ip_subnet")
public class AssetIdcIpSubnetPO extends AssetBasePO {

    private String subnetCidr;
    private String subnetName;
    private String gateway;
    private Integer vlanId;
    private String ipVersion;
    private String status;
}
