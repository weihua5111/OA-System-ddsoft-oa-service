package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_port")
public class AssetIdcPortPO extends AssetBasePO {

    private Long assetId;
    private String portName;
    private String portType;
    private String speed;
    private String mac;
    private String status;
}
