package org.flowengine.audit.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 分类树节点（含风险数量与子节点）。
 */
@Data
public class RiskCategoryNode {

    private String id;

    private String code;

    private String name;

    private String dimension;

    private String dimensionName;

    private String parentId;

    private String path;

    private Integer level;

    private Integer sort;

    private String status;

    private String remark;

    private long riskCount;

    private List<RiskCategoryNode> children = new ArrayList<>();
}