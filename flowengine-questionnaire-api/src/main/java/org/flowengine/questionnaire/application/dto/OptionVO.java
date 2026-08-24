package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 选项 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "选项信息")
public class OptionVO {

    @Schema(description = "选项ID")
    private String id;

    @Schema(description = "选项内容")
    private String content;

    @Schema(description = "选项序号")
    private Integer sortOrder;

    @Schema(description = "选项统计数量")
    private Long count;

    @Schema(description = "选项统计百分比")
    private Double percentage;
}