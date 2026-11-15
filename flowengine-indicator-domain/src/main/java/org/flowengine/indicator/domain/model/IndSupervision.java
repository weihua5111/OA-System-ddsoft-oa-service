package org.flowengine.indicator.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.indicator.domain.support.IndNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 20261115-chenweihua
 * 督办任务（契约 Supervision）。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "督办任务")
public class IndSupervision {

    private String id;

    private String content;

    private String dept;

    private String unitId;

    private String planDate;

    private String status;

    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer progress;

    private String type;

    /** 催办次数 */
    @JsonSerialize(using = IndNumberSerializer.class)
    private Integer urged;
}
