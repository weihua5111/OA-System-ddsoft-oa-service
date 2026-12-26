package org.flowengine.audit.domain.model.stat;

import lombok.Data;

import java.math.BigDecimal;

/**
 * CSA 维度均分统计单元。
 */
@Data
public class DimensionAvg {

    private String dimension;

    private BigDecimal avgScore;

    private Integer count;

    public DimensionAvg() {
    }

    public DimensionAvg(String dimension, BigDecimal avgScore, Integer count) {
        this.dimension = dimension;
        this.avgScore = avgScore;
        this.count = count;
    }
}
