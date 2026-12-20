package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** IP 地址；状态区分空闲/占用/预留/冲突，主 IP 每资产每网段唯一；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetIdcIpAddr extends AssetBaseEntity {

    private Long subnetId;
    private String ip;
    private String mac;
    private Long bindAssetId;
    private String bindPort;
    private Integer isPrimary;
    private String status;
}
