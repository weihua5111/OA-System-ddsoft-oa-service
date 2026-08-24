package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用餐统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "用餐统计DTO")
public class MealStatisticsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "午餐应订人数")
    private Integer lunchTotal;

    @Schema(description = "晚餐应订人数")
    private Integer dinnerTotal;

    @Schema(description = "午餐已订人数")
    private Integer lunchOrdered;

    @Schema(description = "晚餐已订人数")
    private Integer dinnerOrdered;
}
