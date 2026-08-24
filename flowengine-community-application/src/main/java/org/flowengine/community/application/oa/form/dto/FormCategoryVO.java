package org.flowengine.community.application.oa.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "表单分类视图对象")
public class FormCategoryVO {
    @Schema(description = "分类ID")
    private String id;
    @Schema(description = "分类名称")
    private String name;
    @Schema(description = "父分类ID")
    private String parentId;
    @Schema(description = "排序")
    private Integer sort;
    @Schema(description = "状态")
    private String status;
}
