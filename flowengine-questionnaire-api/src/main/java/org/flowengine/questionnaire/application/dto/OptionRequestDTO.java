package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 选项请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "选项请求")
public class OptionRequestDTO {

    @Schema(description = "选项ID")
    private String id;

    @NotBlank(message = "选项内容不能为空")
    @Schema(description = "选项内容")
    private String content;

    @Schema(description = "选项序号")
    private Integer sortOrder = 0;
}