package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;


/** BOM 明细；层级与用量按父件解释；显式字段便于领域策略直接校验，不依赖持久化框架。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetBomItem extends AssetBaseEntity {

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
