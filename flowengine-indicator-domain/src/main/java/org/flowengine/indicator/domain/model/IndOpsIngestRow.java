package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 采集接入情况（契约 OpsIngestRow）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "采集接入情况")
public class IndOpsIngestRow {

    private String system;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer indicators;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer direct;

    /** 接入率 % */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Double rate;

    private String freq;

    private String status;
}
