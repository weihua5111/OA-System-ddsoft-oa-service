package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** IP 网段；CIDR 自研解析，网络地址/广播地址不参与分配；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcIpSubnet extends AssetBaseEntity {

    private String subnetCidr;
    private String subnetName;
    private String gateway;
    private Integer vlanId;
    private String ipVersion;
    private String status;
}
