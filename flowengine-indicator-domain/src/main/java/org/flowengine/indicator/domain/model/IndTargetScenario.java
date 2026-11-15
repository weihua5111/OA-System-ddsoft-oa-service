package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 目标方案（契约 TargetRow.scenarios 元素）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "目标方案")
public class IndTargetScenario {

    private String name;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Double target;

    private String note;
}
