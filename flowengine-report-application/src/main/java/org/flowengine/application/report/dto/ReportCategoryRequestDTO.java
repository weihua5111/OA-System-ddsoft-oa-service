package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 报表分类请求DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表分类请求DTO")
public class ReportCategoryRequestDTO {

    @Schema(description = "分类ID（更新时必填）")
    private Long categoryId;

    @NotBlank(message = "分类名称不能为空")
    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "分类编码")
    private String categoryCode;

    @Schema(description = "父分类ID")
    private Long parentId;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "分类描述")
    private String description;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "分类状态")
    private String status;
}