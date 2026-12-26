package org.flowengine.audit.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 风险地图树节点（含统一风险库回填状态）。
 */
@Data
public class StdRiskMapNode {

    private String id;

    private String code;

    private String name;

    private String parentId;

    private String path;

    private Integer level;

    private String sourceType;

    private String sourceRaw;

    private String bizNodeId;

    private String description;

    private String riskId;

    private String status;

    private Integer sort;

    private String remark;

    private List<StdRiskMapNode> children = new ArrayList<>();
}
