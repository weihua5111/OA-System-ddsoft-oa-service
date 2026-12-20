package org.flowengine.asset.application.vo;

import lombok.Data;

@Data
public class CategoryAttrVO {
    private String id;
    private String categoryId;
    private String attrKey;
    private String attrName;
    private String attrType;
    private String options;
    private String isRequired;
    private String unit;
    private String isSearchable;
    private String isUnique;
    private Integer sortOrder;
    private String status;
    private Integer revision;
}
