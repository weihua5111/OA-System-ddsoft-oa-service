package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 资产分类树。20261219-chenweihua：只有末级允许挂卡片，层级由本节点 parent 计算而非前端传入。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetCategory extends AssetBaseEntity {

    private String categoryCode;
    private String categoryName;
    private Long parentId = 0L;
    private Integer level = 1;
    private String isLeaf = "1";
    private String gbCode;
    private String accountCode;
    private String defaultDepreciationMethod;
    private Integer defaultUsefulLife;
    private BigDecimal defaultSalvageRate;
    private String codePrefix;
    private Long labelTemplateId;
    private String isFixedAsset = "1";
    private String isItAsset = "0";
    private Integer sortOrder = 0;
    private String status = "0";
    private String remark;
}
