package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_change_impact")
public class AssetItsChangeImpactPO extends AssetBasePO {

    private Long assetId;
    private String changeDesc;
    private String impactLevel;
    private String affectedAssetIds;
    private String status;
}
