package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inspection_item")
public class AssetInspectionItemPO extends AssetBasePO {

    private Long planId;
    private String itemName;
    private String standardValue;
    private String lowerLimit;
    private String upperLimit;
    private String unit;
    private Integer sortOrder;
}