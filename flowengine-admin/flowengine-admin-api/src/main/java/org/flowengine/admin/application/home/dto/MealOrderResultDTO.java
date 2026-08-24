package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订餐结果DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "订餐结果DTO")
public class MealOrderResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "是否成功")
    private Boolean success;

    @Schema(description = "结果消息")
    private String message;
}
