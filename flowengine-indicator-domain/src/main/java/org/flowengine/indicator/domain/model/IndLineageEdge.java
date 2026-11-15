package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 血缘边（契约 LineageEdge）：来源/衍生/消费三类。
 */
@Data
@Schema(description = "血缘边")
public class IndLineageEdge {

    private String from;

    private String to;

    /** 来源/衍生/消费 */
    private String rel;

    private String label;
}