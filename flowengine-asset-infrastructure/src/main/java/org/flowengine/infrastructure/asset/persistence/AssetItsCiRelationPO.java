package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_ci_relation")
public class AssetItsCiRelationPO extends AssetBasePO {

    private Long fromAssetId;
    private Long toAssetId;
    private String relationType;
    private String status;
}
