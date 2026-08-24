package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用餐配置DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "用餐配置DTO")
public class MealConfigDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "午餐截止时间")
    private String lunchDeadline;

    @Schema(description = "晚餐截止时间")
    private String dinnerDeadline;

    @Schema(description = "当前日期")
    private String currentDate;
}
