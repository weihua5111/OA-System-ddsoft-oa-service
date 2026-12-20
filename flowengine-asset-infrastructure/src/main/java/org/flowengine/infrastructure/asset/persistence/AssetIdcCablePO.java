package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_cable")
public class AssetIdcCablePO extends AssetBasePO {

    private Long fromPortId;
    private Long toPortId;
    private String cableType;
    private BigDecimal lengthM;
    private String status;
}
