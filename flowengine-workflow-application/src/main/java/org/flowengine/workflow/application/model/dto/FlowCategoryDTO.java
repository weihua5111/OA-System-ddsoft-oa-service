package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 流程分类DTO
 */
@Data
@Schema(description = "流程分类DTO")
public class FlowCategoryDTO {

    @Schema(description = "分类ID（字符串形式，避免前端JS精度丢失）")
    private String id;

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "父级ID")
    private String parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态: 0-正常 1-停用")
    private Integer status;

    public FlowCategoryDTO() {
    }

    public FlowCategoryDTO(String id, String name, String code) {
        this.id = id;
        this.name = name;
        this.code = code;
    }
}
