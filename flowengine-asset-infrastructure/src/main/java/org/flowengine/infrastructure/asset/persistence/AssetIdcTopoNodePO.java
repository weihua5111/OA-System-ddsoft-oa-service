package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_topo_node")
public class AssetIdcTopoNodePO extends AssetBasePO {

    private Long assetId;
    private BigDecimal posX;
    private BigDecimal posY;
    private String status;
}
