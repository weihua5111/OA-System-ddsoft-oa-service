package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 表单统计VO
 */
@Data
@Schema(description = "表单统计VO")
public class FormStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "浏览次数")
    private Integer viewCount;

    @Schema(description = "提交次数")
    private Integer submitCount;

    @Schema(description = "转化率")
    private Double conversionRate;
}
