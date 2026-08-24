package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 报表分类响应DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表分类响应DTO")
public class ReportCategoryResponseDTO {

    @Schema(description = "分类ID")
    private Long categoryId;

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

    @Schema(description = "分类层级")
    private Integer level;

    @Schema(description = "分类路径")
    private String treePath;

    @Schema(description = "是否叶子节点")
    private Boolean isLeaf;

    @Schema(description = "分类状态")
    private String status;

    @Schema(description = "报表数量")
    private Integer reportCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "子分类列表")
    private List<ReportCategoryResponseDTO> children;
}