package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订餐状态DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "订餐状态DTO")
public class MealOrderDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "状态: ordered-已订餐, not_ordered-未订餐, closed-已关闭")
    private String status;

    @Schema(description = "是否已订餐")
    private Boolean ordered;
}
