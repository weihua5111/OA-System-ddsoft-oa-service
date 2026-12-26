package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 覆盖分析用的风险简项。
 */
@Data
public class RiskBrief {

    private String id;

    private String code;

    private String name;

    private String dimension;

    private String riskLevel;

    private Integer isKey;

    private String status;
}