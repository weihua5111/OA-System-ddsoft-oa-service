package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 单位出数统计（契约 UnitIngest）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "单位出数统计")
public class IndUnitIngest {

    private String unitId;

    private String unitName;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer total;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer ingested;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer direct;

    /** 出数率 % */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double rate;
}
