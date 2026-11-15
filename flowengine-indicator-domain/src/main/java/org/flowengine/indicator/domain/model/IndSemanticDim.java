package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 语义层允许的分组维度（契约 SemanticEntity.dimensions 项）。
 */
@Data
@Schema(description = "语义层分组维度")
public class IndSemanticDim {

    private String name;

    private String code;

    private String type;
}