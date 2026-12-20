package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_rack_unit")
public class AssetIdcRackUnitPO extends AssetBasePO {

    private Long rackId;
    private Integer uStart;
    private Integer uCount;
    private Long assetId;
    private String deviceName;
    private String status;
}
