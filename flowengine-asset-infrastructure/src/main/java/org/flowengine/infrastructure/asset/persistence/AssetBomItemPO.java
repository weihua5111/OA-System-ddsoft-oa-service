package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;


@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_bom_item")
public class AssetBomItemPO extends AssetBasePO {

    private Long bomId;
    private Long assetId;
    private Integer level = 0;
    private String partNo;
    private String partName;
    private Integer qtyPerParent = 1;
    private String unit;
    private String makeBuy;
    private String isCritical = "0";
    private String criticality;
    private String supplier;
    private Integer leadTimeDays;
    private String substitute;
    private String remark;
    private Integer sortOrder = 0;
}
