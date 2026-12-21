package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_rack")
public class AssetIdcRackPO extends AssetBasePO {

    private String rackCode;
    private String rackName;
    private Long locationId;
    private Integer uTotal;
    private BigDecimal powerLimitKw;
    private Integer usedU;
    private BigDecimal weightLimitKg;
    private String rowNo;
    private Integer colNo;
    private String orientation;
    private String status;
    private String remark;
}
