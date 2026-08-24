package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 今日订餐状态DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "今日订餐状态DTO")
public class MealTodayDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "午餐订餐状态")
    private MealOrderDTO lunchOrder;

    @Schema(description = "晚餐订餐状态")
    private MealOrderDTO dinnerOrder;
}
