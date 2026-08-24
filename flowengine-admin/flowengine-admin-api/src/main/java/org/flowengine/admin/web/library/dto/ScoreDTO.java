package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 评分DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "评分DTO")
public class ScoreDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "评分值")
    @NotNull(message = "评分不能为空")
    @Min(value = 0, message = "评分最小为0")
    @Max(value = 5, message = "评分最大为5")
    private Double score;
}
