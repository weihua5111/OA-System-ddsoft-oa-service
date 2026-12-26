package org.flowengine.audit.domain.model.query;

import lombok.Data;

/**
 * 风险地图树查询条件（按来源 / 状态 / 业务落点 / 关键词检索）。
 */
@Data
public class StdRiskMapQuery {

    private String sourceType;

    private String status;

    private String bizNodeId;

    private String keyword;

    private Integer level;
}
