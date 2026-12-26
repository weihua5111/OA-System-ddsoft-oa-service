package org.flowengine.audit.domain.model.query;

import lombok.Data;

import java.util.List;

/**
 * 风险库分页查询条件。categoryIds 由应用层按分类子树展开后传入，仓储层只做 IN 过滤。
 */
@Data
public class RiskQuery {

    private String keyword;

    /** 前端传入的单个分类（应用层会连同子孙分类展开到 categoryIds） */
    private String categoryId;

    private List<String> categoryIds;

    private String dimension;

    private String riskLevel;

    private String status;

    private Integer isKey;

    private String orgId;

    private String ownerName;

    private int pageNum = 1;

    private int pageSize = 20;
}