package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_category")
public class AssetCategoryPO extends AssetBasePO {

    private String categoryCode;
    private String categoryName;
    private Long parentId;
    private Integer level;
    private String isLeaf;
    private String gbCode;
    private String accountCode;
    private String defaultDepreciationMethod;
    private Integer defaultUsefulLife;
    private BigDecimal defaultSalvageRate;
    private String codePrefix;
    private Long labelTemplateId;
    private String isFixedAsset;
    private String isItAsset;
    private Integer sortOrder;
    private String status;
    private String remark;
}
