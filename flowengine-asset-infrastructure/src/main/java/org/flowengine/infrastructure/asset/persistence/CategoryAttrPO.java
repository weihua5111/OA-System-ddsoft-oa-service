package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_category_attr")
public class CategoryAttrPO extends AssetBasePO {

    private Long categoryId;
    private String attrKey;
    private String attrName;
    private String attrType;
    private String options;
    private String isRequired;
    private String defaultValue;
    private String validationRule;
    private String unit;
    private String isSearchable;
    private String isUnique;
    private Integer sortOrder;
    private String status;
    private String remark;
}
