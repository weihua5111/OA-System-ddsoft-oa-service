package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_ip_addr")
public class AssetIdcIpAddrPO extends AssetBasePO {

    private Long subnetId;
    private String ip;
    private String mac;
    private Long bindAssetId;
    private String bindPort;
    private Integer isPrimary;
    private String status;
}
