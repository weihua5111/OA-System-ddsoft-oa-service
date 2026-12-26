package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 无控制覆盖的风险简项（覆盖率标红清单）。
 */
@Data
public class UncoveredRisk {

    private String id;

    private String code;

    private String name;

    /** 风险等级编码 */
    private String riskLevel;

    /** 风险维度编码 */
    private String dimension;

    public UncoveredRisk() {
    }

    public UncoveredRisk(String id, String code, String name, String riskLevel, String dimension) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.riskLevel = riskLevel;
        this.dimension = dimension;
    }
}
