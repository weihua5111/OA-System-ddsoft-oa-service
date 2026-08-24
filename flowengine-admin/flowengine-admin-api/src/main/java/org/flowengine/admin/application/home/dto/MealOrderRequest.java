package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订餐请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "订餐请求DTO")
public class MealOrderRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订餐类型: lunch-午餐, dinner-晚餐", example = "lunch")
    private String type;

    @Schema(description = "订餐状态: ordered-已订餐, not_ordered-取消订餐", example = "ordered")
    private String status;
}
