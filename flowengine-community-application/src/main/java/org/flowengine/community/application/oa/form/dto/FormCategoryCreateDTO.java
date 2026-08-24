package org.flowengine.community.application.oa.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "创建表单分类命令")
public class FormCategoryCreateDTO {
    @NotBlank(message = "分类名称不能为空")
    @Schema(description = "分类名称")
    private String name;
    @Schema(description = "父分类ID")
    private String parentId;
    @Schema(description = "排序")
    private Integer sort;
}
