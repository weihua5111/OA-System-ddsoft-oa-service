package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 分类属性模板。20261219-chenweihua：属性不向下继承，否则子分类改一次父模板会污染存量卡片。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CategoryAttr extends AssetBaseEntity {

    private Long categoryId;
    private String attrKey;
    private String attrName;
    private String attrType;
    private String options;
    private String isRequired = "0";
    private String defaultValue;
    private String validationRule;
    private String unit;
    private String isSearchable = "0";
    private String isUnique = "0";
    private Integer sortOrder = 0;
    private String status = "0";
    private String remark;
}
