package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 异常点标注（契约 AnomalyPoint）。kind ∈ 点异常/上下文异常/集体异常，
 * dir 1=高于基线 / -1=低于基线。
 */
@Data
@Schema(description = "异常点标注")
public class IndAnomaly {

    private int index;

    private String label;

    private double value;

    private double baseline;

    /** 偏离基线的标准差倍数 */
    private double score;

    private String kind;

    private int dir;
}