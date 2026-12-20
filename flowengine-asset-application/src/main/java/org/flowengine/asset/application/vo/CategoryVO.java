package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

@Data
public class CategoryVO {
    private String id;
    private String categoryCode;
    private String categoryName;
    private String parentId;
    private Integer level;
    private String isLeaf;
    private String gbCode;
    private String isFixedAsset;
    private String isItAsset;
    private Integer sortOrder;
    private String status;
    private Integer revision;
    private List<CategoryVO> children;
}
